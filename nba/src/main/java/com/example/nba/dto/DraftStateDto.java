package com.example.nba.dto;

import com.example.nba.model.DraftStatus;

import java.time.LocalDate;
import java.util.List;

/**
 * Snapshot of a league's draft. The pick/round/on-the-clock fields are only set while
 * the draft is in progress.
 */
public record DraftStateDto(
        Long leagueId,
        DraftStatus status,
        boolean creator,
        boolean canStart,
        int teamCount,
        int rounds,
        int totalPicks,
        Integer currentPickNumber,
        Integer currentRound,
        Long onTheClockTeamId,
        String onTheClockTeamName,
        Long myTeamId,
        boolean myTurn,
        /** Time left for the current pick, measured on the server; null unless drafting. */
        Long pickMillisRemaining,
        int pickTimeLimitSeconds,
        List<DraftOrderEntryDto> order,
        List<DraftPickDto> picks,
        /** First game date that counts for scoring; null until the draft completes. */
        LocalDate scoringStartDate
) {}
