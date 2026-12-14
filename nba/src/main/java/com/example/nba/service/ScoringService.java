package com.example.nba.service;

import com.example.nba.model.LineupRole;
import com.example.nba.model.DraftStatus;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.PlayerGameStats;
import com.example.nba.model.PlayerPowerUp;
import com.example.nba.model.PowerUpType;
import com.example.nba.model.RosterTenure;
import com.example.nba.repository.FantasyTeamRepository;
import com.example.nba.repository.PlayerGameStatsRepository;
import com.example.nba.repository.RosterTenureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A team's score is computed from its roster history: each game counts for the team that held
 * the player on that game date, with the lineup role and power-ups in effect on that date.
 * Trades and lineup changes therefore never move or re-weight points from games already played.
 */
@Service
public class ScoringService {

    // Upper bound for open tenures (kept within PostgreSQL's date range).
    private static final LocalDate LATEST = LocalDate.of(9999, 12, 31);

    private final FantasyTeamRepository teamRepository;
    private final PlayerGameStatsRepository gameStatsRepository;
    private final RosterTenureRepository tenureRepository;

    public ScoringService(FantasyTeamRepository teamRepository,
                          PlayerGameStatsRepository gameStatsRepository,
                          RosterTenureRepository tenureRepository) {
        this.teamRepository = teamRepository;
        this.gameStatsRepository = gameStatsRepository;
        this.tenureRepository = tenureRepository;
    }

    @Transactional(readOnly = true)
    public double getTeamTotalScore(Long teamId) {
        FantasyTeam team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        // Players only score once the league has started, i.e. after the draft is complete.
        FantasyLeague league = team.getLeague();
        if (league.getDraftStatus() != DraftStatus.COMPLETED) {
            return team.getScoreAdjustment();
        }
        LocalDate scoringStart = league.getScoringStartDate();

        double totalScore = tenureRepository.findAllForTeam(teamId).stream()
                .mapToDouble(tenure -> scoreTenure(tenure, scoringStart))
                .sum();

        return totalScore + team.getScoreAdjustment();
    }

    /**
     * Fantasy points one player has earned for one team, with the same rules as the team total
     * (only games while on that team, with the role and power-ups in effect on each game date).
     * Traded points ({@code scoreAdjustment}) are team-level and not included.
     */
    @Transactional(readOnly = true)
    public double getPlayerPointsForTeam(Long teamId, Long playerId) {
        FantasyTeam team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));
        FantasyLeague league = team.getLeague();
        if (league.getDraftStatus() != DraftStatus.COMPLETED) {
            return 0.0;
        }
        LocalDate scoringStart = league.getScoringStartDate();

        return tenureRepository.findAllForTeam(teamId).stream()
                .filter(tenure -> tenure.getPlayer().getId().equals(playerId))
                .mapToDouble(tenure -> scoreTenure(tenure, scoringStart))
                .sum();
    }

    private double scoreTenure(RosterTenure tenure, LocalDate scoringStart) {
        LocalDate from = tenure.getStartDate().isAfter(scoringStart) ? tenure.getStartDate() : scoringStart;
        LocalDate to = tenure.getEndDate() != null ? tenure.getEndDate() : LATEST;
        if (!from.isBefore(to)) {
            return 0.0;
        }
        List<PlayerGameStats> stats = gameStatsRepository.findByPlayerIdAndDateGreaterThanEqualAndDateLessThan(
                tenure.getPlayer().getId(), from, to);
        return stats.stream()
                .mapToDouble(stat -> scoreGame(stat, tenure))
                .sum();
    }

    private static double scoreGame(PlayerGameStats stat, RosterTenure tenure) {
        Set<PowerUpType> activePowerUps = tenure.getRosterSpot().getPowerUps().stream()
                .filter(powerUp -> powerUp.isActiveFor(stat.getDate()))
                .map(PlayerPowerUp::getType)
                .collect(Collectors.toSet());
        LineupRole role = tenure.getRole();
        // Starters 2x, bench 1x, reserves 0x (reserves score nothing, whatever the power-ups).
        double gameScore = calculateBoostedPoints(stat, activePowerUps) * role.getScoreMultiplier();
        if ((role == LineupRole.STARTER && activePowerUps.contains(PowerUpType.MVP))
                || (role == LineupRole.BENCH && activePowerUps.contains(PowerUpType.SIXTH_MAN))) {
            gameScore *= 2;
        }
        return gameScore;
    }

    private static double calculateBoostedPoints(
            PlayerGameStats stat,
            Set<PowerUpType> activePowerUps
    ) {
        double pointsMultiplier = activePowerUps.contains(PowerUpType.SHOOTING_BOOST) ? 2 : 1;
        double reboundsMultiplier = activePowerUps.contains(PowerUpType.REBOUNDING_BOOST) ? 2 : 1;
        double assistsMultiplier = activePowerUps.contains(PowerUpType.ASSIST_BOOST) ? 2 : 1;
        double defenseMultiplier = activePowerUps.contains(PowerUpType.DEFENSE_BOOST) ? 2 : 1;

        return stat.getPoints() * pointsMultiplier
                + stat.getRebounds() * 1.2 * reboundsMultiplier
                + stat.getAssists() * 1.5 * assistsMultiplier
                + stat.getSteals() * 3.0 * defenseMultiplier
                + stat.getBlocks() * 3.0 * defenseMultiplier
                - stat.getTurnovers();
    }
}
