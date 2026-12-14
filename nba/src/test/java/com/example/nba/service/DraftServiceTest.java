package com.example.nba.service;

import com.example.nba.model.LineupRole;
import com.example.nba.dto.DraftStateDto;
import com.example.nba.model.AppUser;
import com.example.nba.model.DraftPick;
import com.example.nba.model.DraftStatus;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.Player;
import com.example.nba.model.PlayerPowerUp;
import com.example.nba.model.PowerUpType;
import com.example.nba.model.RosterSpot;
import com.example.nba.model.TeamPowerUpInventory;
import com.example.nba.repository.DraftPickRepository;
import com.example.nba.repository.FantasyLeagueRepository;
import com.example.nba.repository.FantasyTeamRepository;
import com.example.nba.repository.PlayerPowerUpRepository;
import com.example.nba.repository.PlayerRepository;
import com.example.nba.repository.RosterSpotRepository;
import com.example.nba.repository.TeamPowerUpInventoryRepository;
import com.example.nba.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DraftServiceTest {

    private static final Long LEAGUE_ID = 8L;

    private UserRepository userRepository;
    private PlayerRepository playerRepository;
    private FantasyTeamRepository teamRepository;
    private FantasyLeagueRepository leagueRepository;
    private RosterSpotRepository rosterSpotRepository;
    private DraftPickRepository draftPickRepository;
    private PlayerPowerUpRepository powerUpRepository;
    private TeamPowerUpInventoryRepository inventoryRepository;
    private RosterHistoryService rosterHistoryService;
    private DraftService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        playerRepository = mock(PlayerRepository.class);
        teamRepository = mock(FantasyTeamRepository.class);
        leagueRepository = mock(FantasyLeagueRepository.class);
        rosterSpotRepository = mock(RosterSpotRepository.class);
        draftPickRepository = mock(DraftPickRepository.class);
        powerUpRepository = mock(PlayerPowerUpRepository.class);
        inventoryRepository = mock(TeamPowerUpInventoryRepository.class);
        rosterHistoryService = mock(RosterHistoryService.class);
        service = new DraftService(
                userRepository,
                playerRepository,
                teamRepository,
                leagueRepository,
                rosterSpotRepository,
                draftPickRepository,
                powerUpRepository,
                inventoryRepository,
                rosterHistoryService
        );
    }

    // ------------------------------------------------------------------
    // Starting the draft
    // ------------------------------------------------------------------

    @Test
    void creatorStartsDraftWithRandomPermutationOfPositions() {
        AppUser creator = user("creator");
        FantasyLeague league = league(creator);
        List<FantasyTeam> teams = List.of(
                team(1L, "A", creator, league),
                team(2L, "B", user("b"), league),
                team(3L, "C", user("c"), league)
        );
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(teams);

        service.startDraft("creator", LEAGUE_ID);

        assertEquals(DraftStatus.DRAFTING, league.getDraftStatus());
        assertEquals(0, league.getPicksMade());
        Set<Integer> positions = teams.stream().map(FantasyTeam::getDraftPosition).collect(Collectors.toSet());
        assertEquals(Set.of(1, 2, 3), positions);
    }

    @Test
    void onlyCreatorCanStartDraft() {
        AppUser creator = user("creator");
        user("other");
        FantasyLeague league = league(creator);
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));

        assertThrows(IllegalStateException.class, () -> service.startDraft("other", LEAGUE_ID));
        assertEquals(DraftStatus.PRE_DRAFT, league.getDraftStatus());
    }

    @Test
    void draftNeedsAtLeastTwoTeams() {
        AppUser creator = user("creator");
        FantasyLeague league = league(creator);
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(List.of(team(1L, "A", creator, league)));

        assertThrows(IllegalStateException.class, () -> service.startDraft("creator", LEAGUE_ID));
        assertEquals(DraftStatus.PRE_DRAFT, league.getDraftStatus());
    }

    @Test
    void draftCanOnlyBeStartedOnce() {
        AppUser creator = user("creator");
        FantasyLeague league = league(creator);
        league.startDraft();
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));

        assertThrows(IllegalStateException.class, () -> service.startDraft("creator", LEAGUE_ID));
    }

    // ------------------------------------------------------------------
    // Picking
    // ------------------------------------------------------------------

    @Test
    void cannotDraftBeforeDraftStarts() {
        AppUser creator = user("creator");
        FantasyLeague league = league(creator);
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));

        assertThrows(IllegalStateException.class, () -> service.draftPlayer("creator", LEAGUE_ID, 23L));
        verify(rosterSpotRepository, never()).save(any());
    }

    @Test
    void cannotDraftAfterDraftCompletes() {
        AppUser creator = user("creator");
        FantasyLeague league = league(creator);
        league.startDraft();
        league.recordPick(1);
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));

        assertEquals(DraftStatus.COMPLETED, league.getDraftStatus());
        assertThrows(IllegalStateException.class, () -> service.draftPlayer("creator", LEAGUE_ID, 23L));
        verify(rosterSpotRepository, never()).save(any());
    }

    @Test
    void teamNotOnTheClockCannotPick() {
        AppUser first = user("first");
        AppUser second = user("second");
        FantasyLeague league = league(first);
        FantasyTeam firstTeam = team(1L, "First", first, league);
        FantasyTeam secondTeam = team(2L, "Second", second, league);
        firstTeam.setDraftPosition(1);
        secondTeam.setDraftPosition(2);
        league.startDraft();
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(List.of(secondTeam, firstTeam));
        when(teamRepository.findByOwnerAndLeagueId(second, LEAGUE_ID)).thenReturn(Optional.of(secondTeam));

        assertThrows(IllegalStateException.class, () -> service.draftPlayer("second", LEAGUE_ID, 23L));
        assertEquals(0, league.getPicksMade());
        verify(rosterSpotRepository, never()).save(any());
    }

    @Test
    void teamOnTheClockDraftsPlayerAndRecordsPick() {
        AppUser first = user("first");
        AppUser second = user("second");
        FantasyLeague league = league(first);
        FantasyTeam firstTeam = team(1L, "First", first, league);
        FantasyTeam secondTeam = team(2L, "Second", second, league);
        firstTeam.setDraftPosition(1);
        secondTeam.setDraftPosition(2);
        RosterSpot emptySpot = new RosterSpot(firstTeam, null);
        firstTeam.setRosterSpots(new HashSet<>(Set.of(emptySpot)));
        league.startDraft();
        Player player = new Player(23L, "Test Player", true);

        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(List.of(firstTeam, secondTeam));
        when(teamRepository.findByOwnerAndLeagueId(first, LEAGUE_ID)).thenReturn(Optional.of(firstTeam));
        when(playerRepository.findById(23L)).thenReturn(Optional.of(player));
        when(rosterSpotRepository.isPlayerDraftedInLeague(player, LEAGUE_ID)).thenReturn(false);

        service.draftPlayer("first", LEAGUE_ID, 23L);

        assertSame(player, emptySpot.getPlayer());
        assertEquals(LineupRole.STARTER, emptySpot.getRole());
        assertEquals(1, league.getPicksMade());
        assertEquals(DraftStatus.DRAFTING, league.getDraftStatus());
        ArgumentCaptor<DraftPick> pick = ArgumentCaptor.forClass(DraftPick.class);
        verify(draftPickRepository).save(pick.capture());
        assertEquals(1, pick.getValue().getPickNumber());
        assertEquals(1, pick.getValue().getRound());
        assertSame(firstTeam, pick.getValue().getTeam());
        verify(rosterHistoryService).playerJoined(org.mockito.ArgumentMatchers.eq(emptySpot), any(Instant.class));
    }

    @Test
    void finalPickCompletesDraft() {
        AppUser first = user("first");
        AppUser second = user("second");
        FantasyLeague league = league(first);
        FantasyTeam firstTeam = team(1L, "First", first, league);
        FantasyTeam secondTeam = team(2L, "Second", second, league);
        firstTeam.setDraftPosition(1);
        secondTeam.setDraftPosition(2);
        RosterSpot emptySpot = new RosterSpot(firstTeam, null);
        firstTeam.setRosterSpots(new HashSet<>(Set.of(emptySpot)));
        league.startDraft();
        int totalPicks = SnakeDraft.totalPicks(2);
        // Fast-forward to the final pick. There are 14 rounds and even rounds run in reverse, so
        // the last pick belongs to the first team.
        assertEquals(14 * 2, totalPicks);
        for (int i = 0; i < totalPicks - 1; i++) {
            league.recordPick(totalPicks);
        }
        assertEquals(0, SnakeDraft.orderIndexFor(totalPicks - 1, 2));

        Player player = new Player(23L, "Last Pick", true);
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(List.of(firstTeam, secondTeam));
        when(teamRepository.findByOwnerAndLeagueId(first, LEAGUE_ID)).thenReturn(Optional.of(firstTeam));
        when(playerRepository.findById(23L)).thenReturn(Optional.of(player));

        service.draftPlayer("first", LEAGUE_ID, 23L);

        assertEquals(DraftStatus.COMPLETED, league.getDraftStatus());
        assertSame(player, emptySpot.getPlayer());
    }

    @Test
    void inactivePlayersCannotBeDrafted() {
        AppUser first = user("first");
        FantasyLeague league = league(first);
        FantasyTeam firstTeam = team(1L, "First", first, league);
        FantasyTeam secondTeam = team(2L, "Second", user("second"), league);
        firstTeam.setDraftPosition(1);
        secondTeam.setDraftPosition(2);
        league.startDraft();
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(List.of(firstTeam, secondTeam));
        when(teamRepository.findByOwnerAndLeagueId(first, LEAGUE_ID)).thenReturn(Optional.of(firstTeam));
        when(playerRepository.findById(23L)).thenReturn(Optional.of(new Player(23L, "Retired", false)));

        assertThrows(IllegalStateException.class, () -> service.draftPlayer("first", LEAGUE_ID, 23L));
        assertEquals(0, league.getPicksMade());
    }

    // ------------------------------------------------------------------
    // Draft state
    // ------------------------------------------------------------------

    @Test
    void draftStateReportsTeamOnTheClockInSnakeOrder() {
        AppUser first = user("first");
        AppUser second = user("second");
        FantasyLeague league = league(first);
        FantasyTeam firstTeam = team(1L, "First", first, league);
        FantasyTeam secondTeam = team(2L, "Second", second, league);
        firstTeam.setDraftPosition(1);
        secondTeam.setDraftPosition(2);
        league.startDraft();
        league.recordPick(SnakeDraft.totalPicks(2));
        league.recordPick(SnakeDraft.totalPicks(2));
        when(leagueRepository.findById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(List.of(secondTeam, firstTeam));
        when(draftPickRepository.findAllForLeague(LEAGUE_ID)).thenReturn(List.of());

        DraftStateDto state = service.getDraftState("second", LEAGUE_ID);

        // Picks 1-2 were round 1 (First, Second); pick 3 opens round 2 in reverse -> Second again.
        assertEquals(DraftStatus.DRAFTING, state.status());
        assertEquals(3, state.currentPickNumber());
        assertEquals(2, state.currentRound());
        assertEquals(2L, state.onTheClockTeamId());
        assertTrue(state.myTurn());
        assertFalse(state.creator());
        assertFalse(state.canStart());
        assertEquals(List.of(1L, 2L), state.order().stream().map(o -> o.teamId()).toList());
    }

    @Test
    void preDraftStateLetsCreatorStartOnceEnoughTeamsJoined() {
        AppUser creator = user("creator");
        FantasyLeague league = league(creator);
        FantasyTeam a = team(1L, "A", creator, league);
        FantasyTeam b = team(2L, "B", user("b"), league);
        when(leagueRepository.findById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(List.of(a, b));
        when(draftPickRepository.findAllForLeague(LEAGUE_ID)).thenReturn(List.of());

        DraftStateDto state = service.getDraftState("creator", LEAGUE_ID);

        assertEquals(DraftStatus.PRE_DRAFT, state.status());
        assertTrue(state.creator());
        assertTrue(state.canStart());
        assertNull(state.currentPickNumber());
        assertNull(state.onTheClockTeamId());
        assertFalse(state.myTurn());
    }

    // ------------------------------------------------------------------
    // Lineup
    // ------------------------------------------------------------------

    @Test
    void movingPlayerToStartersRecordsLineupChange() {
        LineupFixture lineup = lineup(LineupRole.BENCH, LineupRole.RESERVE);
        when(rosterSpotRepository.countByTeamAndRoleAndPlayerIsNotNull(lineup.team, LineupRole.STARTER)).thenReturn(4L);

        String message = service.setRole("manager", LEAGUE_ID, 1L, LineupRole.STARTER);

        assertEquals(LineupRole.STARTER, lineup.first.getRole());
        assertEquals("Player One moved to the starters.", message);
        verify(rosterHistoryService).roleChanged(org.mockito.ArgumentMatchers.eq(lineup.first), any(Instant.class));
    }

    @Test
    void lineupMoveLocksTheTeamBeforeCountingTheTargetGroup() {
        LineupFixture lineup = lineup(LineupRole.RESERVE, LineupRole.STARTER);
        when(rosterSpotRepository.countByTeamAndRoleAndPlayerIsNotNull(lineup.team, LineupRole.BENCH)).thenReturn(4L);

        service.setRole("manager", LEAGUE_ID, 1L, LineupRole.BENCH);

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(teamRepository, rosterSpotRepository);
        order.verify(teamRepository).lockById(77L);
        order.verify(rosterSpotRepository).countByTeamAndRoleAndPlayerIsNotNull(lineup.team, LineupRole.BENCH);
    }

    @Test
    void swapLocksTheTeam() {
        lineup(LineupRole.RESERVE, LineupRole.STARTER);

        service.swapRoles("manager", LEAGUE_ID, 1L, 2L);

        verify(teamRepository).lockById(77L);
    }

    @Test
    void settingTheCurrentLineupRoleAgainRecordsNothing() {
        lineup(LineupRole.BENCH, LineupRole.RESERVE);

        service.setRole("manager", LEAGUE_ID, 1L, LineupRole.BENCH);

        verify(rosterHistoryService, never()).roleChanged(any(), any());
    }

    @Test
    void cannotMoveIntoAFullBench() {
        LineupFixture lineup = lineup(LineupRole.RESERVE, LineupRole.BENCH);
        when(rosterSpotRepository.countByTeamAndRoleAndPlayerIsNotNull(lineup.team, LineupRole.BENCH)).thenReturn(5L);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> service.setRole("manager", LEAGUE_ID, 1L, LineupRole.BENCH));

        assertTrue(error.getMessage().startsWith("The bench is full (5/5)."), error.getMessage());
        assertEquals(LineupRole.RESERVE, lineup.first.getRole());
        verify(rosterHistoryService, never()).roleChanged(any(), any());
    }

    @Test
    void reservesHaveNoLimit() {
        LineupFixture lineup = lineup(LineupRole.BENCH, LineupRole.RESERVE);

        service.setRole("manager", LEAGUE_ID, 1L, LineupRole.RESERVE);

        assertEquals(LineupRole.RESERVE, lineup.first.getRole());
        verify(rosterSpotRepository, never()).countByTeamAndRoleAndPlayerIsNotNull(any(), any());
    }

    @Test
    void swapExchangesRolesAndRecordsBothChanges() {
        LineupFixture lineup = lineup(LineupRole.RESERVE, LineupRole.STARTER);

        String message = service.swapRoles("manager", LEAGUE_ID, 1L, 2L);

        assertEquals(LineupRole.STARTER, lineup.first.getRole());
        assertEquals(LineupRole.RESERVE, lineup.second.getRole());
        assertEquals("Player One moved to the starters and Player Two to the reserves.", message);
        verify(rosterHistoryService).roleChanged(org.mockito.ArgumentMatchers.eq(lineup.first), any(Instant.class));
        verify(rosterHistoryService).roleChanged(org.mockito.ArgumentMatchers.eq(lineup.second), any(Instant.class));
    }

    @Test
    void swapRejectsPlayersInTheSameRole() {
        LineupFixture lineup = lineup(LineupRole.BENCH, LineupRole.BENCH);

        assertThrows(IllegalStateException.class, () -> service.swapRoles("manager", LEAGUE_ID, 1L, 2L));
        assertEquals(LineupRole.BENCH, lineup.second.getRole());
        verify(rosterHistoryService, never()).roleChanged(any(), any());
    }

    @Test
    void draftPicksFillStartersThenBenchThenReserves() {
        FantasyTeam team = new FantasyTeam();
        Set<RosterSpot> spots = new HashSet<>();
        for (int i = 0; i < 11; i++) {
            spots.add(new RosterSpot(team, null));
        }
        team.setRosterSpots(spots);
        List<LineupRole> assigned = new java.util.ArrayList<>();
        for (int pick = 0; pick < 11; pick++) {
            RosterSpot empty = spots.stream().filter(spot -> spot.getPlayer() == null).findFirst().orElseThrow();
            LineupRole role = LineupRole.firstOpenRole(spots);
            empty.setRole(role);
            empty.setPlayer(new Player((long) pick, "P" + pick, true));
            assigned.add(role);
        }

        assertEquals(List.of(
                LineupRole.STARTER, LineupRole.STARTER, LineupRole.STARTER, LineupRole.STARTER, LineupRole.STARTER,
                LineupRole.BENCH, LineupRole.BENCH, LineupRole.BENCH, LineupRole.BENCH, LineupRole.BENCH,
                LineupRole.RESERVE), assigned);
    }

    private record LineupFixture(FantasyTeam team, RosterSpot first, RosterSpot second) {}

    /** The manager's team with "Player One" (id 1) and "Player Two" (id 2) in the given roles. */
    private LineupFixture lineup(LineupRole firstRole, LineupRole secondRole) {
        AppUser manager = user("manager");
        FantasyTeam team = new FantasyTeam();
        team.setId(77L);
        when(teamRepository.lockById(77L)).thenReturn(Optional.of(team));
        Player one = new Player(1L, "Player One", true);
        Player two = new Player(2L, "Player Two", true);
        RosterSpot first = new RosterSpot(team, one);
        first.setRole(firstRole);
        RosterSpot second = new RosterSpot(team, two);
        second.setRole(secondRole);
        when(teamRepository.findByOwnerAndLeagueId(manager, LEAGUE_ID)).thenReturn(Optional.of(team));
        when(playerRepository.findById(1L)).thenReturn(Optional.of(one));
        when(playerRepository.findById(2L)).thenReturn(Optional.of(two));
        when(rosterSpotRepository.findByPlayerAndTeam(one, team)).thenReturn(Optional.of(first));
        when(rosterSpotRepository.findByPlayerAndTeam(two, team)).thenReturn(Optional.of(second));
        return new LineupFixture(team, first, second);
    }

    // ------------------------------------------------------------------
    // Power-ups
    // ------------------------------------------------------------------

    @Test
    void applyingPowerUpReplacesExistingActivePowerUp() {
        AppUser user = user("manager");
        Player player = new Player(23L, "Test Player", true);
        FantasyTeam team = new FantasyTeam();
        team.setId(77L);
        when(teamRepository.lockById(77L)).thenReturn(Optional.of(team));
        RosterSpot spot = new RosterSpot(team, player);
        Instant firstApplied = Instant.now().minusSeconds(60);
        PlayerPowerUp existing = new PlayerPowerUp(
                spot,
                PowerUpType.SHOOTING_BOOST,
                firstApplied,
                firstApplied.plusSeconds(7 * 24 * 60 * 60)
        );
        spot.getPowerUps().add(existing);
        TeamPowerUpInventory inventory = new TeamPowerUpInventory(team, PowerUpType.MVP, 3);

        when(teamRepository.findByOwnerAndLeagueId(user, LEAGUE_ID)).thenReturn(Optional.of(team));
        when(playerRepository.findById(23L)).thenReturn(Optional.of(player));
        when(rosterSpotRepository.findByPlayerAndTeam(player, team)).thenReturn(Optional.of(spot));
        when(inventoryRepository.findByTeamAndType(team, PowerUpType.MVP)).thenReturn(Optional.of(inventory));
        when(powerUpRepository.save(any(PlayerPowerUp.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(inventoryRepository.save(any(TeamPowerUpInventory.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.applyPowerUp("manager", LEAGUE_ID, 23L, PowerUpType.MVP);

        Instant now = Instant.now();
        assertFalse(existing.isActiveAt(now));
        List<PlayerPowerUp> activePowerUps = spot.getPowerUps().stream()
                .filter(powerUp -> powerUp.isActiveAt(now))
                .toList();
        assertEquals(1, activePowerUps.size());
        assertEquals(PowerUpType.MVP, activePowerUps.get(0).getType());
        assertEquals(2, inventory.getRemaining());
        verify(powerUpRepository).save(any(PlayerPowerUp.class));
        verify(inventoryRepository).save(inventory);
    }

    // ------------------------------------------------------------------
    // Pick clock
    // ------------------------------------------------------------------

    @Test
    void startingTheDraftStartsTheFirstPickClock() {
        AppUser creator = user("creator");
        AppUser other = user("b");
        FantasyLeague league = league(creator);
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(List.of(
                team(1L, "A", creator, league), team(2L, "B", other, league)));
        Instant before = Instant.now();

        service.startDraft("creator", LEAGUE_ID);

        Instant deadline = league.getPickDeadline();
        assertFalse(deadline.isBefore(before.plus(FantasyLeague.PICK_TIME_LIMIT)));
        assertFalse(deadline.isAfter(Instant.now().plus(FantasyLeague.PICK_TIME_LIMIT)));
    }

    @Test
    void eachPickRestartsTheClockForTheNextTeam() {
        FantasyLeague league = league(user("creator"));
        league.startDraft(Instant.parse("2026-12-01T10:00:00Z"));
        Instant pickedAt = Instant.parse("2026-12-01T10:03:00Z");

        league.recordPick(30, pickedAt);

        assertEquals(pickedAt.plus(FantasyLeague.PICK_TIME_LIMIT), league.getPickDeadline());
    }

    @Test
    void overdueTeamGetsARandomAvailablePlayer() {
        DraftFixture draft = twoTeamDraft(Instant.now().minus(FantasyLeague.PICK_TIME_LIMIT).minusSeconds(1));
        List<Player> available = List.of(
                new Player(31L, "Available A", true),
                new Player(32L, "Available B", true),
                new Player(33L, "Available C", true));
        when(playerRepository.findUndraftedActivePlayers(LEAGUE_ID)).thenReturn(available);

        Optional<String> result = service.autoPickIfOverdue(LEAGUE_ID);

        assertTrue(result.isPresent());
        assertTrue(available.contains(draft.firstSpot.getPlayer()));
        assertEquals(1, draft.league.getPicksMade());
        ArgumentCaptor<DraftPick> pick = ArgumentCaptor.forClass(DraftPick.class);
        verify(draftPickRepository).save(pick.capture());
        assertTrue(pick.getValue().isAutoPicked());
        assertSame(draft.firstTeam, pick.getValue().getTeam());
        // The second team's clock starts from the automatic pick.
        assertFalse(draft.league.isPickOverdueAt(Instant.now()));
    }

    @Test
    void noAutomaticPickWhileTimeRemains() {
        DraftFixture draft = twoTeamDraft(Instant.now().minusSeconds(60));

        assertTrue(service.autoPickIfOverdue(LEAGUE_ID).isEmpty());

        assertNull(draft.firstSpot.getPlayer());
        assertEquals(0, draft.league.getPicksMade());
        verify(draftPickRepository, never()).save(any());
    }

    @Test
    void manualPickIsRefusedOnceTheClockRunsOut() {
        DraftFixture draft = twoTeamDraft(Instant.now().minus(FantasyLeague.PICK_TIME_LIMIT).minusSeconds(1));
        Player player = new Player(23L, "Too Late", true);
        when(playerRepository.findById(23L)).thenReturn(Optional.of(player));

        IllegalStateException error = assertThrows(
                IllegalStateException.class, () -> service.draftPlayer("first", LEAGUE_ID, 23L));

        assertTrue(error.getMessage().startsWith("Time's up"));
        assertNull(draft.firstSpot.getPlayer());
        assertEquals(0, draft.league.getPicksMade());
    }

    @Test
    void draftStateReportsTimeLeftOnTheClock() {
        twoTeamDraft(Instant.now().minusSeconds(60));

        DraftStateDto state = service.getDraftState("first", LEAGUE_ID);

        long limitMillis = FantasyLeague.PICK_TIME_LIMIT.toMillis();
        assertTrue(state.pickMillisRemaining() <= limitMillis - 60_000);
        assertTrue(state.pickMillisRemaining() > limitMillis - 70_000);
        assertEquals(300, state.pickTimeLimitSeconds());
    }

    private record DraftFixture(FantasyLeague league, FantasyTeam firstTeam, RosterSpot firstSpot) {}

    /** Two-team draft, first team on the clock since {@code pickStartedAt}, with an empty roster spot. */
    private DraftFixture twoTeamDraft(Instant pickStartedAt) {
        AppUser first = user("first");
        FantasyLeague league = league(first);
        FantasyTeam firstTeam = team(1L, "First", first, league);
        FantasyTeam secondTeam = team(2L, "Second", user("second"), league);
        firstTeam.setDraftPosition(1);
        secondTeam.setDraftPosition(2);
        RosterSpot firstSpot = new RosterSpot(firstTeam, null);
        firstTeam.setRosterSpots(new HashSet<>(Set.of(firstSpot)));
        league.startDraft(pickStartedAt);
        when(leagueRepository.lockById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(leagueRepository.findById(LEAGUE_ID)).thenReturn(Optional.of(league));
        when(teamRepository.findAllByLeagueId(LEAGUE_ID)).thenReturn(List.of(firstTeam, secondTeam));
        when(teamRepository.findByOwnerAndLeagueId(first, LEAGUE_ID)).thenReturn(Optional.of(firstTeam));
        return new DraftFixture(league, firstTeam, firstSpot);
    }

    // ------------------------------------------------------------------

    private AppUser user(String username) {
        AppUser user = new AppUser();
        user.setUsername(username);
        when(userRepository.findByUsername(username)).thenReturn(Optional.of(user));
        return user;
    }

    private static FantasyLeague league(AppUser creator) {
        FantasyLeague league = new FantasyLeague("League", 10);
        league.setCreator(creator);
        return league;
    }

    private static FantasyTeam team(Long id, String name, AppUser owner, FantasyLeague league) {
        FantasyTeam team = new FantasyTeam(name, owner, league);
        team.setId(id);
        return team;
    }
}
