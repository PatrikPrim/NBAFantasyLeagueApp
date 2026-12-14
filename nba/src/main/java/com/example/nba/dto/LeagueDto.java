package com.example.nba.dto;

import com.example.nba.model.DraftStatus;

public record LeagueDto(
        Long id,
        String name,
        Integer maxTeams,
        int currentTeams,
        boolean joined,
        Long myTeamId,
        String myTeamName,
        DraftStatus draftStatus,
        boolean creator,
        /** The draft is running and the user's team is on the clock. */
        boolean myTurnToPick,
        /** Time left for the user's pick, measured on the server; null unless {@code myTurnToPick}. */
        Long pickMillisRemaining
) {}
