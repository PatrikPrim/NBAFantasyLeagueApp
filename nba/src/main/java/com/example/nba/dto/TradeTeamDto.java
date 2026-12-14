package com.example.nba.dto;

import java.util.List;

public record TradeTeamDto(
        Long id,
        String name,
        String ownerName,
        double score,
        List<PowerUpInventoryDto> powerUps
) {}
