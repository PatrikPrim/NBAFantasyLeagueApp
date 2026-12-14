package com.example.nba.dto;

import com.example.nba.model.LineupRole;
import java.time.LocalDate;
import java.util.List;

/**
 * A player's season averages plus their situation in one league.
 *
 * <p>Averages cover every game on record. {@code fantasyPointsEarned} is what the player has
 * scored for the fantasy team that currently holds them (null if undrafted in this league).
 */
public record PlayerStatsDto(
        Long playerId,
        String fullName,
        Boolean isActive,
        int gamesPlayed,
        double pointsPerGame,
        double reboundsPerGame,
        double assistsPerGame,
        double stealsPerGame,
        double blocksPerGame,
        double fantasyPointsPerGame,
        Long fantasyTeamId,
        String fantasyTeamName,
        boolean myPlayer,
        /** Lineup role on the holding team; null if not rostered. */
        LineupRole role,
        List<ActivePowerUpDto> activePowerUps,
        Double fantasyPointsEarned,
        LocalDate scoringStartDate
) {}
