package com.example.nba.dto;

import com.example.nba.model.LineupRole;
import com.example.nba.model.PowerUpType;

import java.util.List;

public record LeaguePlayerDto(
        Long id,
        String fullName,
        Boolean isActive,
        boolean drafted,
        String draftedByTeamName,
        boolean myRosterPlayer,
        /** Lineup role on the holding team; null if not rostered. */
        LineupRole role,
        List<PowerUpType> activePowerUps
) {}
