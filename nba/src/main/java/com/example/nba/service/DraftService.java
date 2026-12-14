package com.example.nba.service;

import com.example.nba.model.LineupRole;
import com.example.nba.dto.DraftOrderEntryDto;
import com.example.nba.dto.DraftPickDto;
import com.example.nba.dto.DraftStateDto;
import com.example.nba.dto.PowerUpInventoryDto;
import com.example.nba.model.AppUser;
import com.example.nba.model.DraftPick;
import com.example.nba.model.DraftStatus;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.Player;
import com.example.nba.model.PlayerPowerUp;
import com.example.nba.model.PowerUpType;
import com.example.nba.model.RosterSpot;
import com.example.nba.model.TeamPowerUpInventory;
import com.example.nba.repository.DraftPickRepository;
import com.example.nba.repository.FantasyLeagueRepository;
import com.example.nba.repository.FantasyTeamRepository;
import com.example.nba.repository.PlayerPowerUpRepository;
import com.example.nba.repository.PlayerRepository;
import com.example.nba.repository.RosterSpotRepository;
import com.example.nba.repository.TeamPowerUpInventoryRepository;
import com.example.nba.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
public class DraftService {

    static final int MIN_TEAMS_TO_START = 2;

    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;
    private final FantasyTeamRepository teamRepository;
    private final FantasyLeagueRepository leagueRepository;
    private final RosterSpotRepository rosterSpotRepository;
    private final DraftPickRepository draftPickRepository;
    private final PlayerPowerUpRepository powerUpRepository;
    private final TeamPowerUpInventoryRepository inventoryRepository;
    private final RosterHistoryService rosterHistoryService;
    private final Random random = new SecureRandom();

    public DraftService(
            UserRepository userRepository,
            PlayerRepository playerRepository,
            FantasyTeamRepository teamRepository,
            FantasyLeagueRepository leagueRepository,
            RosterSpotRepository rosterSpotRepository,
            DraftPickRepository draftPickRepository,
            PlayerPowerUpRepository powerUpRepository,
            TeamPowerUpInventoryRepository inventoryRepository,
            RosterHistoryService rosterHistoryService
    ) {
        this.userRepository = userRepository;
        this.playerRepository = playerRepository;
        this.teamRepository = teamRepository;
        this.leagueRepository = leagueRepository;
        this.rosterSpotRepository = rosterSpotRepository;
        this.draftPickRepository = draftPickRepository;
        this.powerUpRepository = powerUpRepository;
        this.inventoryRepository = inventoryRepository;
        this.rosterHistoryService = rosterHistoryService;
    }

    // ------------------------------------------------------------------
    // Draft lifecycle
    // ------------------------------------------------------------------

    /** Creator-only: closes the league to new teams, randomizes the order and opens pick 1. */
    @Transactional
    public void startDraft(String username, Long leagueId) {
        AppUser user = findUser(username);
        FantasyLeague league = leagueRepository.lockById(leagueId)
                .orElseThrow(() -> new IllegalArgumentException("League not found."));

        if (!league.isCreatedBy(user)) {
            throw new IllegalStateException("Only the league creator can start the draft.");
        }
        if (league.getDraftStatus() != DraftStatus.PRE_DRAFT) {
            throw new IllegalStateException("The draft has already started.");
        }

        List<FantasyTeam> teams = new ArrayList<>(teamRepository.findAllByLeagueId(leagueId));
        if (teams.size() < MIN_TEAMS_TO_START) {
            throw new IllegalStateException("At least " + MIN_TEAMS_TO_START + " teams are needed to start the draft.");
        }

        Collections.shuffle(teams, random);
        for (int i = 0; i < teams.size(); i++) {
            teams.get(i).setDraftPosition(i + 1);
        }
        teamRepository.saveAll(teams);
        league.startDraft(Instant.now());
    }

    /** Drafts a player for the user's team, only if that team is currently on the clock. */
    @Transactional
    public void draftPlayer(String username, Long leagueId, Long playerId) {
        AppUser user = findUser(username);
        // Locking the league serializes picks so two managers can't claim the same pick.
        FantasyLeague league = leagueRepository.lockById(leagueId)
                .orElseThrow(() -> new IllegalArgumentException("League not found."));

        switch (league.getDraftStatus()) {
            case PRE_DRAFT -> throw new IllegalStateException("The draft has not started yet.");
            case COMPLETED -> throw new IllegalStateException(
                    "The draft is over. Rosters can only change through trades.");
            case DRAFTING -> { }
        }

        FantasyTeam team = teamRepository.findByOwnerAndLeagueId(user, leagueId)
                .orElseThrow(() -> new IllegalStateException("User does not own a fantasy team in this league."));

        List<FantasyTeam> order = draftOrder(leagueId);
        int pickIndex = league.getPicksMade();
        FantasyTeam onTheClock = order.get(SnakeDraft.orderIndexFor(pickIndex, order.size()));
        if (!onTheClock.getId().equals(team.getId())) {
            throw new IllegalStateException("It's not your turn. " + onTheClock.getName() + " is on the clock.");
        }
        if (league.isPickOverdueAt(Instant.now())) {
            // The clock ran out; DraftClock is about to pick at random. Refusing here keeps the two
            // from racing for the same pick.
            throw new IllegalStateException("Time's up for this pick. A random player is being drafted for you.");
        }

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new IllegalStateException("Player not found."));
        if (!Boolean.TRUE.equals(player.getIsActive())) {
            throw new IllegalStateException("Only active players can be drafted.");
        }
        if (rosterSpotRepository.isPlayerDraftedInLeague(player, leagueId)) {
            throw new IllegalStateException("Player is already drafted in this league.");
        }

        recordPick(league, order, team, player, Instant.now(), false);
    }

    /**
     * If the team on the clock has run out of time, drafts a random available player for it.
     * Called by {@link DraftClock}; safe to call at any time (does nothing when not overdue).
     *
     * @return a description of the automatic pick, if one was made
     */
    @Transactional
    public Optional<String> autoPickIfOverdue(Long leagueId) {
        FantasyLeague league = leagueRepository.lockById(leagueId).orElse(null);
        if (league == null || league.getDraftStatus() != DraftStatus.DRAFTING) {
            return Optional.empty();
        }
        Instant now = Instant.now();
        league.startPickClockIfMissing(now);
        if (!league.isPickOverdueAt(now)) {
            return Optional.empty();
        }

        List<FantasyTeam> order = draftOrder(leagueId);
        FantasyTeam onTheClock = order.get(SnakeDraft.orderIndexFor(league.getPicksMade(), order.size()));
        List<Player> available = playerRepository.findUndraftedActivePlayers(leagueId);
        if (available.isEmpty()) {
            throw new IllegalStateException("No players left to draft in league " + leagueId + ".");
        }
        Player player = available.get(random.nextInt(available.size()));
        recordPick(league, order, onTheClock, player, now, true);
        return Optional.of("Pick clock expired in league " + leagueId + ": drafted "
                + player.getFullName() + " for " + onTheClock.getName() + ".");
    }

    private void recordPick(
            FantasyLeague league,
            List<FantasyTeam> order,
            FantasyTeam team,
            Player player,
            Instant pickedAt,
            boolean autoPicked
    ) {
        int pickIndex = league.getPicksMade();
        RosterSpot availableSpot = team.getRosterSpots().stream()
                .filter(spot -> spot.getPlayer() == null)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Roster is full. Cannot draft player."));

        // Lineups fill in order: starters, then bench, then reserves.
        availableSpot.setRole(LineupRole.firstOpenRole(team.getRosterSpots()));
        availableSpot.setPlayer(player);
        rosterSpotRepository.save(availableSpot);
        rosterHistoryService.playerJoined(availableSpot, pickedAt);
        draftPickRepository.save(new DraftPick(
                league,
                team,
                player,
                pickIndex + 1,
                SnakeDraft.roundFor(pickIndex, order.size()),
                pickedAt,
                autoPicked
        ));
        league.recordPick(SnakeDraft.totalPicks(order.size()), pickedAt);
    }

    @Transactional(readOnly = true)
    public DraftStateDto getDraftState(String username, Long leagueId) {
        AppUser user = findUser(username);
        FantasyLeague league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new IllegalArgumentException("League not found."));

        List<FantasyTeam> teams = draftOrder(leagueId);
        DraftStatus status = league.getDraftStatus();
        int teamCount = teams.size();
        int picksMade = league.getPicksMade();
        boolean drafting = status == DraftStatus.DRAFTING && teamCount > 0;

        FantasyTeam myTeam = teams.stream()
                .filter(team -> team.getOwner() != null && username.equals(team.getOwner().getUsername()))
                .findFirst()
                .orElse(null);
        FantasyTeam onTheClock = drafting
                ? teams.get(SnakeDraft.orderIndexFor(picksMade, teamCount))
                : null;
        boolean creator = league.isCreatedBy(user);

        List<DraftOrderEntryDto> order = teams.stream()
                .map(team -> new DraftOrderEntryDto(
                        team.getId(),
                        team.getName(),
                        team.getOwner().getUsername(),
                        team.getDraftPosition()
                ))
                .toList();
        List<DraftPickDto> picks = draftPickRepository.findAllForLeague(leagueId).stream()
                .map(pick -> new DraftPickDto(
                        pick.getPickNumber(),
                        pick.getRound(),
                        pick.getTeam().getId(),
                        pick.getTeam().getName(),
                        pick.getPlayer().getId(),
                        pick.getPlayer().getFullName(),
                        pick.isAutoPicked()
                ))
                .toList();
        Instant deadline = drafting ? league.getPickDeadline() : null;
        Long pickMillisRemaining = deadline == null ? null
                : Math.max(0L, deadline.toEpochMilli() - Instant.now().toEpochMilli());

        return new DraftStateDto(
                leagueId,
                status,
                creator,
                creator && status == DraftStatus.PRE_DRAFT && teamCount >= MIN_TEAMS_TO_START,
                teamCount,
                SnakeDraft.ROUNDS,
                SnakeDraft.totalPicks(teamCount),
                drafting ? picksMade + 1 : null,
                drafting ? SnakeDraft.roundFor(picksMade, teamCount) : null,
                onTheClock != null ? onTheClock.getId() : null,
                onTheClock != null ? onTheClock.getName() : null,
                myTeam != null ? myTeam.getId() : null,
                myTeam != null && onTheClock != null && myTeam.getId().equals(onTheClock.getId()),
                pickMillisRemaining,
                (int) FantasyLeague.PICK_TIME_LIMIT.toSeconds(),
                order,
                picks,
                status == DraftStatus.COMPLETED ? league.getScoringStartDate() : null
        );
    }

    // ------------------------------------------------------------------
    // Lineup and power-ups
    // ------------------------------------------------------------------

    /** Moves a player to another lineup role, if that role has room. */
    @Transactional
    public String setRole(String username, Long leagueId, Long playerId, LineupRole role) {
        if (role == null) {
            throw new IllegalArgumentException("Lineup role is required.");
        }
        AppUser user = findUser(username);
        FantasyTeam team = lockUsersTeam(user, leagueId);
        RosterSpot spot = rosterSpotFor(team, playerId);
        String name = spot.getPlayer().getFullName();

        if (spot.getRole() == role) {
            return name + " is already in the " + role.getGroupName() + ".";
        }
        Integer limit = role.getLimit();
        if (limit != null && rosterSpotRepository.countByTeamAndRoleAndPlayerIsNotNull(team, role) >= limit) {
            throw new IllegalStateException(role.fullMessage() + " Swap " + name + " with one of them instead.");
        }

        spot.setRole(role);
        rosterSpotRepository.save(spot);
        rosterHistoryService.roleChanged(spot, Instant.now());
        return name + " moved to the " + role.getGroupName() + ".";
    }

    /**
     * Exchanges the lineup roles of two of the team's players as one atomic change, so a full
     * group (starters or bench) never goes over its limit halfway through.
     *
     * @return a confirmation message naming both players
     */
    @Transactional
    public String swapRoles(String username, Long leagueId, Long playerId, Long otherPlayerId) {
        AppUser user = findUser(username);
        FantasyTeam team = lockUsersTeam(user, leagueId);
        RosterSpot spot = rosterSpotFor(team, playerId);
        RosterSpot otherSpot = rosterSpotFor(team, otherPlayerId);

        LineupRole role = spot.getRole();
        LineupRole otherRole = otherSpot.getRole();
        if (role == otherRole) {
            throw new IllegalStateException("Both players are already in the " + role.getGroupName() + ".");
        }

        Instant now = Instant.now();
        spot.setRole(otherRole);
        otherSpot.setRole(role);
        rosterSpotRepository.save(spot);
        rosterSpotRepository.save(otherSpot);
        rosterHistoryService.roleChanged(spot, now);
        rosterHistoryService.roleChanged(otherSpot, now);

        return spot.getPlayer().getFullName() + " moved to the " + otherRole.getGroupName() + " and "
                + otherSpot.getPlayer().getFullName() + " to the " + role.getGroupName() + ".";
    }

    @Transactional
    public void applyPowerUp(String username, Long leagueId, Long playerId, PowerUpType type) {
        if (type == null) {
            throw new IllegalArgumentException("Power-up type is required.");
        }

        AppUser user = findUser(username);
        FantasyTeam team = lockUsersTeam(user, leagueId);
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new IllegalStateException("Player not found."));
        RosterSpot spot = rosterSpotRepository.findByPlayerAndTeam(player, team)
                .orElseThrow(() -> new IllegalStateException("Player is not on your roster."));
        TeamPowerUpInventory inventory = inventoryRepository.findByTeamAndType(team, type)
                .orElseThrow(() -> new IllegalStateException("Power-up inventory is not initialized."));
        inventory.consume();

        Instant appliedAt = Instant.now();
        spot.getPowerUps().stream()
                .filter(existing -> existing.isActiveAt(appliedAt))
                .forEach(existing -> existing.expireAt(appliedAt));
        Instant expiresAt = appliedAt.plus(7, ChronoUnit.DAYS);
        PlayerPowerUp powerUp = new PlayerPowerUp(spot, type, appliedAt, expiresAt);
        spot.getPowerUps().add(powerUp);
        powerUpRepository.save(powerUp);
        inventoryRepository.save(inventory);
    }

    @Transactional(readOnly = true)
    public List<PowerUpInventoryDto> getPowerUpInventory(String username, Long leagueId) {
        AppUser user = findUser(username);
        FantasyTeam team = teamRepository.findByOwnerAndLeagueId(user, leagueId)
                .orElseThrow(() -> new IllegalStateException("User does not own a fantasy team in this league."));
        return inventoryRepository.findAllByTeamOrderByType(team).stream()
                .map(item -> new PowerUpInventoryDto(item.getType(), item.getRemaining()))
                .toList();
    }

    // ------------------------------------------------------------------

    /**
     * The user's team, locked for the rest of the transaction. Lineup and power-up changes count
     * players per role (or spend inventory) before changing anything, so they must not interleave
     * with each other or with a trade into or out of the same team (trades lock teams too).
     */
    private FantasyTeam lockUsersTeam(AppUser user, Long leagueId) {
        FantasyTeam team = teamRepository.findByOwnerAndLeagueId(user, leagueId)
                .orElseThrow(() -> new IllegalStateException("User does not own a fantasy team in this league."));
        return teamRepository.lockById(team.getId())
                .orElseThrow(() -> new IllegalStateException("User does not own a fantasy team in this league."));
    }

    private RosterSpot rosterSpotFor(FantasyTeam team, Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new IllegalStateException("Player not found."));
        return rosterSpotRepository.findByPlayerAndTeam(player, team)
                .orElseThrow(() -> new IllegalStateException(player.getFullName() + " is not on your roster."));
    }

    private AppUser findUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found."));
    }

    /** Teams sorted by draft position; before the draft (null positions) they fall back to join order. */
    private List<FantasyTeam> draftOrder(Long leagueId) {
        return teamRepository.findAllByLeagueId(leagueId).stream()
                .sorted(SnakeDraft.DRAFT_ORDER)
                .toList();
    }
}
