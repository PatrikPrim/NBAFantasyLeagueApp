package com.example.nba.dto;

import com.example.nba.model.TradeStatus;

import java.time.Instant;
import java.util.List;

public record TradeOfferDto(
        Long id,
        Long offeringTeamId,
        String offeringTeamName,
        String offeringOwnerName,
        Long receivingTeamId,
        String receivingTeamName,
        String receivingOwnerName,
        TradeStatus status,
        Instant createdAt,
        /** When a pending offer is withdrawn automatically. */
        Instant expiresAt,
        List<TradeAssetDto> assets
) {}
