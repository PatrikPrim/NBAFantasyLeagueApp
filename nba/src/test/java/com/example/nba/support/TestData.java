package com.example.nba.support;

import com.example.nba.model.AppUser;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.LineupRole;
import com.example.nba.model.Player;
import com.example.nba.model.RosterSpot;
import com.example.nba.repository.FantasyLeagueRepository;
import com.example.nba.repository.FantasyTeamRepository;
import com.example.nba.repository.PlayerRepository;
import com.example.nba.repository.RosterSpotRepository;
import com.example.nba.repository.UserRepository;
import com.example.nba.service.TeamInitializationService;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Creates committed test data, each call in its own transaction, so it is visible to service
 * calls made from other threads. Names and player ids are unique per call.
 */
@TestComponent
public class TestData {

    /** Real NBA ids are far below this, so test players never collide with synced ones. */
    private static final AtomicLong NEXT_PLAYER_ID = new AtomicLong(900_000_000L);

    private final TransactionTemplate tx;
    private final UserRepository userRepository;
    private final FantasyLeagueRepository leagueRepository;
    private final FantasyTeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final RosterSpotRepository rosterSpotRepository;
    private final TeamInitializationService teamInitializationService;

    public TestData(TransactionTemplate tx,
                    UserRepository userRepository,
                    FantasyLeagueRepository leagueRepository,
                    FantasyTeamRepository teamRepository,
                    PlayerRepository playerRepository,
                    RosterSpotRepository rosterSpotRepository,
                    TeamInitializationService teamInitializationService) {
        this.tx = tx;
        this.userRepository = userRepository;
        this.leagueRepository = leagueRepository;
        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.rosterSpotRepository = rosterSpotRepository;
        this.teamInitializationService = teamInitializationService;
    }

    public static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    public AppUser user() {
        return tx.execute(status -> {
            AppUser user = new AppUser();
            user.setUsername(unique("user"));
            user.setPassword("not-used");
            return userRepository.save(user);
        });
    }

    /** A league whose state is set up by {@code setup} (e.g. starting or completing the draft). */
    public FantasyLeague league(AppUser creator, Consumer<FantasyLeague> setup) {
        return tx.execute(status -> {
            FantasyLeague league = new FantasyLeague(unique("league"), 10);
            league.setCreator(creator);
            setup.accept(league);
            return leagueRepository.save(league);
        });
    }

    public FantasyLeague completedLeague(AppUser creator) {
        return league(creator, league -> {
            league.startDraft(Instant.now().minusSeconds(3600));
            league.recordPick(1, Instant.now().minusSeconds(3000));
        });
    }

    /** A team with its 15 empty roster spots and starting power-up inventory. */
    public FantasyTeam team(FantasyLeague league, AppUser owner, Integer draftPosition) {
        return tx.execute(status -> {
            FantasyTeam team = new FantasyTeam(unique("team"), owner, league);
            team.setDraftPosition(draftPosition);
            team = teamRepository.save(team);
            teamInitializationService.initializeRoster(team);
            return team;
        });
    }

    public Player player(boolean active) {
        return tx.execute(status -> {
            long id = NEXT_PLAYER_ID.getAndIncrement();
            return playerRepository.save(new Player(id, "Test Player " + id, active));
        });
    }

    /** Puts a new active player into an empty spot on the team, in the given role. */
    public Player rostered(FantasyTeam team, LineupRole role) {
        Player player = player(true);
        tx.executeWithoutResult(status -> {
            RosterSpot spot = rosterSpotRepository.findAllByTeam(team).stream()
                    .filter(candidate -> candidate.getPlayer() == null)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No empty spot left on the test team."));
            spot.setPlayer(player);
            spot.setRole(role);
            rosterSpotRepository.save(spot);
        });
        return player;
    }

    public void inTransaction(Runnable work) {
        tx.executeWithoutResult(status -> work.run());
    }
}
