package com.example.nba.model;

import java.util.Collection;

/**
 * Where a rostered player sits in the lineup. Starters score double, bench players score normally
 * and reserves don't score at all. Starters and bench are capped; everyone else is a reserve.
 */
public enum LineupRole {
    STARTER("starters", 5, 2.0),
    BENCH("bench", 5, 1.0),
    RESERVE("reserves", null, 0.0);

    private final String groupName;
    private final Integer limit;
    private final double scoreMultiplier;

    LineupRole(String groupName, Integer limit, double scoreMultiplier) {
        this.groupName = groupName;
        this.limit = limit;
        this.scoreMultiplier = scoreMultiplier;
    }

    /** Plural name used in messages ("starters", "bench", "reserves"). */
    public String getGroupName() { return groupName; }

    /** Maximum players in this role, or null if unlimited. */
    public Integer getLimit() { return limit; }

    public double getScoreMultiplier() { return scoreMultiplier; }

    /** "The starters are full (5/5)." / "The bench is full (5/5)." */
    public String fullMessage() {
        return "The " + groupName + (this == BENCH ? " is" : " are") + " full (" + limit + "/" + limit + ").";
    }

    /**
     * Role for a player joining a roster (draft pick or trade): the first role with room, in the
     * order starters, bench, reserves. Only spots holding a player count.
     */
    public static LineupRole firstOpenRole(Collection<RosterSpot> spots) {
        for (LineupRole role : values()) {
            if (role.limit == null) {
                return role;
            }
            long filled = spots.stream()
                    .filter(spot -> spot.getPlayer() != null && spot.getRole() == role)
                    .count();
            if (filled < role.limit) {
                return role;
            }
        }
        return RESERVE;
    }
}
