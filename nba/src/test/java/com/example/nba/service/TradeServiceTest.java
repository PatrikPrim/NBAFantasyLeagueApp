package com.example.nba.service;

import com.example.nba.dto.CreateTradeRequest;
import com.example.nba.dto.TradeAssetRequest;
import com.example.nba.model.*;
import com.example.nba.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TradeServiceTest {

    @BeforeEach
    void resetRepositories() {
        reset(
                userRepository,
                teamRepository,
                leagueRepository,
                playerRepository,
                rosterSpotRepository,
                inventoryRepository,
                tradeOfferRepository,
                scoringService,
                rosterHistoryService
        );
    }

    @Test
    void acceptingPlayerTradeTransfersPlayersAndActivePowerUp() {
        FantasyTeam offeringTeam = team(1L, "Offering", "offering-user");
        FantasyTeam receivingTeam = team(2L, "Receiving", "receiving-user");
        Player offeredPlayer = new Player(10L, "Offered Player", true);
        Player requestedPlayer = new Player(20L, "Requested Player", true);
        RosterSpot offeredSource = new RosterSpot(offeringTeam, offeredPlayer);
        RosterSpot offeredDestination = new RosterSpot(offeringTeam, null);
        RosterSpot requestedSource = new RosterSpot(receivingTeam, requestedPlayer);
        RosterSpot requestedDestination = new RosterSpot(receivingTeam, null);
        Instant expiresAt = Instant.now().plusSeconds(86_400);
        offeredSource.getPowerUps().add(new PlayerPowerUp(
                offeredSource, PowerUpType.MVP, Instant.now().minusSeconds(60), expiresAt
        ));

        TradeOffer offer = new TradeOffer(offeringTeam, receivingTeam);
        offer.addAsset(playerAsset(TradeAssetSide.OFFERED, offeredPlayer.getId()));
        offer.addAsset(playerAsset(TradeAssetSide.REQUESTED, requestedPlayer.getId()));
        TradeService service = serviceFor(offer, offeringTeam, receivingTeam);
        when(rosterSpotRepository.findAllByTeam(offeringTeam))
                .thenReturn(List.of(offeredSource, offeredDestination));
        when(rosterSpotRepository.findAllByTeam(receivingTeam))
                .thenReturn(List.of(requestedSource, requestedDestination));
        when(playerRepository.findById(offeredPlayer.getId())).thenReturn(Optional.of(offeredPlayer));
        when(playerRepository.findById(requestedPlayer.getId())).thenReturn(Optional.of(requestedPlayer));

        service.acceptOffer("receiving-user", 99L, 7L);

        assertSame(requestedPlayer, offeredSource.getPlayer());
        assertSame(offeredPlayer, requestedSource.getPlayer());
        assertTrue(offeredSource.getPowerUps().get(0).getExpiresAt().isBefore(expiresAt));
        assertEquals(1, requestedSource.getPowerUps().size());
        assertEquals(PowerUpType.MVP, requestedSource.getPowerUps().get(0).getType());
        assertTrue(requestedSource.getPowerUps().get(0).isActiveAt(Instant.now()));
        assertEquals(TradeStatus.ACCEPTED, offer.getStatus());
        verify(rosterHistoryService).playerLeft(eq(offeredSource), any(Instant.class));
        verify(rosterHistoryService).playerLeft(eq(requestedSource), any(Instant.class));
        // The players swap into the spots that were just vacated.
        verify(rosterHistoryService).playerJoined(eq(offeredSource), any(Instant.class));
        verify(rosterHistoryService).playerJoined(eq(requestedSource), any(Instant.class));
    }

    @Test
    void acceptingInventoryAndPointsTradeTransfersBothAssets() {
        FantasyTeam offeringTeam = team(1L, "Offering", "offering-user");
        FantasyTeam receivingTeam = team(2L, "Receiving", "receiving-user");
        TeamPowerUpInventory offeringInventory =
                new TeamPowerUpInventory(offeringTeam, PowerUpType.MVP, 3);
        TeamPowerUpInventory receivingInventory =
                new TeamPowerUpInventory(receivingTeam, PowerUpType.MVP, 1);
        TradeOffer offer = new TradeOffer(offeringTeam, receivingTeam);
        offer.addAsset(new TradeAsset(
                TradeAssetSide.OFFERED, TradeAssetType.POWER_UP, null, PowerUpType.MVP, 2
        ));
        offer.addAsset(new TradeAsset(
                TradeAssetSide.OFFERED, TradeAssetType.POINTS, null, null, 10
        ));
        offer.addAsset(new TradeAsset(
                TradeAssetSide.REQUESTED, TradeAssetType.POINTS, null, null, 5
        ));
        TradeService service = serviceFor(offer, offeringTeam, receivingTeam);
        when(rosterSpotRepository.findAllByTeam(offeringTeam)).thenReturn(List.of());
        when(rosterSpotRepository.findAllByTeam(receivingTeam)).thenReturn(List.of());
        when(inventoryRepository.findByTeamAndType(offeringTeam, PowerUpType.MVP))
                .thenReturn(Optional.of(offeringInventory));
        when(inventoryRepository.findByTeamAndType(receivingTeam, PowerUpType.MVP))
                .thenReturn(Optional.of(receivingInventory));
        when(scoringService.getTeamTotalScore(1L)).thenReturn(100.0);
        when(scoringService.getTeamTotalScore(2L)).thenReturn(80.0);

        service.acceptOffer("receiving-user", 99L, 7L);

        assertEquals(1, offeringInventory.getRemaining());
        assertEquals(3, receivingInventory.getRemaining());
        assertEquals(-5, offeringTeam.getScoreAdjustment());
        assertEquals(5, receivingTeam.getScoreAdjustment());
        assertEquals(TradeStatus.ACCEPTED, offer.getStatus());
    }

    @Test
    void onlyReceivingManagerCanAcceptOffer() {
        FantasyTeam offeringTeam = team(1L, "Offering", "offering-user");
        FantasyTeam receivingTeam = team(2L, "Receiving", "receiving-user");
        TradeOffer offer = new TradeOffer(offeringTeam, receivingTeam);
        offer.addAsset(new TradeAsset(
                TradeAssetSide.OFFERED, TradeAssetType.POINTS, null, null, 1
        ));
        offer.addAsset(new TradeAsset(
                TradeAssetSide.REQUESTED, TradeAssetType.POINTS, null, null, 1
        ));
        TradeService service = serviceFor(offer, offeringTeam, receivingTeam);

        assertThrows(IllegalStateException.class, () -> service.acceptOffer("offering-user", 99L, 7L));
        verify(teamRepository, never()).lockById(anyLong());
    }

    @Test
    void tradesCannotBeOfferedBeforeDraftCompletes() {
        FantasyTeam offeringTeam = team(1L, "Offering", "offering-user");
        when(offeringTeam.getLeague().getDraftStatus()).thenReturn(DraftStatus.DRAFTING);
        when(userRepository.findByUsername("offering-user")).thenReturn(Optional.of(offeringTeam.getOwner()));
        when(teamRepository.findByOwnerAndLeagueId(offeringTeam.getOwner(), 99L))
                .thenReturn(Optional.of(offeringTeam));
        TradeService service = new TradeService(
                userRepository,
                teamRepository,
                leagueRepository,
                playerRepository,
                rosterSpotRepository,
                inventoryRepository,
                tradeOfferRepository,
                scoringService,
                rosterHistoryService
        );
        CreateTradeRequest request = new CreateTradeRequest(
                2L,
                List.of(new TradeAssetRequest(TradeAssetType.POINTS, null, null, 1)),
                List.of(new TradeAssetRequest(TradeAssetType.POINTS, null, null, 1))
        );

        assertThrows(IllegalStateException.class, () -> service.createOffer("offering-user", 99L, request));
        verify(tradeOfferRepository, never()).save(any());
    }

    // ------------------------------------------------------------------
    // Locking
    // ------------------------------------------------------------------

    @Test
    void acceptLocksTeamsLowestIdFirstWhateverTheTradeDirection() {
        // Team 2 offers to team 1: the reverse of the usual direction.
        FantasyTeam lowTeam = team(1L, "Low", "low-user");
        FantasyTeam highTeam = team(2L, "High", "high-user");
        TradeOffer offer = new TradeOffer(highTeam, lowTeam);
        offer.addAsset(new TradeAsset(TradeAssetSide.OFFERED, TradeAssetType.POINTS, null, null, 3));
        offer.addAsset(new TradeAsset(TradeAssetSide.REQUESTED, TradeAssetType.POINTS, null, null, 1));
        TradeService service = serviceFor(offer, lowTeam, highTeam);
        when(rosterSpotRepository.findAllByTeam(any())).thenReturn(List.of());
        when(scoringService.getTeamTotalScore(anyLong())).thenReturn(10.0);

        service.acceptOffer("low-user", 99L, 7L);

        org.mockito.InOrder order = inOrder(teamRepository);
        order.verify(teamRepository).lockById(1L);
        order.verify(teamRepository).lockById(2L);
        assertEquals(TradeStatus.ACCEPTED, offer.getStatus());
        // High gave 3 and got 1; Low the reverse. Proves the locked teams kept their roles.
        assertEquals(-2, highTeam.getScoreAdjustment());
        assertEquals(2, lowTeam.getScoreAdjustment());
    }

    // ------------------------------------------------------------------
    // Roster limit
    // ------------------------------------------------------------------

    @Test
    void twoForOneTradeFitsWhenTheReceivingSideHasAnOpenSpot() {
        FantasyTeam offeringTeam = team(1L, "Offering", "offering-user");
        FantasyTeam receivingTeam = team(2L, "Receiving", "receiving-user");
        Player given1 = new Player(10L, "Given One", true);
        Player given2 = new Player(11L, "Given Two", true);
        Player received = new Player(20L, "Received", true);
        RosterSpot given1Spot = new RosterSpot(offeringTeam, given1);
        RosterSpot given2Spot = new RosterSpot(offeringTeam, given2);
        RosterSpot receivedSpot = new RosterSpot(receivingTeam, received);
        RosterSpot receivingOpenSpot = new RosterSpot(receivingTeam, null);
        TradeOffer offer = new TradeOffer(offeringTeam, receivingTeam);
        offer.addAsset(playerAsset(TradeAssetSide.OFFERED, 10L));
        offer.addAsset(playerAsset(TradeAssetSide.OFFERED, 11L));
        offer.addAsset(playerAsset(TradeAssetSide.REQUESTED, 20L));
        TradeService service = serviceFor(offer, offeringTeam, receivingTeam);
        when(rosterSpotRepository.findAllByTeam(offeringTeam)).thenReturn(List.of(given1Spot, given2Spot));
        when(rosterSpotRepository.findAllByTeam(receivingTeam)).thenReturn(List.of(receivedSpot, receivingOpenSpot));
        when(playerRepository.findById(10L)).thenReturn(Optional.of(given1));
        when(playerRepository.findById(11L)).thenReturn(Optional.of(given2));
        when(playerRepository.findById(20L)).thenReturn(Optional.of(received));

        service.acceptOffer("receiving-user", 99L, 7L);

        assertEquals(TradeStatus.ACCEPTED, offer.getStatus());
        assertEquals(Set.of(given1, given2), Set.of(receivedSpot.getPlayer(), receivingOpenSpot.getPlayer()));
        assertEquals(1, Stream.of(given1Spot, given2Spot).filter(spot -> spot.getPlayer() == received).count());
        assertEquals(1, Stream.of(given1Spot, given2Spot).filter(spot -> spot.getPlayer() == null).count());
    }

    @Test
    void offerThatWouldPushATeamOverFifteenPlayersIsRejected() {
        FantasyTeam offeringTeam = team(1L, "Offering", "offering-user");
        FantasyTeam receivingTeam = team(2L, "Receiving", "receiving-user");
        when(offeringTeam.getLeague().getDraftStatus()).thenReturn(DraftStatus.COMPLETED);
        when(userRepository.findByUsername("offering-user")).thenReturn(Optional.of(offeringTeam.getOwner()));
        when(teamRepository.findByOwnerAndLeagueId(offeringTeam.getOwner(), 99L)).thenReturn(Optional.of(offeringTeam));
        when(teamRepository.findById(2L)).thenReturn(Optional.of(receivingTeam));
        List<RosterSpot> offeringSpots = fullRoster(offeringTeam, 100L, 14);
        List<RosterSpot> receivingSpots = fullRoster(receivingTeam, 200L, 15);
        when(rosterSpotRepository.findAllByTeam(offeringTeam)).thenReturn(offeringSpots);
        when(rosterSpotRepository.findAllByTeam(receivingTeam)).thenReturn(receivingSpots);
        TradeService service = serviceFor(pointsOffer(Instant.now()), offeringTeam, receivingTeam);
        // Offering two players for one: the receiving team already has 15.
        CreateTradeRequest request = new CreateTradeRequest(
                2L,
                List.of(new TradeAssetRequest(TradeAssetType.PLAYER, 100L, null, 1),
                        new TradeAssetRequest(TradeAssetType.PLAYER, 101L, null, 1)),
                List.of(new TradeAssetRequest(TradeAssetType.PLAYER, 200L, null, 1))
        );

        IllegalStateException error = assertThrows(
                IllegalStateException.class, () -> service.createOffer("offering-user", 99L, request));

        assertEquals("Receiving would end up with 16 players. The roster limit is 15.", error.getMessage());
        verify(tradeOfferRepository, never()).save(any());
    }

    private static List<RosterSpot> fullRoster(FantasyTeam team, long firstPlayerId, int players) {
        List<RosterSpot> spots = new java.util.ArrayList<>();
        for (int i = 0; i < players; i++) {
            spots.add(new RosterSpot(team, new Player(firstPlayerId + i, "Player " + (firstPlayerId + i), true)));
        }
        return spots;
    }

    // ------------------------------------------------------------------
    // Withdrawing and expiry
    // ------------------------------------------------------------------

    @Test
    void offeringManagerCanWithdrawPendingOffer() {
        TradeOffer offer = pointsOffer(Instant.now());
        TradeService service = serviceFor(offer, offer.getOfferingTeam(), offer.getReceivingTeam());

        service.withdrawOffer("offering-user", 99L, 7L);

        assertEquals(TradeStatus.WITHDRAWN, offer.getStatus());
    }

    @Test
    void receivingManagerCannotWithdrawOffer() {
        TradeOffer offer = pointsOffer(Instant.now());
        TradeService service = serviceFor(offer, offer.getOfferingTeam(), offer.getReceivingTeam());

        assertThrows(IllegalStateException.class, () -> service.withdrawOffer("receiving-user", 99L, 7L));
        assertEquals(TradeStatus.PENDING, offer.getStatus());
    }

    @Test
    void withdrawnOfferCannotBeAccepted() {
        TradeOffer offer = pointsOffer(Instant.now());
        offer.setStatus(TradeStatus.WITHDRAWN);
        TradeService service = serviceFor(offer, offer.getOfferingTeam(), offer.getReceivingTeam());

        IllegalStateException error = assertThrows(
                IllegalStateException.class, () -> service.acceptOffer("receiving-user", 99L, 7L));
        assertEquals("This trade offer was withdrawn.", error.getMessage());
        verify(teamRepository, never()).lockById(anyLong());
    }

    @Test
    void offerOlderThanSevenDaysCannotBeAcceptedEvenBeforeTheSweepRuns() {
        TradeOffer offer = pointsOffer(Instant.now().minus(TradeOffer.LIFETIME).minusSeconds(1));
        TradeService service = serviceFor(offer, offer.getOfferingTeam(), offer.getReceivingTeam());

        IllegalStateException error = assertThrows(
                IllegalStateException.class, () -> service.acceptOffer("receiving-user", 99L, 7L));
        assertEquals("This trade offer has expired.", error.getMessage());
        verify(teamRepository, never()).lockById(anyLong());
    }

    @Test
    void offerJustInsideSevenDaysCanStillBeDeclined() {
        TradeOffer offer = pointsOffer(Instant.now().minus(TradeOffer.LIFETIME).plusSeconds(60));
        TradeService service = serviceFor(offer, offer.getOfferingTeam(), offer.getReceivingTeam());

        service.declineOffer("receiving-user", 99L, 7L);

        assertEquals(TradeStatus.DECLINED, offer.getStatus());
    }

    @Test
    void sweepExpiresOffersCreatedMoreThanSevenDaysAgo() {
        TradeOffer offer = pointsOffer(Instant.now());
        TradeService service = serviceFor(offer, offer.getOfferingTeam(), offer.getReceivingTeam());
        when(tradeOfferRepository.expirePendingCreatedBefore(any(Instant.class))).thenReturn(2);
        Instant before = Instant.now();

        assertEquals(2, service.expireStaleOffers());

        org.mockito.ArgumentCaptor<Instant> cutoff = org.mockito.ArgumentCaptor.forClass(Instant.class);
        verify(tradeOfferRepository).expirePendingCreatedBefore(cutoff.capture());
        assertFalse(cutoff.getValue().isBefore(before.minus(TradeOffer.LIFETIME)));
        assertFalse(cutoff.getValue().isAfter(Instant.now().minus(TradeOffer.LIFETIME)));
    }

    private static TradeOffer pointsOffer(Instant createdAt) {
        FantasyTeam offeringTeam = team(1L, "Offering", "offering-user");
        FantasyTeam receivingTeam = team(2L, "Receiving", "receiving-user");
        TradeOffer offer = new TradeOffer(offeringTeam, receivingTeam, createdAt);
        offer.addAsset(new TradeAsset(TradeAssetSide.OFFERED, TradeAssetType.POINTS, null, null, 1));
        offer.addAsset(new TradeAsset(TradeAssetSide.REQUESTED, TradeAssetType.POINTS, null, null, 1));
        return offer;
    }

    // ------------------------------------------------------------------

    private static FantasyTeam team(Long id, String name, String username) {
        AppUser owner = new AppUser();
        owner.setUsername(username);
        FantasyTeam team = new FantasyTeam();
        team.setId(id);
        team.setName(name);
        team.setOwner(owner);
        FantasyLeague league = mock(FantasyLeague.class);
        when(league.getId()).thenReturn(99L);
        team.setLeague(league);
        return team;
    }

    private static TradeAsset playerAsset(TradeAssetSide side, Long playerId) {
        return new TradeAsset(side, TradeAssetType.PLAYER, playerId, null, 1);
    }

    private static TradeService serviceFor(
            TradeOffer offer,
            FantasyTeam offeringTeam,
            FantasyTeam receivingTeam
    ) {
        when(tradeOfferRepository.lockById(7L)).thenReturn(Optional.of(offer));
        when(teamRepository.lockById(1L)).thenReturn(Optional.of(offeringTeam));
        when(teamRepository.lockById(2L)).thenReturn(Optional.of(receivingTeam));
        return new TradeService(
                userRepository,
                teamRepository,
                leagueRepository,
                playerRepository,
                rosterSpotRepository,
                inventoryRepository,
                tradeOfferRepository,
                scoringService,
                rosterHistoryService
        );
    }

    private static final UserRepository userRepository = mock(UserRepository.class);
    private static final FantasyTeamRepository teamRepository = mock(FantasyTeamRepository.class);
    private static final FantasyLeagueRepository leagueRepository = mock(FantasyLeagueRepository.class);
    private static final PlayerRepository playerRepository = mock(PlayerRepository.class);
    private static final RosterSpotRepository rosterSpotRepository = mock(RosterSpotRepository.class);
    private static final TeamPowerUpInventoryRepository inventoryRepository =
            mock(TeamPowerUpInventoryRepository.class);
    private static final TradeOfferRepository tradeOfferRepository = mock(TradeOfferRepository.class);
    private static final ScoringService scoringService = mock(ScoringService.class);
    private static final RosterHistoryService rosterHistoryService = mock(RosterHistoryService.class);
}
