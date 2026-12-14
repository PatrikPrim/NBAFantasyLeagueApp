package com.example.nba.dto;

import com.example.nba.model.PowerUpType;

import java.time.LocalDate;

/** A power-up on a roster spot and the game dates it boosts (both inclusive). */
public record ActivePowerUpDto(
        PowerUpType type,
        LocalDate firstGameDate,
        LocalDate lastGameDate
) {}
