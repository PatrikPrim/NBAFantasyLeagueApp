package com.example.nba.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

// Note: Player IDs are integers in the DTO
public record GameStatDto(
        @JsonProperty("player_id") Integer playerId,
        @JsonProperty("game_date") LocalDate gameDate, // Jackson will automatically convert the string
        int points,
        int rebounds,
        int assists,
        int steals,
        int blocks,
        int turnovers
) {}
