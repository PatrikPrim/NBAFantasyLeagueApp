package com.example.nba.dto;

import java.util.List;

public record CreateTradeRequest(
        Long receivingTeamId,
        List<TradeAssetRequest> offered,
        List<TradeAssetRequest> requested
) {}
