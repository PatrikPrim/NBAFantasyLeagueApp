package com.example.nba.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Maps real-world moments to NBA game dates for scoring.
 *
 * <p>Game stats only carry a date (US Eastern), not a tip-off time. So that nothing can be
 * applied retroactively to a game that has already been played, every scoring-relevant change
 * (draft completion, roster moves, lineup changes, power-ups) takes effect from the
 * <em>next</em> Eastern game day.
 */
public final class ScoringCalendar {

    public static final ZoneId NBA_ZONE = ZoneId.of("America/New_York");

    private ScoringCalendar() {}

    /** First game date affected by a change made at {@code moment}. */
    public static LocalDate effectiveDate(Instant moment) {
        return moment.atZone(NBA_ZONE).toLocalDate().plusDays(1);
    }
}
