package com.example.nba.service;

import com.example.nba.model.FantasyTeam;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Pick-order arithmetic for a snake draft: round 1 runs in draft-position order,
 * round 2 in reverse, round 3 forward again, and so on.
 */
public final class SnakeDraft {

    /**
     * One fewer than the roster limit: every team leaves the draft with an open spot, which makes
     * uneven trades (such as 2-for-1) possible without breaking the roster limit.
     */
    public static final int ROUNDS = TeamInitializationService.ROSTER_SIZE - 1;

    /** Draft order: by draft position (assigned when the draft starts), ties broken by team id. */
    public static final Comparator<FantasyTeam> DRAFT_ORDER = Comparator
            .comparing(FantasyTeam::getDraftPosition, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(FantasyTeam::getId);

    private SnakeDraft() {}

    /** The team due to make pick {@code picksMade} (0-based), or null if there are no teams. */
    public static FantasyTeam teamOnTheClock(Collection<FantasyTeam> teams, int picksMade) {
        if (teams.isEmpty()) {
            return null;
        }
        List<FantasyTeam> order = teams.stream().sorted(DRAFT_ORDER).toList();
        return order.get(orderIndexFor(picksMade, order.size()));
    }

    public static int totalPicks(int teamCount) {
        return teamCount * ROUNDS;
    }

    /** 1-based round for a 0-based overall pick index. */
    public static int roundFor(int pickIndex, int teamCount) {
        return pickIndex / teamCount + 1;
    }

    /** 0-based index into the draft order (sorted by draft position) of the team picking at {@code pickIndex}. */
    public static int orderIndexFor(int pickIndex, int teamCount) {
        if (teamCount <= 0) {
            throw new IllegalArgumentException("A draft needs at least one team.");
        }
        int round = pickIndex / teamCount;
        int positionInRound = pickIndex % teamCount;
        return round % 2 == 0 ? positionInRound : teamCount - 1 - positionInRound;
    }
}
