package com.example.nba.service;

import com.example.nba.dto.ActivePowerUpDto;
import com.example.nba.dto.PlayerStatsDto;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.Player;
import com.example.nba.model.PlayerGameStats;
import com.example.nba.model.RosterSpot;
import com.example.nba.repository.FantasyLeagueRepository;
import com.example.nba.repository.PlayerGameStatsRepository;
import com.example.nba.repository.PlayerRepository;
import com.example.nba.repository.RosterSpotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

@Service
public class PlayerStatsService {

    private final FantasyLeagueRepository leagueRepository;
    private final PlayerRepository playerRepository;
    private final PlayerGameStatsRepository gameStatsRepository;
    private final RosterSpotRepository rosterSpotRepository;
    private final ScoringService scoringService;

    public PlayerStatsService(FantasyLeagueRepository leagueRepository,
                              PlayerRepository playerRepository,
                              PlayerGameStatsRepository gameStatsRepository,
                              RosterSpotRepository rosterSpotRepository,
                              ScoringService scoringService) {
        this.leagueRepository = leagueRepository;
        this.playerRepository = playerRepository;
        this.gameStatsRepository = gameStatsRepository;
        this.rosterSpotRepository = rosterSpotRepository;
        this.scoringService = scoringService;
    }

    @Transactional(readOnly = true)
    public PlayerStatsDto getPlayerStats(Long leagueId, Long playerId, String username) {
        FantasyLeague league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new IllegalArgumentException("League not found."));
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new IllegalArgumentException("Player not found."));

        List<PlayerGameStats> games = gameStatsRepository.findByPlayerId(playerId);
        RosterSpot spot = rosterSpotRepository.findInLeagueByPlayerId(leagueId, playerId).orElse(null);
        FantasyTeam team = spot != null ? spot.getFantasyTeam() : null;

        Instant now = Instant.now();
        List<ActivePowerUpDto> powerUps = spot == null ? List.of() : spot.getPowerUps().stream()
                .filter(powerUp -> powerUp.isActiveAt(now))
                .sorted(Comparator.comparing(powerUp -> powerUp.getLastGameDate()))
                .map(powerUp -> new ActivePowerUpDto(
                        powerUp.getType(), powerUp.getFirstGameDate(), powerUp.getLastGameDate()))
                .toList();

        return new PlayerStatsDto(
                player.getId(),
                player.getFullName(),
                player.getIsActive(),
                games.size(),
                average(games, PlayerGameStats::getPoints),
                average(games, PlayerGameStats::getRebounds),
                average(games, PlayerGameStats::getAssists),
                average(games, PlayerGameStats::getSteals),
                average(games, PlayerGameStats::getBlocks),
                average(games, PlayerGameStats::getFantasyPoints),
                team != null ? team.getId() : null,
                team != null ? team.getName() : null,
                team != null && team.getOwner() != null && username.equals(team.getOwner().getUsername()),
                spot != null ? spot.getRole() : null,
                powerUps,
                team != null ? scoringService.getPlayerPointsForTeam(team.getId(), playerId) : null,
                league.getScoringStartDate()
        );
    }

    private static double average(List<PlayerGameStats> games, ToDoubleFunction<PlayerGameStats> stat) {
        return games.stream().mapToDouble(stat).average().orElse(0.0);
    }
}
