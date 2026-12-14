package com.example.nba.dto;

/** A team in the league's draft order. {@code position} is null until the draft starts. */
public record DraftOrderEntryDto(
        Long teamId,
        String teamName,
        String ownerName,
        Integer position
) {}
