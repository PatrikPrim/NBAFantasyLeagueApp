package com.example.nba.service;

import com.example.nba.model.FantasyLeague;
import com.example.nba.repository.FantasyLeagueRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Enforces the per-pick time limit: every few seconds, any draft whose team on the clock has run
 * out of time gets a random available player drafted for that team. Each league is handled in its
 * own transaction (via {@link DraftService#autoPickIfOverdue}), so one failing league doesn't block
 * the others.
 */
@Component
public class DraftClock {

    private static final Logger log = LoggerFactory.getLogger(DraftClock.class);

    private final FantasyLeagueRepository leagueRepository;
    private final DraftService draftService;

    public DraftClock(FantasyLeagueRepository leagueRepository, DraftService draftService) {
        this.leagueRepository = leagueRepository;
        this.draftService = draftService;
    }

    @Scheduled(fixedDelay = 5, timeUnit = TimeUnit.SECONDS)
    public void enforcePickDeadlines() {
        Instant cutoff = Instant.now().minus(FantasyLeague.PICK_TIME_LIMIT);
        for (Long leagueId : leagueRepository.findDraftsNeedingClockAction(cutoff)) {
            try {
                draftService.autoPickIfOverdue(leagueId).ifPresent(log::info);
            } catch (RuntimeException e) {
                log.warn("Automatic pick failed for league {}: {}", leagueId, e.getMessage());
            }
        }
    }
}
