package com.example.nba.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnakeDraftTest {

    @Test
    void orderReversesEveryRound() {
        List<Integer> firstNinePicks = new ArrayList<>();
        for (int pick = 0; pick < 9; pick++) {
            firstNinePicks.add(SnakeDraft.orderIndexFor(pick, 3));
        }
        assertEquals(List.of(0, 1, 2, 2, 1, 0, 0, 1, 2), firstNinePicks);
    }

    @Test
    void roundsAreOneBased() {
        assertEquals(1, SnakeDraft.roundFor(0, 4));
        assertEquals(1, SnakeDraft.roundFor(3, 4));
        assertEquals(2, SnakeDraft.roundFor(4, 4));
    }

    @Test
    void draftLeavesOneRosterSpotOpenForUnevenTrades() {
        assertEquals(14, SnakeDraft.ROUNDS);
        assertEquals(TeamInitializationService.ROSTER_SIZE - 1, SnakeDraft.ROUNDS);
        assertEquals(56, SnakeDraft.totalPicks(4));
    }

    @Test
    void teamOnTheClockFollowsDraftPositionsInSnakeOrder() {
        com.example.nba.model.FantasyTeam a = team(1L, 2);
        com.example.nba.model.FantasyTeam b = team(2L, 1);
        java.util.List<com.example.nba.model.FantasyTeam> teams = java.util.List.of(a, b);

        // Position 1 (team b) picks first; round 2 reverses, so b also has pick 4.
        assertEquals(b, SnakeDraft.teamOnTheClock(teams, 0));
        assertEquals(a, SnakeDraft.teamOnTheClock(teams, 1));
        assertEquals(a, SnakeDraft.teamOnTheClock(teams, 2));
        assertEquals(b, SnakeDraft.teamOnTheClock(teams, 3));
        org.junit.jupiter.api.Assertions.assertNull(SnakeDraft.teamOnTheClock(java.util.List.of(), 0));
    }

    private static com.example.nba.model.FantasyTeam team(Long id, int draftPosition) {
        com.example.nba.model.FantasyTeam team = new com.example.nba.model.FantasyTeam();
        team.setId(id);
        team.setDraftPosition(draftPosition);
        return team;
    }
}
