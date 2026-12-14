package com.example.nba.service;

import com.example.nba.model.LineupRole;
import com.example.nba.model.DraftStatus;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.Player;
import com.example.nba.model.PlayerGameStats;
import com.example.nba.model.PlayerPowerUp;
import com.example.nba.model.PowerUpType;
import com.example.nba.model.RosterSpot;
import com.example.nba.model.RosterTenure;
import com.example.nba.repository.FantasyTeamRepository;
import com.example.nba.repository.PlayerGameStatsRepository;
import com.example.nba.repository.RosterTenureRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScoringServiceTest {

    /** Base stat line used everywhere: 10 pts, 5 reb, 4 ast, 2 stl, 1 blk, 3 tov = 28 fantasy points. */
    private static final double BASE = 28.0;

    /** Draft completed Nov 1, 2025 (Eastern) -> games count from Nov 2. */
    private static final Instant DRAFT_COMPLETED = Instant.parse("2025-11-01T20:00:00Z");
    private static final LocalDate LEAGUE_START = LocalDate.parse("2025-11-02");

    private FantasyTeamRepository teamRepository;
    private PlayerGameStatsRepository statsRepository;
    private RosterTenureRepository tenureRepository;
    private ScoringService service;
    private final List<PlayerGameStats> allStats = new ArrayList<>();
    private final Player player = new Player(23L, "Test Player", true);

    @BeforeEach
    void setUp() {
        teamRepository = mock(FantasyTeamRepository.class);
        statsRepository = mock(PlayerGameStatsRepository.class);
        tenureRepository = mock(RosterTenureRepository.class);
        service = new ScoringService(teamRepository, statsRepository, tenureRepository);
        allStats.clear();
        // Behaves like the real range query over the stats added by each test (single player).
        when(statsRepository.findByPlayerIdAndDateGreaterThanEqualAndDateLessThan(anyLong(), any(), any()))
                .thenAnswer(invocation -> {
                    LocalDate from = invocation.getArgument(1);
                    LocalDate to = invocation.getArgument(2);
                    return allStats.stream()
                            .filter(stat -> !stat.getDate().isBefore(from) && stat.getDate().isBefore(to))
                            .toList();
                });
    }

    // ------------------------------------------------------------------
    // Power-ups
    // ------------------------------------------------------------------

    @Test
    void statBoostOnlyAppliesToGamesWithinItsSevenDayWindow() {
        FantasyTeam team = team(1L, completedLeague());
        RosterSpot spot = new RosterSpot(team, player);
        // Applied Nov 30 (Eastern) -> covers games Dec 1 through Dec 7.
        spot.getPowerUps().add(new PlayerPowerUp(
                spot,
                PowerUpType.SHOOTING_BOOST,
                Instant.parse("2025-12-01T00:00:00Z"),
                Instant.parse("2025-12-08T00:00:00Z")
        ));
        tenures(1L, tenure(team, spot, LineupRole.BENCH, LEAGUE_START, null));
        games("2025-12-03", "2025-12-08");

        assertEquals(66.0, service.getTeamTotalScore(1L));
    }

    @Test
    void categoryBoostsAndStarterPowerUpsStack() {
        FantasyTeam team = team(1L, completedLeague());
        RosterSpot spot = new RosterSpot(team, player);
        Instant appliedAt = Instant.parse("2025-12-01T00:00:00Z");
        Instant expiresAt = Instant.parse("2025-12-08T00:00:00Z");
        for (PowerUpType type : List.of(
                PowerUpType.SHOOTING_BOOST,
                PowerUpType.REBOUNDING_BOOST,
                PowerUpType.ASSIST_BOOST,
                PowerUpType.DEFENSE_BOOST,
                PowerUpType.MVP
        )) {
            spot.getPowerUps().add(new PlayerPowerUp(spot, type, appliedAt, expiresAt));
        }
        tenures(1L, tenure(team, spot, LineupRole.STARTER, LEAGUE_START, null));
        games("2025-12-03");

        assertEquals(236.0, service.getTeamTotalScore(1L));
    }

    @Test
    void sixthManOnlyDoublesBenchGamesDuringItsSevenDayWindow() {
        FantasyTeam team = team(1L, completedLeague());
        RosterSpot spot = new RosterSpot(team, player);
        spot.getPowerUps().add(new PlayerPowerUp(
                spot,
                PowerUpType.SIXTH_MAN,
                Instant.parse("2025-12-01T00:00:00Z"),
                Instant.parse("2025-12-08T00:00:00Z")
        ));
        tenures(1L, tenure(team, spot, LineupRole.BENCH, LEAGUE_START, null));
        games("2025-12-03");

        assertEquals(56.0, service.getTeamTotalScore(1L));
    }

    @Test
    void powerUpAppliedOnGameDayOnlyCountsFromTheNextDay() {
        FantasyTeam team = team(1L, completedLeague());
        RosterSpot spot = new RosterSpot(team, player);
        // 23:00 UTC Dec 5 = 18:00 Eastern Dec 5: that evening's game must not be boosted.
        Instant appliedAt = Instant.parse("2026-12-05T23:00:00Z");
        spot.getPowerUps().add(new PlayerPowerUp(
                spot, PowerUpType.SHOOTING_BOOST, appliedAt, appliedAt.plusSeconds(7 * 24 * 3600)
        ));
        tenures(1L, tenure(team, spot, LineupRole.BENCH, LEAGUE_START, null));
        games("2026-12-05", "2026-12-06");

        // Dec 5 unboosted (28) + Dec 6 with doubled points (38).
        assertEquals(BASE + 38.0, service.getTeamTotalScore(1L));
    }

    // ------------------------------------------------------------------
    // League start
    // ------------------------------------------------------------------

    @Test
    void playersScoreNothingUntilTheDraftCompletes() {
        FantasyLeague league = new FantasyLeague("League", 10);
        league.startDraft();
        FantasyTeam team = team(1L, league);
        team.adjustScore(5);
        tenures(1L, tenure(team, new RosterSpot(team, player), LineupRole.BENCH, LEAGUE_START, null));
        games("2026-12-01");

        assertEquals(DraftStatus.DRAFTING, league.getDraftStatus());
        assertEquals(5.0, service.getTeamTotalScore(1L));
        verify(tenureRepository, never()).findAllForTeam(anyLong());
    }

    @Test
    void onlyGamesAfterTheDraftDayCount() {
        FantasyLeague league = new FantasyLeague("League", 10);
        league.startDraft();
        // 03:00 UTC on Dec 6 is still Dec 5 in New York, so scoring starts Dec 6 (Eastern).
        league.recordPick(1, Instant.parse("2026-12-06T03:00:00Z"));
        FantasyTeam team = team(1L, league);
        tenures(1L, tenure(team, new RosterSpot(team, player), LineupRole.BENCH, LEAGUE_START, null));
        games("2026-12-05", "2026-12-06");

        assertEquals(LocalDate.parse("2026-12-06"), league.getScoringStartDate());
        assertEquals(BASE, service.getTeamTotalScore(1L));
    }

    @Test
    void draftFinishedDuringTheEasternDayStartsScoringTheNextDay() {
        FantasyLeague league = new FantasyLeague("League", 10);
        league.startDraft();
        league.recordPick(1, Instant.parse("2026-12-05T18:00:00Z"));

        assertEquals(LocalDate.parse("2026-12-06"), league.getScoringStartDate());
    }

    // ------------------------------------------------------------------
    // Roster history
    // ------------------------------------------------------------------

    @Test
    void tradedPlayerScoresForEachTeamOnlyWhileOnIt() {
        FantasyTeam teamA = team(1L, completedLeague());
        FantasyTeam teamB = team(2L, completedLeague());
        LocalDate tradeEffective = LocalDate.parse("2026-12-10");
        tenures(1L, tenure(teamA, new RosterSpot(teamA, player), LineupRole.BENCH, LEAGUE_START, tradeEffective));
        tenures(2L, tenure(teamB, new RosterSpot(teamB, player), LineupRole.BENCH, tradeEffective, null));
        games("2026-12-08", "2026-12-12");

        assertEquals(BASE, service.getTeamTotalScore(1L));
        assertEquals(BASE, service.getTeamTotalScore(2L));
    }

    @Test
    void starterChangeOnlyAffectsLaterGames() {
        FantasyTeam team = team(1L, completedLeague());
        RosterSpot spot = new RosterSpot(team, player);
        LocalDate promoted = LocalDate.parse("2026-12-10");
        tenures(1L,
                tenure(team, spot, LineupRole.BENCH, LEAGUE_START, promoted),
                tenure(team, spot, LineupRole.STARTER, promoted, null));
        games("2026-12-08", "2026-12-12");

        // Dec 8 on the bench (28) + Dec 12 as a starter (56).
        assertEquals(BASE + 2 * BASE, service.getTeamTotalScore(1L));
    }

    // ------------------------------------------------------------------
    // Reserves
    // ------------------------------------------------------------------

    @Test
    void reservesScoreNothingEvenWithAPowerUp() {
        FantasyTeam team = team(1L, completedLeague());
        RosterSpot spot = new RosterSpot(team, player);
        spot.getPowerUps().add(new PlayerPowerUp(
                spot,
                PowerUpType.SHOOTING_BOOST,
                Instant.parse("2025-12-01T00:00:00Z"),
                Instant.parse("2025-12-08T00:00:00Z")
        ));
        tenures(1L, tenure(team, spot, LineupRole.RESERVE, LEAGUE_START, null));
        games("2025-12-03", "2025-12-04");

        assertEquals(0.0, service.getTeamTotalScore(1L));
    }

    @Test
    void movingToReservesOnlyStopsScoringForLaterGames() {
        FantasyTeam team = team(1L, completedLeague());
        RosterSpot spot = new RosterSpot(team, player);
        LocalDate demoted = LocalDate.parse("2026-12-10");
        tenures(1L,
                tenure(team, spot, LineupRole.BENCH, LEAGUE_START, demoted),
                tenure(team, spot, LineupRole.RESERVE, demoted, null));
        games("2026-12-08", "2026-12-12");

        // Dec 8 on the bench counts; Dec 12 as a reserve doesn't.
        assertEquals(BASE, service.getTeamTotalScore(1L));
    }

    // ------------------------------------------------------------------
    // Per-player points
    // ------------------------------------------------------------------

    @Test
    void playerPointsOnlyCountThatPlayersTenuresOnTheTeam() {
        FantasyTeam team = team(1L, completedLeague());
        RosterSpot spot = new RosterSpot(team, player);
        Player teammate = new Player(24L, "Teammate", true);
        RosterTenure teammateTenure = new RosterTenure(
                team, teammate, new RosterSpot(team, teammate), LineupRole.STARTER, LEAGUE_START);
        LocalDate promoted = LocalDate.parse("2026-12-10");
        tenures(1L,
                tenure(team, spot, LineupRole.BENCH, LEAGUE_START, promoted),
                tenure(team, spot, LineupRole.STARTER, promoted, null),
                teammateTenure);
        team.adjustScore(100);
        games("2026-12-08", "2026-12-12");

        // Bench game (28) + starter game (56); the teammate and traded points are excluded.
        assertEquals(BASE + 2 * BASE, service.getPlayerPointsForTeam(1L, 23L));
    }

    @Test
    void playerPointsAreZeroBeforeTheDraftCompletes() {
        FantasyLeague league = new FantasyLeague("League", 10);
        league.startDraft();
        FantasyTeam team = team(1L, league);
        tenures(1L, tenure(team, new RosterSpot(team, player), LineupRole.STARTER, LEAGUE_START, null));
        games("2026-12-08");

        assertEquals(0.0, service.getPlayerPointsForTeam(1L, 23L));
    }

    // ------------------------------------------------------------------

    private static FantasyLeague completedLeague() {
        FantasyLeague league = new FantasyLeague("League", 10);
        league.startDraft();
        league.recordPick(1, DRAFT_COMPLETED);
        return league;
    }

    private FantasyTeam team(Long id, FantasyLeague league) {
        FantasyTeam team = new FantasyTeam("Team " + id, null, league);
        team.setId(id);
        when(teamRepository.findById(id)).thenReturn(Optional.of(team));
        return team;
    }

    private RosterTenure tenure(FantasyTeam team, RosterSpot spot, LineupRole role, LocalDate start, LocalDate end) {
        RosterTenure tenure = new RosterTenure(team, player, spot, role, start);
        if (end != null) {
            tenure.close(end);
        }
        return tenure;
    }

    private void tenures(Long teamId, RosterTenure... tenures) {
        when(tenureRepository.findAllForTeam(teamId)).thenReturn(List.of(tenures));
    }

    private void games(String... dates) {
        for (String date : dates) {
            allStats.add(new PlayerGameStats(player, LocalDate.parse(date), 10, 5, 4, 2, 1, 3));
        }
    }
}
