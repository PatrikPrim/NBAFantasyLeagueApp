package com.example.nba.repository;

import com.example.nba.model.AppUser;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.LineupRole;
import com.example.nba.model.Player;
import com.example.nba.model.TradeAsset;
import com.example.nba.model.TradeAssetSide;
import com.example.nba.model.TradeAssetType;
import com.example.nba.model.TradeOffer;
import com.example.nba.model.TradeStatus;
import com.example.nba.support.PostgresIntegrationTest;
import com.example.nba.support.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The custom JPQL queries return the right rows on a real PostgreSQL. */
class RepositoryQueriesIntegrationTest extends PostgresIntegrationTest {

    @Autowired TestData data;
    @Autowired PlayerRepository playerRepository;
    @Autowired FantasyLeagueRepository leagueRepository;
    @Autowired RosterSpotRepository rosterSpotRepository;
    @Autowired TradeOfferRepository tradeOfferRepository;
    @Autowired FantasyTeamRepository teamRepository;

    @Test
    void undraftedActivePlayersExcludeInactiveAndThisLeaguesPicksOnly() {
        AppUser owner = data.user();
        FantasyLeague league = data.completedLeague(owner);
        FantasyLeague otherLeague = data.completedLeague(owner);
        FantasyTeam team = data.team(league, owner, 1);
        FantasyTeam otherTeam = data.team(otherLeague, owner, 1);

        Player free = data.player(true);
        Player inactive = data.player(false);
        Player draftedHere = data.rostered(team, LineupRole.BENCH);
        Player draftedElsewhere = data.rostered(otherTeam, LineupRole.BENCH);

        List<Long> available = playerRepository.findUndraftedActivePlayers(league.getId()).stream()
                .map(Player::getId)
                .toList();

        assertTrue(available.contains(free.getId()));
        assertTrue(available.contains(draftedElsewhere.getId()), "A pick in another league doesn't count here.");
        assertFalse(available.contains(inactive.getId()));
        assertFalse(available.contains(draftedHere.getId()));
    }

    @Test
    void roleCountIgnoresEmptySpots() {
        AppUser owner = data.user();
        FantasyTeam team = data.team(data.completedLeague(owner), owner, 1);
        // The 15 empty spots default to BENCH; they must not count as bench players.
        data.rostered(team, LineupRole.BENCH);
        data.rostered(team, LineupRole.BENCH);
        data.rostered(team, LineupRole.STARTER);

        assertEquals(2, rosterSpotRepository.countByTeamAndRoleAndPlayerIsNotNull(team, LineupRole.BENCH));
        assertEquals(1, rosterSpotRepository.countByTeamAndRoleAndPlayerIsNotNull(team, LineupRole.STARTER));
        assertEquals(0, rosterSpotRepository.countByTeamAndRoleAndPlayerIsNotNull(team, LineupRole.RESERVE));
    }

    @Test
    void draftsNeedingClockActionAreOnlyRunningDraftsPastTheirDeadline() {
        AppUser creator = data.user();
        Instant now = Instant.now();
        FantasyLeague overdue = data.league(creator, league -> league.startDraft(now.minus(Duration.ofMinutes(6))));
        FantasyLeague onTime = data.league(creator, league -> league.startDraft(now.minus(Duration.ofMinutes(1))));
        FantasyLeague notStarted = data.league(creator, league -> { });
        FantasyLeague finished = data.completedLeague(creator);

        List<Long> needingAction = leagueRepository.findDraftsNeedingClockAction(
                now.minus(FantasyLeague.PICK_TIME_LIMIT));

        assertTrue(needingAction.contains(overdue.getId()));
        assertFalse(needingAction.contains(onTime.getId()));
        assertFalse(needingAction.contains(notStarted.getId()));
        assertFalse(needingAction.contains(finished.getId()));
    }

    @Test
    void expiryOnlyTouchesPendingOffersOlderThanTheCutoff() {
        AppUser a = data.user();
        AppUser b = data.user();
        FantasyLeague league = data.completedLeague(a);
        FantasyTeam teamA = data.team(league, a, 1);
        FantasyTeam teamB = data.team(league, b, 2);
        Instant now = Instant.now();
        Long oldPending = offer(teamA, teamB, now.minus(Duration.ofDays(8)), TradeStatus.PENDING);
        Long recentPending = offer(teamA, teamB, now.minus(Duration.ofDays(1)), TradeStatus.PENDING);
        Long oldAccepted = offer(teamA, teamB, now.minus(Duration.ofDays(8)), TradeStatus.ACCEPTED);

        data.inTransaction(() -> tradeOfferRepository.expirePendingCreatedBefore(now.minus(TradeOffer.LIFETIME)));

        assertEquals(TradeStatus.EXPIRED, statusOf(oldPending));
        assertEquals(TradeStatus.PENDING, statusOf(recentPending));
        assertEquals(TradeStatus.ACCEPTED, statusOf(oldAccepted));
    }

    private Long offer(FantasyTeam from, FantasyTeam to, Instant createdAt, TradeStatus status) {
        TradeOffer[] saved = new TradeOffer[1];
        data.inTransaction(() -> {
            TradeOffer offer = new TradeOffer(
                    teamRepository.findById(from.getId()).orElseThrow(),
                    teamRepository.findById(to.getId()).orElseThrow(),
                    createdAt);
            offer.addAsset(new TradeAsset(TradeAssetSide.OFFERED, TradeAssetType.POINTS, null, null, 1));
            offer.addAsset(new TradeAsset(TradeAssetSide.REQUESTED, TradeAssetType.POINTS, null, null, 1));
            offer.setStatus(status);
            saved[0] = tradeOfferRepository.save(offer);
        });
        return saved[0].getId();
    }

    private TradeStatus statusOf(Long offerId) {
        return tradeOfferRepository.findById(offerId).orElseThrow().getStatus();
    }
}
