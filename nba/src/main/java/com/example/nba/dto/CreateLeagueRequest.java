package com.example.nba.dto;

public record CreateLeagueRequest(
        String name,
        Integer maxTeams,
        String teamName
) {}
