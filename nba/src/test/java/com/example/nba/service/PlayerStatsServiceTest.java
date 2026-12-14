package com.example.nba.service;

import com.example.nba.model.LineupRole;
import com.example.nba.dto.PlayerStatsDto;
import com.example.nba.model.AppUser;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.Player;
import com.example.nba.model.PlayerGameStats;
import com.example.nba.model.PlayerPowerUp;
import com.example.nba.model.PowerUpType;
import com.example.nba.model.RosterSpot;
import com.example.nba.repository.FantasyLeagueRepository;
import com.example.nba.repository.PlayerGameStatsRepository;
import com.example.nba.repository.PlayerRepository;
import com.example.nba.repository.RosterSpotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyLong;

class PlayerStatsServiceTest {

    private static final Long LEAGUE_ID = 1L;
    private static final Long PLAYER_ID = 23L;

    private PlayerRepository playerRepository;
    private PlayerGameStatsRepository statsRepository;
    private RosterSpotRepository rosterSpotRepository;
    private ScoringService scoringService;
    private PlayerStatsService service;
    private final Player player = new Player(PLAYER_ID, "Test Player", true);

    @BeforeEach
    void setUp() {
        FantasyLeagueRepository leagueRepository = mock(FantasyLeagueRepository.class);
        playerRepository = mock(PlayerRepository.class);
        statsRepository = mock(PlayerGameStatsRepository.class);
        rosterSpotRepository = mock(RosterSpotRepository.class);
        scoringService = mock(ScoringService.class);
        service = new PlayerStatsService(
                leagueRepository, playerRepository, statsRepository, rosterSpotRepository, scoringService);

        when(leagueRepository.findById(LEAGUE_ID)).thenReturn(Optional.of(new FantasyLeague("League", 10)));
        when(playerRepository.findById(PLAYER_ID)).thenReturn(Optional.of(player));
        when(rosterSpotRepository.findInLeagueByPlayerId(LEAGUE_ID, PLAYER_ID)).thenReturn(Optional.empty());
    }

    @Test
    void averagesCoverEveryGameOnRecord() {
        when(statsRepository.findByPlayerId(PLAYER_ID)).thenReturn(List.of(
                game("2025-11-01", 20, 10, 4, 2, 0, 2),
                game("2025-11-03", 30, 6, 8, 0, 3, 4)
        ));

        PlayerStatsDto stats = service.getPlayerStats(LEAGUE_ID, PLAYER_ID, "me");

        assertEquals(2, stats.gamesPlayed());
        assertEquals(25.0, stats.pointsPerGame());
        assertEquals(8.0, stats.reboundsPerGame());
        assertEquals(6.0, stats.assistsPerGame());
        assertEquals(1.0, stats.stealsPerGame());
        assertEquals(1.5, stats.blocksPerGame());
        // (20 + 12 + 6 + 6 - 2) and (30 + 7.2 + 12 + 9 - 4) averaged.
        assertEquals((42.0 + 54.2) / 2, stats.fantasyPointsPerGame(), 1e-9);
    }

    @Test
    void undraftedPlayerHasNoTeamOrEarnedPoints() {
        when(statsRepository.findByPlayerId(PLAYER_ID)).thenReturn(List.of());

        PlayerStatsDto stats = service.getPlayerStats(LEAGUE_ID, PLAYER_ID, "me");

        assertEquals(0, stats.gamesPlayed());
        assertEquals(0.0, stats.pointsPerGame());
        assertNull(stats.fantasyTeamName());
        assertNull(stats.fantasyPointsEarned());
        assertFalse(stats.myPlayer());
        assertTrue(stats.activePowerUps().isEmpty());
        verify(scoringService, never()).getPlayerPointsForTeam(anyLong(), anyLong());
    }

    @Test
    void rosteredPlayerShowsTeamPointsAndOnlyActivePowerUps() {
        AppUser owner = new AppUser();
        owner.setUsername("me");
        FantasyTeam team = new FantasyTeam("My Team", owner, new FantasyLeague("League", 10));
        team.setId(7L);
        RosterSpot spot = new RosterSpot(team, player);
        spot.setRole(LineupRole.STARTER);
        Instant now = Instant.now();
        spot.getPowerUps().add(new PlayerPowerUp(
                spot, PowerUpType.MVP, now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(6))));
        spot.getPowerUps().add(new PlayerPowerUp(
                spot, PowerUpType.SHOOTING_BOOST, now.minus(Duration.ofDays(10)), now.minus(Duration.ofDays(3))));
        when(rosterSpotRepository.findInLeagueByPlayerId(LEAGUE_ID, PLAYER_ID)).thenReturn(Optional.of(spot));
        when(statsRepository.findByPlayerId(PLAYER_ID)).thenReturn(List.of());
        when(scoringService.getPlayerPointsForTeam(7L, PLAYER_ID)).thenReturn(123.4);

        PlayerStatsDto stats = service.getPlayerStats(LEAGUE_ID, PLAYER_ID, "me");

        assertEquals("My Team", stats.fantasyTeamName());
        assertTrue(stats.myPlayer());
        assertEquals(LineupRole.STARTER, stats.role());
        assertEquals(123.4, stats.fantasyPointsEarned());
        assertEquals(1, stats.activePowerUps().size());
        assertEquals(PowerUpType.MVP, stats.activePowerUps().get(0).type());
    }

    @Test
    void unknownPlayerIsRejected() {
        when(playerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.getPlayerStats(LEAGUE_ID, 99L, "me"));
    }

    private PlayerGameStats game(String date, int pts, int reb, int ast, int stl, int blk, int tov) {
        return new PlayerGameStats(player, LocalDate.parse(date), pts, reb, ast, stl, blk, tov);
    }
}
