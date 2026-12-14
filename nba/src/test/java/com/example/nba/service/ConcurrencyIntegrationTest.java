package com.example.nba.service;

import com.example.nba.model.AppUser;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.LineupRole;
import com.example.nba.model.Player;
import com.example.nba.model.PowerUpType;
import com.example.nba.model.TeamPowerUpInventory;
import com.example.nba.model.TradeAsset;
import com.example.nba.model.TradeAssetSide;
import com.example.nba.model.TradeAssetType;
import com.example.nba.model.TradeOffer;
import com.example.nba.model.TradeStatus;
import com.example.nba.repository.DraftPickRepository;
import com.example.nba.repository.FantasyLeagueRepository;
import com.example.nba.repository.FantasyTeamRepository;
import com.example.nba.repository.RosterSpotRepository;
import com.example.nba.repository.TeamPowerUpInventoryRepository;
import com.example.nba.repository.TradeOfferRepository;
import com.example.nba.support.PostgresIntegrationTest;
import com.example.nba.support.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Two requests at the same moment, each in its own transaction on its own thread, against a real
 * PostgreSQL. These pin down the row-locking rules: the outcome must be correct whichever
 * request wins, and never a deadlock or a broken limit.
 */
class ConcurrencyIntegrationTest extends PostgresIntegrationTest {

    @Autowired TestData data;
    @Autowired DraftService draftService;
    @Autowired TradeService tradeService;
    @Autowired RosterSpotRepository rosterSpotRepository;
    @Autowired FantasyTeamRepository teamRepository;
    @Autowired FantasyLeagueRepository leagueRepository;
    @Autowired DraftPickRepository draftPickRepository;
    @Autowired TradeOfferRepository tradeOfferRepository;
    @Autowired TeamPowerUpInventoryRepository inventoryRepository;

    @Test
    void twoMovesIntoTheLastBenchSpotCannotBothSucceed() throws Exception {
        AppUser owner = data.user();
        FantasyLeague league = data.completedLeague(owner);
        FantasyTeam team = data.team(league, owner, 1);
        for (int i = 0; i < 4; i++) {
            data.rostered(team, LineupRole.BENCH);
        }
        Player reserveA = data.rostered(team, LineupRole.RESERVE);
        Player reserveB = data.rostered(team, LineupRole.RESERVE);

        List<Throwable> failures = runAtTheSameTime(
                () -> draftService.setRole(owner.getUsername(), league.getId(), reserveA.getId(), LineupRole.BENCH),
                () -> draftService.setRole(owner.getUsername(), league.getId(), reserveB.getId(), LineupRole.BENCH)
        );

        assertEquals(1, failures.stream().filter(Objects::isNull).count(), "Exactly one move should win.");
        Throwable loser = failures.stream().filter(Objects::nonNull).findFirst().orElseThrow();
        assertInstanceOf(IllegalStateException.class, loser);
        assertTrue(loser.getMessage().startsWith("The bench is full (5/5)."), loser.getMessage());
        assertEquals(5, rosterSpotRepository.countByTeamAndRoleAndPlayerIsNotNull(team, LineupRole.BENCH));
    }

    @Test
    void oppositeTradesBetweenTheSameTeamsAcceptedTogetherBothComplete() throws Exception {
        AppUser ownerA = data.user();
        AppUser ownerB = data.user();
        FantasyLeague league = data.completedLeague(ownerA);
        FantasyTeam teamA = data.team(league, ownerA, 1);
        FantasyTeam teamB = data.team(league, ownerB, 2);
        // A -> B: A gives an MVP for a 6th Man.  B -> A: B gives a Shooting Boost for a Defense Boost.
        Long aToB = powerUpOffer(teamA, teamB, PowerUpType.MVP, PowerUpType.SIXTH_MAN);
        Long bToA = powerUpOffer(teamB, teamA, PowerUpType.SHOOTING_BOOST, PowerUpType.DEFENSE_BOOST);

        // Each accept locks both teams; without a fixed lock order these two would deadlock.
        List<Throwable> failures = runAtTheSameTime(
                () -> tradeService.acceptOffer(ownerB.getUsername(), league.getId(), aToB),
                () -> tradeService.acceptOffer(ownerA.getUsername(), league.getId(), bToA)
        );

        assertEquals(List.of(), failures.stream().filter(Objects::nonNull).toList());
        assertEquals(TradeStatus.ACCEPTED, tradeOfferRepository.findById(aToB).orElseThrow().getStatus());
        assertEquals(TradeStatus.ACCEPTED, tradeOfferRepository.findById(bToA).orElseThrow().getStatus());
        // Every team starts with 3 of each power-up.
        assertEquals(Map.of(
                PowerUpType.MVP, 2, PowerUpType.SIXTH_MAN, 4,
                PowerUpType.SHOOTING_BOOST, 4, PowerUpType.DEFENSE_BOOST, 2,
                PowerUpType.REBOUNDING_BOOST, 3, PowerUpType.ASSIST_BOOST, 3), inventoryOf(teamA));
    }

    @Test
    void aDoubleTappedPickOnlyCountsOnce() throws Exception {
        AppUser first = data.user();
        AppUser second = data.user();
        FantasyLeague league = data.league(first, draft -> draft.startDraft(Instant.now()));
        data.team(league, first, 1);
        data.team(league, second, 2);
        Player playerA = data.player(true);
        Player playerB = data.player(true);

        List<Throwable> failures = runAtTheSameTime(
                () -> draftService.draftPlayer(first.getUsername(), league.getId(), playerA.getId()),
                () -> draftService.draftPlayer(first.getUsername(), league.getId(), playerB.getId())
        );

        assertEquals(1, failures.stream().filter(Objects::isNull).count(), "Exactly one pick should count.");
        Throwable loser = failures.stream().filter(Objects::nonNull).findFirst().orElseThrow();
        assertTrue(loser.getMessage().startsWith("It's not your turn."), loser.getMessage());
        assertEquals(1, leagueRepository.findById(league.getId()).orElseThrow().getPicksMade());
        assertEquals(1, draftPickRepository.findAllForLeague(league.getId()).size());
    }

    // ------------------------------------------------------------------

    private Long powerUpOffer(FantasyTeam from, FantasyTeam to, PowerUpType given, PowerUpType requested) {
        TradeOffer[] saved = new TradeOffer[1];
        data.inTransaction(() -> {
            TradeOffer offer = new TradeOffer(
                    teamRepository.findById(from.getId()).orElseThrow(),
                    teamRepository.findById(to.getId()).orElseThrow());
            offer.addAsset(new TradeAsset(TradeAssetSide.OFFERED, TradeAssetType.POWER_UP, null, given, 1));
            offer.addAsset(new TradeAsset(TradeAssetSide.REQUESTED, TradeAssetType.POWER_UP, null, requested, 1));
            saved[0] = tradeOfferRepository.save(offer);
        });
        return saved[0].getId();
    }

    private Map<PowerUpType, Integer> inventoryOf(FantasyTeam team) {
        return inventoryRepository.findAllByTeamOrderByType(team).stream()
                .collect(Collectors.toMap(TeamPowerUpInventory::getType, TeamPowerUpInventory::getRemaining));
    }

    /**
     * Runs the tasks on separate threads, released at the same instant. Returns each task's
     * failure, or null where it succeeded, in task order.
     */
    private static List<Throwable> runAtTheSameTime(Runnable... tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
        try {
            CountDownLatch ready = new CountDownLatch(tasks.length);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Throwable>> results = new ArrayList<>();
            for (Runnable task : tasks) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        task.run();
                        return null;
                    } catch (Throwable failure) {
                        return failure;
                    }
                }));
            }
            ready.await();
            go.countDown();
            List<Throwable> failures = new ArrayList<>();
            for (Future<Throwable> result : results) {
                failures.add(result.get(30, TimeUnit.SECONDS));
            }
            return failures;
        } finally {
            pool.shutdownNow();
        }
    }
}
