package com.example.nba.dto;

import com.example.nba.model.LineupRole;
import com.example.nba.model.PowerUpType;
import com.example.nba.model.TradeAssetSide;
import com.example.nba.model.TradeAssetType;
import com.example.nba.model.PowerUpType;

public record TradeAssetDto(
        TradeAssetSide side,
        TradeAssetType type,
        Long playerId,
        String playerName,
        PowerUpType powerUpType,
        double quantity,
        /** Lineup role on the holding team; null if not rostered. */
        LineupRole role,
        java.util.List<PowerUpType> activePowerUps
) {}
