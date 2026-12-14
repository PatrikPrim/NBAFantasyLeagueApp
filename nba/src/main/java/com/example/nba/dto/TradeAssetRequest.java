package com.example.nba.dto;

import com.example.nba.model.PowerUpType;
import com.example.nba.model.TradeAssetType;

public record TradeAssetRequest(
        TradeAssetType type,
        Long playerId,
        PowerUpType powerUpType,
        double quantity
) {}
