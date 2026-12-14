package com.example.nba.dto;

import com.example.nba.model.PowerUpType;

public record PowerUpInventoryDto(PowerUpType type, int remaining) {}
