package com.example.nba.service;

import com.example.nba.model.RosterSpot;
import com.example.nba.model.RosterTenure;
import com.example.nba.model.ScoringCalendar;
import com.example.nba.repository.RosterTenureRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Records who held each player, and in what lineup role, over time, so scoring never
 * applies a later roster or lineup change to games that were already played.
 * Every change takes effect from the next game day (see {@link ScoringCalendar}).
 */
@Service
public class RosterHistoryService {

    private final RosterTenureRepository tenureRepository;

    public RosterHistoryService(RosterTenureRepository tenureRepository) {
        this.tenureRepository = tenureRepository;
    }

    /** Call after {@code spot} has received a player (draft or trade). */
    public void playerJoined(RosterSpot spot, Instant at) {
        openTenure(spot, ScoringCalendar.effectiveDate(at));
    }

    /** Call before {@code spot}'s player is removed (trade). */
    public void playerLeft(RosterSpot spot, Instant at) {
        closeOpenTenure(spot, ScoringCalendar.effectiveDate(at));
    }

    /** Call after {@code spot}'s lineup role has changed. */
    public void roleChanged(RosterSpot spot, Instant at) {
        LocalDate effective = ScoringCalendar.effectiveDate(at);
        closeOpenTenure(spot, effective);
        openTenure(spot, effective);
    }

    private void openTenure(RosterSpot spot, LocalDate startDate) {
        tenureRepository.save(new RosterTenure(
                spot.getFantasyTeam(),
                spot.getPlayer(),
                spot,
                spot.getRole(),
                startDate
        ));
    }

    private void closeOpenTenure(RosterSpot spot, LocalDate endDate) {
        tenureRepository.findByRosterSpotAndEndDateIsNull(spot).ifPresent(tenure -> {
            if (tenure.wouldBeEmptyIfClosedAt(endDate)) {
                // Opened earlier today and never in effect for a game; drop it.
                tenureRepository.delete(tenure);
            } else {
                tenure.close(endDate);
                tenureRepository.save(tenure);
            }
        });
    }
}
