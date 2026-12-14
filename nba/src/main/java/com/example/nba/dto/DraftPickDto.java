package com.example.nba.dto;

public record DraftPickDto(
        int pickNumber,
        int round,
        Long teamId,
        String teamName,
        Long playerId,
        String playerName,
        /** The team ran out of time and this player was drafted for it at random. */
        boolean autoPicked
) {}
