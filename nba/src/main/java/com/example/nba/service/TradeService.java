package com.example.nba.service;

import com.example.nba.model.LineupRole;
import com.example.nba.dto.CreateTradeRequest;
import com.example.nba.dto.TradeAssetDto;
import com.example.nba.dto.TradeAssetRequest;
import com.example.nba.dto.TradeOfferDto;
import com.example.nba.dto.TradeTeamDto;
import com.example.nba.dto.PowerUpInventoryDto;
import com.example.nba.model.*;
import com.example.nba.repository.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
public class TradeService {

    private final UserRepository userRepository;
    private final FantasyTeamRepository teamRepository;
    private final FantasyLeagueRepository leagueRepository;
    private final PlayerRepository playerRepository;
    private final RosterSpotRepository rosterSpotRepository;
    private final TeamPowerUpInventoryRepository inventoryRepository;
    private final TradeOfferRepository tradeOfferRepository;
    private final ScoringService scoringService;
    private final RosterHistoryService rosterHistoryService;

    public TradeService(
            UserRepository userRepository,
            FantasyTeamRepository teamRepository,
            FantasyLeagueRepository leagueRepository,
            PlayerRepository playerRepository,
            RosterSpotRepository rosterSpotRepository,
            TeamPowerUpInventoryRepository inventoryRepository,
            TradeOfferRepository tradeOfferRepository,
            ScoringService scoringService,
            RosterHistoryService rosterHistoryService
    ) {
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.leagueRepository = leagueRepository;
        this.playerRepository = playerRepository;
        this.rosterSpotRepository = rosterSpotRepository;
        this.inventoryRepository = inventoryRepository;
        this.tradeOfferRepository = tradeOfferRepository;
        this.scoringService = scoringService;
        this.rosterHistoryService = rosterHistoryService;
    }

    @Transactional(readOnly = true)
    public List<TradeTeamDto> getLeagueTeams(String username, Long leagueId) {
        requireLeagueMember(username, leagueId);
        return teamRepository.findAllByLeagueId(leagueId).stream()
                .map(team -> new TradeTeamDto(
                        team.getId(),
                        team.getName(),
                        team.getOwner().getUsername(),
                        scoringService.getTeamTotalScore(team.getId()),
                        inventoryRepository.findAllByTeamOrderByType(team).stream()
                                .map(item -> new PowerUpInventoryDto(item.getType(), item.getRemaining()))
                                .toList()
                ))
                .toList();
    }

    @Transactional
    public List<TradeAssetDto> getTeamRoster(String username, Long leagueId, Long teamId) {
        requireLeagueMember(username, leagueId);
        FantasyTeam team = teamRepository.findById(teamId)
                .filter(candidate -> candidate.getLeague().getId().equals(leagueId))
                .orElseThrow(() -> new IllegalArgumentException("Team not found in this league."));
        Instant now = Instant.now();
        return rosterSpotRepository.findAllByTeam(team).stream()
                .filter(spot -> spot.getPlayer() != null)
                .map(spot -> new TradeAssetDto(
                        TradeAssetSide.OFFERED,
                        TradeAssetType.PLAYER,
                        spot.getPlayer().getId(),
                        spot.getPlayer().getFullName(),
                        null,
                        1,
                        spot.getRole(),
                        spot.getPowerUps().stream()
                                .filter(powerUp -> powerUp.isActiveAt(now))
                                .map(PlayerPowerUp::getType)
                                .distinct()
                                .toList()
                ))
                .toList();
    }

    @Transactional
    public TradeOfferDto createOffer(String username, Long leagueId, CreateTradeRequest request) {
        FantasyTeam offeringTeam = getUsersTeam(username, leagueId);
        if (offeringTeam.getLeague().getDraftStatus() != DraftStatus.COMPLETED) {
            throw new IllegalStateException("Trades open once the draft is complete.");
        }
        FantasyTeam receivingTeam = teamRepository.findById(request.receivingTeamId())
                .filter(team -> team.getLeague().getId().equals(leagueId))
                .orElseThrow(() -> new IllegalArgumentException("Receiving team not found in this league."));
        if (offeringTeam.getId().equals(receivingTeam.getId())) {
            throw new IllegalArgumentException("You cannot trade with your own team.");
        }
        if (request.offered() == null || request.offered().isEmpty()
                || request.requested() == null || request.requested().isEmpty()) {
            throw new IllegalArgumentException("A trade must include assets from both teams.");
        }

        validateAssets(offeringTeam, request.offered());
        validateAssets(receivingTeam, request.requested());
        int offeredPlayers = countPlayerRequests(request.offered());
        int requestedPlayers = countPlayerRequests(request.requested());
        validateRosterLimit(offeringTeam, offeredPlayers, requestedPlayers);
        validateRosterLimit(receivingTeam, requestedPlayers, offeredPlayers);

        TradeOffer offer = new TradeOffer(offeringTeam, receivingTeam);
        addAssets(offer, TradeAssetSide.OFFERED, request.offered());
        addAssets(offer, TradeAssetSide.REQUESTED, request.requested());
        return toDto(tradeOfferRepository.save(offer));
    }

    @Transactional
    public List<TradeOfferDto> getOffers(String username, Long leagueId) {
        getUsersTeam(username, leagueId);
        // Don't wait for the scheduled sweep: the list should never show a lapsed offer as pending.
        expireStaleOffers();
        return java.util.stream.Stream.concat(
                        tradeOfferRepository.findAllByReceivingTeam_League_IdOrderByCreatedAtDesc(leagueId).stream(),
                        tradeOfferRepository.findAllByOfferingTeam_League_IdOrderByCreatedAtDesc(leagueId).stream()
                )
                .filter(offer -> offer.getOfferingTeam().getOwner().getUsername().equals(username)
                        || offer.getReceivingTeam().getOwner().getUsername().equals(username))
                .distinct()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public TradeOfferDto acceptOffer(String username, Long leagueId, Long offerId) {
        TradeOffer offer = getPendingOfferForRecipient(username, leagueId, offerId);
        LockedPair teams = lockTeamsInIdOrder(offer.getOfferingTeam().getId(), offer.getReceivingTeam().getId());
        FantasyTeam offeringTeam = teams.offering();
        FantasyTeam receivingTeam = teams.receiving();

        List<TradeAsset> offered = assetsFor(offer, TradeAssetSide.OFFERED);
        List<TradeAsset> requested = assetsFor(offer, TradeAssetSide.REQUESTED);
        validateStoredAssets(offeringTeam, offered);
        validateStoredAssets(receivingTeam, requested);
        // Rosters may have changed since the offer was made (e.g. another trade was accepted).
        int offeredPlayers = playerAssets(offered).size();
        int requestedPlayers = playerAssets(requested).size();
        validateRosterLimit(offeringTeam, offeredPlayers, requestedPlayers);
        validateRosterLimit(receivingTeam, requestedPlayers, offeredPlayers);

        transferPlayers(offered, requested, offeringTeam, receivingTeam);
        transferPowerUps(offered, offeringTeam, requested, receivingTeam);
        transferPoints(offered, offeringTeam, requested, receivingTeam);

        offer.setStatus(TradeStatus.ACCEPTED);
        return toDto(offer);
    }

    @Transactional
    public TradeOfferDto declineOffer(String username, Long leagueId, Long offerId) {
        TradeOffer offer = getPendingOfferForRecipient(username, leagueId, offerId);
        offer.setStatus(TradeStatus.DECLINED);
        return toDto(offer);
    }

    /** The offering manager takes back an offer that hasn't been answered yet. */
    @Transactional
    public TradeOfferDto withdrawOffer(String username, Long leagueId, Long offerId) {
        TradeOffer offer = lockOfferInLeague(leagueId, offerId);
        if (!offer.getOfferingTeam().getOwner().getUsername().equals(username)) {
            throw new IllegalStateException("Only the team that made this offer can withdraw it.");
        }
        requireOpen(offer);
        offer.setStatus(TradeStatus.WITHDRAWN);
        return toDto(offer);
    }

    /**
     * Withdraws offers left unanswered for {@link TradeOffer#LIFETIME}. Runs periodically and before
     * offers are listed; accept/decline also reject lapsed offers, so an offer can't be acted on
     * after its deadline even between sweeps.
     */
    @Scheduled(fixedRate = 15, timeUnit = TimeUnit.MINUTES)
    @Transactional
    public int expireStaleOffers() {
        return tradeOfferRepository.expirePendingCreatedBefore(Instant.now().minus(TradeOffer.LIFETIME));
    }

    private void transferPlayers(
            List<TradeAsset> offered,
            List<TradeAsset> requested,
            FantasyTeam offeringTeam,
            FantasyTeam receivingTeam
    ) {
        List<RosterSpot> offeringSpots = rosterSpotRepository.findAllByTeam(offeringTeam);
        List<RosterSpot> receivingSpots = rosterSpotRepository.findAllByTeam(receivingTeam);
        List<TradeAsset> offeredPlayers = playerAssets(offered);
        List<TradeAsset> requestedPlayers = playerAssets(requested);
        Map<Long, RosterSpot> offeredSources = findSourceSpots(offeredPlayers, offeringSpots);
        Map<Long, RosterSpot> requestedSources = findSourceSpots(requestedPlayers, receivingSpots);
        Map<RosterSpot, List<PowerUpTransfer>> activePowerUps = new HashMap<>();
        Instant now = Instant.now();

        collectAndClear(offeredSources, activePowerUps, now);
        collectAndClear(requestedSources, activePowerUps, now);

        List<RosterSpot> offeredDestinations = emptySpots(offeringSpots, requestedPlayers.size());
        List<RosterSpot> requestedDestinations = emptySpots(receivingSpots, offeredPlayers.size());

        transferPlayerGroup(requestedPlayers, requestedSources, offeredDestinations, offeringSpots, activePowerUps, now);
        transferPlayerGroup(offeredPlayers, offeredSources, requestedDestinations, receivingSpots, activePowerUps, now);
    }

    private void collectAndClear(
            Map<Long, RosterSpot> sources,
            Map<RosterSpot, List<PowerUpTransfer>> activePowerUps,
            Instant now
    ) {
        for (RosterSpot source : sources.values()) {
            List<PlayerPowerUp> active = source.getPowerUps().stream()
                    .filter(powerUp -> powerUp.isActiveAt(now))
                    .toList();
            activePowerUps.put(source, active.stream()
                    .map(powerUp -> new PowerUpTransfer(powerUp.getType(), powerUp.getExpiresAt()))
                    .toList());
            active.forEach(powerUp -> powerUp.expireAt(now));
            rosterHistoryService.playerLeft(source, now);
            source.setPlayer(null);
            source.setRole(LineupRole.BENCH);
        }
    }

    private List<RosterSpot> emptySpots(List<RosterSpot> allSpots, int incomingPlayers) {
        List<RosterSpot> empty = allSpots.stream()
                .filter(spot -> spot.getPlayer() == null)
                .toList();
        if (empty.size() < incomingPlayers) {
            throw new IllegalStateException("A team does not have enough roster space to complete this trade.");
        }
        return empty;
    }

    private void transferPlayerGroup(
            List<TradeAsset> assets,
            Map<Long, RosterSpot> sourceSpots,
            List<RosterSpot> destinations,
            List<RosterSpot> destinationTeamSpots,
            Map<RosterSpot, List<PowerUpTransfer>> activePowerUps,
            Instant now
    ) {
        int nextDestination = 0;
        for (TradeAsset asset : assets) {
            RosterSpot source = sourceSpots.get(asset.getPlayerId());
            RosterSpot destination = destinations.get(nextDestination++);
            Player player = playerRepository.findById(asset.getPlayerId())
                    .orElseThrow(() -> new IllegalStateException("A traded player no longer exists."));
            // Arrivals take the roles the departing players freed: starters, then bench, then reserves.
            destination.setRole(LineupRole.firstOpenRole(destinationTeamSpots));
            destination.setPlayer(player);
            rosterHistoryService.playerJoined(destination, now);
            for (PowerUpTransfer powerUp : activePowerUps.getOrDefault(source, List.of())) {
                destination.getPowerUps().add(new PlayerPowerUp(
                        destination,
                        powerUp.type(),
                        now,
                        powerUp.expiresAt()
                ));
            }
        }
    }

    private Map<Long, RosterSpot> findSourceSpots(List<TradeAsset> players, List<RosterSpot> teamSpots) {
        Map<Long, RosterSpot> sources = new HashMap<>();
        for (TradeAsset asset : players) {
            RosterSpot spot = teamSpots.stream()
                    .filter(candidate -> candidate.getPlayer() != null
                            && candidate.getPlayer().getId().equals(asset.getPlayerId()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("A traded player is no longer on the expected roster."));
            sources.put(asset.getPlayerId(), spot);
        }
        return sources;
    }

    private void transferPowerUps(
            List<TradeAsset> offered,
            FantasyTeam offeringTeam,
            List<TradeAsset> requested,
            FantasyTeam receivingTeam
    ) {
        transferPowerUpGroup(offered, offeringTeam, receivingTeam);
        transferPowerUpGroup(requested, receivingTeam, offeringTeam);
    }

    private void transferPowerUpGroup(List<TradeAsset> assets, FantasyTeam from, FantasyTeam to) {
        for (TradeAsset asset : assets) {
            if (asset.getType() != TradeAssetType.POWER_UP) continue;
            TeamPowerUpInventory source = inventoryRepository.findByTeamAndType(from, asset.getPowerUpType())
                    .orElseThrow(() -> new IllegalStateException("Power-up inventory is missing."));
            TeamPowerUpInventory destination = inventoryRepository.findByTeamAndType(to, asset.getPowerUpType())
                    .orElseThrow(() -> new IllegalStateException("Power-up inventory is missing."));
            int amount = (int) asset.getQuantity();
            for (int i = 0; i < amount; i++) source.consume();
            destination.add(amount);
        }
    }

    private void transferPoints(
            List<TradeAsset> offered,
            FantasyTeam offeringTeam,
            List<TradeAsset> requested,
            FantasyTeam receivingTeam
    ) {
        transferPointGroup(offered, offeringTeam, receivingTeam);
        transferPointGroup(requested, receivingTeam, offeringTeam);
    }

    private void transferPointGroup(List<TradeAsset> assets, FantasyTeam from, FantasyTeam to) {
        double points = assets.stream()
                .filter(asset -> asset.getType() == TradeAssetType.POINTS)
                .mapToDouble(TradeAsset::getQuantity)
                .sum();
        if (points > 0) {
            from.adjustScore(-points);
            to.adjustScore(points);
        }
    }

    private void validateAssets(FantasyTeam team, List<TradeAssetRequest> assets) {
        List<RosterSpot> spots = rosterSpotRepository.findAllByTeam(team);
        Set<Long> selectedPlayers = new HashSet<>();
        Map<PowerUpType, Integer> requestedPowerUps = new EnumMap<>(PowerUpType.class);
        double points = 0;
        for (TradeAssetRequest asset : assets) {
            validateAssetShape(asset);
            switch (asset.type()) {
                case PLAYER -> {
                    if (!selectedPlayers.add(asset.playerId())) {
                        throw new IllegalArgumentException("A player can only be included once per trade side.");
                    }
                    boolean owned = spots.stream().anyMatch(spot -> spot.getPlayer() != null
                            && spot.getPlayer().getId().equals(asset.playerId()));
                    if (!owned) throw new IllegalArgumentException("You can only offer players on your roster.");
                }
                case POWER_UP -> requestedPowerUps.merge(asset.powerUpType(), (int) asset.quantity(), Integer::sum);
                case POINTS -> points += asset.quantity();
            }
        }
        requestedPowerUps.forEach((type, quantity) -> {
            TeamPowerUpInventory inventory = inventoryRepository.findByTeamAndType(team, type)
                    .orElseThrow(() -> new IllegalStateException("Power-up inventory is missing."));
            if (inventory.getRemaining() < quantity) {
                throw new IllegalArgumentException("Not enough " + type + " power-ups available.");
            }
        });
        if (points > scoringService.getTeamTotalScore(team.getId())) {
            throw new IllegalArgumentException("You do not have enough points to offer.");
        }
    }

    /**
     * Uneven trades are allowed (the draft leaves every team an open spot), but no team may end up
     * above {@link TeamInitializationService#ROSTER_SIZE} players.
     */
    private void validateRosterLimit(FantasyTeam team, int outgoingPlayers, int incomingPlayers) {
        long current = rosterSpotRepository.findAllByTeam(team).stream()
                .filter(spot -> spot.getPlayer() != null)
                .count();
        long after = current - outgoingPlayers + incomingPlayers;
        if (after > TeamInitializationService.ROSTER_SIZE) {
            throw new IllegalStateException(team.getName() + " would end up with " + after
                    + " players. The roster limit is " + TeamInitializationService.ROSTER_SIZE + ".");
        }
    }

    private static int countPlayerRequests(List<TradeAssetRequest> assets) {
        return (int) assets.stream().filter(asset -> asset.type() == TradeAssetType.PLAYER).count();
    }

    private void validateStoredAssets(FantasyTeam team, List<TradeAsset> assets) {
        List<TradeAssetRequest> requests = assets.stream()
                .map(asset -> new TradeAssetRequest(
                        asset.getType(),
                        asset.getPlayerId(),
                        asset.getPowerUpType(),
                        asset.getQuantity()
                ))
                .toList();
        validateAssets(team, requests);
    }

    private void validateAssetShape(TradeAssetRequest asset) {
        if (asset == null || asset.type() == null) {
            throw new IllegalArgumentException("Trade asset type is required.");
        }
        switch (asset.type()) {
            case PLAYER -> {
                if (asset.playerId() == null || asset.quantity() != 1 || asset.powerUpType() != null) {
                    throw new IllegalArgumentException("Player trade assets must specify exactly one player.");
                }
            }
            case POWER_UP -> {
                if (asset.powerUpType() == null || asset.playerId() != null
                        || asset.quantity() < 1 || asset.quantity() != Math.floor(asset.quantity())) {
                    throw new IllegalArgumentException("Power-up assets require a type and whole-number quantity.");
                }
            }
            case POINTS -> {
                if (asset.playerId() != null || asset.powerUpType() != null || asset.quantity() <= 0) {
                    throw new IllegalArgumentException("Points assets require a positive amount.");
                }
            }
        }
    }

    private void addAssets(TradeOffer offer, TradeAssetSide side, List<TradeAssetRequest> assets) {
        for (TradeAssetRequest asset : assets) {
            offer.addAsset(new TradeAsset(
                    side,
                    asset.type(),
                    asset.playerId(),
                    asset.powerUpType(),
                    asset.quantity()
            ));
        }
    }

    private List<TradeAsset> assetsFor(TradeOffer offer, TradeAssetSide side) {
        return offer.getAssets().stream().filter(asset -> asset.getSide() == side).toList();
    }

    private List<TradeAsset> playerAssets(List<TradeAsset> assets) {
        return assets.stream().filter(asset -> asset.getType() == TradeAssetType.PLAYER).toList();
    }

    private FantasyTeam getUsersTeam(String username, Long leagueId) {
        AppUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found."));
        return teamRepository.findByOwnerAndLeagueId(user, leagueId)
                .orElseThrow(() -> new IllegalStateException("You do not have a team in this league."));
    }

    private void requireLeagueMember(String username, Long leagueId) {
        if (!leagueRepository.existsById(leagueId)) {
            throw new IllegalArgumentException("League not found.");
        }
        getUsersTeam(username, leagueId);
    }

    private TradeOffer getPendingOfferForRecipient(String username, Long leagueId, Long offerId) {
        TradeOffer offer = lockOfferInLeague(leagueId, offerId);
        if (!offer.getReceivingTeam().getOwner().getUsername().equals(username)) {
            throw new IllegalStateException("Only the receiving team can respond to this offer.");
        }
        requireOpen(offer);
        return offer;
    }

    private TradeOffer lockOfferInLeague(Long leagueId, Long offerId) {
        TradeOffer offer = tradeOfferRepository.lockById(offerId)
                .orElseThrow(() -> new IllegalArgumentException("Trade offer not found."));
        if (!offer.getReceivingTeam().getLeague().getId().equals(leagueId)) {
            throw new IllegalArgumentException("Trade offer not found in this league.");
        }
        return offer;
    }

    /** The offer must still be pending and within its lifetime. */
    private static void requireOpen(TradeOffer offer) {
        switch (offer.getStatus()) {
            case PENDING -> {
                if (offer.isExpiredAt(Instant.now())) {
                    throw new IllegalStateException("This trade offer has expired.");
                }
            }
            case WITHDRAWN -> throw new IllegalStateException("This trade offer was withdrawn.");
            case EXPIRED -> throw new IllegalStateException("This trade offer has expired.");
            default -> throw new IllegalStateException("This trade offer has already been answered.");
        }
    }

    private TradeOfferDto toDto(TradeOffer offer) {
        List<TradeAssetDto> assets = offer.getAssets().stream()
                .map(asset -> {
                    String playerName = asset.getPlayerId() == null ? null
                            : playerRepository.findById(asset.getPlayerId())
                                    .map(Player::getFullName)
                                    .orElse("Player no longer available");
                    return new TradeAssetDto(
                            asset.getSide(),
                            asset.getType(),
                            asset.getPlayerId(),
                            playerName,
                            asset.getPowerUpType(),
                            asset.getQuantity(),
                            null,
                            List.of()
                    );
                })
                .toList();
        FantasyTeam from = offer.getOfferingTeam();
        FantasyTeam to = offer.getReceivingTeam();
        return new TradeOfferDto(
                offer.getId(),
                from.getId(),
                from.getName(),
                from.getOwner().getUsername(),
                to.getId(),
                to.getName(),
                to.getOwner().getUsername(),
                offer.getStatus(),
                offer.getCreatedAt(),
                offer.getExpiresAt(),
                assets
        );
    }

    /**
     * Locks both teams, always lowest id first. Two trades between the same teams in opposite
     * directions (A offered to B, B offered to A) accepted at the same moment would otherwise each
     * lock one team and wait forever for the other.
     */
    private LockedPair lockTeamsInIdOrder(Long offeringTeamId, Long receivingTeamId) {
        boolean offeringFirst = offeringTeamId < receivingTeamId;
        FantasyTeam first = lockTeam(offeringFirst ? offeringTeamId : receivingTeamId);
        FantasyTeam second = lockTeam(offeringFirst ? receivingTeamId : offeringTeamId);
        return offeringFirst ? new LockedPair(first, second) : new LockedPair(second, first);
    }

    private FantasyTeam lockTeam(Long teamId) {
        return teamRepository.lockById(teamId)
                .orElseThrow(() -> new IllegalStateException("A team in this trade no longer exists."));
    }

    private record LockedPair(FantasyTeam offering, FantasyTeam receiving) {}

    private record PowerUpTransfer(PowerUpType type, Instant expiresAt) {}
}
