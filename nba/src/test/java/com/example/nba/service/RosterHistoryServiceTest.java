package com.example.nba.service;

import com.example.nba.model.LineupRole;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.Player;
import com.example.nba.model.RosterSpot;
import com.example.nba.model.RosterTenure;
import com.example.nba.repository.RosterTenureRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RosterHistoryServiceTest {

    // 03:00 UTC Dec 6 = 22:00 Eastern Dec 5 -> changes take effect from Dec 6 games.
    private static final Instant EVENING_DEC_5 = Instant.parse("2026-12-06T03:00:00Z");
    private static final LocalDate DEC_6 = LocalDate.parse("2026-12-06");

    private RosterTenureRepository tenureRepository;
    private RosterHistoryService service;
    private FantasyTeam team;
    private Player player;
    private RosterSpot spot;

    @BeforeEach
    void setUp() {
        tenureRepository = mock(RosterTenureRepository.class);
        service = new RosterHistoryService(tenureRepository);
        team = new FantasyTeam();
        player = new Player(23L, "Test Player", true);
        spot = new RosterSpot(team, player);
    }

    @Test
    void joiningOpensTenureFromTheNextGameDay() {
        service.playerJoined(spot, EVENING_DEC_5);

        ArgumentCaptor<RosterTenure> saved = ArgumentCaptor.forClass(RosterTenure.class);
        verify(tenureRepository).save(saved.capture());
        assertSame(team, saved.getValue().getTeam());
        assertSame(player, saved.getValue().getPlayer());
        assertEquals(DEC_6, saved.getValue().getStartDate());
        assertNull(saved.getValue().getEndDate());
    }

    @Test
    void leavingClosesOpenTenureAtTheNextGameDay() {
        RosterTenure open = new RosterTenure(team, player, spot, LineupRole.BENCH, LocalDate.parse("2026-11-01"));
        when(tenureRepository.findByRosterSpotAndEndDateIsNull(spot)).thenReturn(Optional.of(open));

        service.playerLeft(spot, EVENING_DEC_5);

        assertEquals(DEC_6, open.getEndDate());
        verify(tenureRepository).save(open);
    }

    @Test
    void roleChangeSplitsTenureSoEarlierGamesKeepTheOldRole() {
        RosterTenure bench = new RosterTenure(team, player, spot, LineupRole.BENCH, LocalDate.parse("2026-11-01"));
        when(tenureRepository.findByRosterSpotAndEndDateIsNull(spot)).thenReturn(Optional.of(bench));
        spot.setRole(LineupRole.STARTER);

        service.roleChanged(spot, EVENING_DEC_5);

        assertEquals(DEC_6, bench.getEndDate());
        ArgumentCaptor<RosterTenure> saved = ArgumentCaptor.forClass(RosterTenure.class);
        verify(tenureRepository, org.mockito.Mockito.times(2)).save(saved.capture());
        RosterTenure starter = saved.getAllValues().get(1);
        assertTrue(starter.isStarter());
        assertEquals(DEC_6, starter.getStartDate());
    }

    @Test
    void changeOnTheSameDayAsTheLastOneReplacesTheUnusedTenure() {
        // Opened earlier today (effective Dec 6) and never in effect for a game.
        RosterTenure unused = new RosterTenure(team, player, spot, LineupRole.STARTER, DEC_6);
        when(tenureRepository.findByRosterSpotAndEndDateIsNull(spot)).thenReturn(Optional.of(unused));
        spot.setRole(LineupRole.BENCH);

        service.roleChanged(spot, EVENING_DEC_5);

        verify(tenureRepository).delete(unused);
        verify(tenureRepository, never()).save(unused);
    }
}
