package com.example.nba.service;

import com.example.nba.dto.LeagueDto;
import com.example.nba.dto.LeaguePlayerDto;
import com.example.nba.model.*;
import com.example.nba.repository.FantasyLeagueRepository;
import com.example.nba.repository.FantasyTeamRepository;
import com.example.nba.repository.PlayerRepository;
import com.example.nba.repository.RosterSpotRepository;
import com.example.nba.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class LeagueService {

    private final FantasyLeagueRepository leagueRepository;
    private final FantasyTeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final RosterSpotRepository rosterSpotRepository;
    private final ScoringService scoringService;
    private final UserRepository userRepository;
    private final TeamInitializationService teamInitializationService;

    public LeagueService(FantasyLeagueRepository leagueRepository,
                         FantasyTeamRepository teamRepository,
                         PlayerRepository playerRepository,
                         RosterSpotRepository rosterSpotRepository,
                         ScoringService scoringService,
                         UserRepository userRepository,
                         TeamInitializationService teamInitializationService) {
        this.leagueRepository = leagueRepository;
        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.rosterSpotRepository = rosterSpotRepository;
        this.scoringService = scoringService;
        this.userRepository = userRepository;
        this.teamInitializationService = teamInitializationService;
    }

    @Transactional
    public LeagueDto createLeague(String username, String leagueName, Integer maxTeams, String teamName) {
        if (leagueName == null || leagueName.isBlank()) {
            throw new IllegalArgumentException("League name is required.");
        }
        if (teamName == null || teamName.isBlank()) {
            throw new IllegalArgumentException("Team name is required.");
        }

        int resolvedMaxTeams = (maxTeams == null || maxTeams < 2) ? 10 : Math.min(maxTeams, 30);

        AppUser owner = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found."));

        FantasyLeague league = new FantasyLeague(leagueName.trim(), resolvedMaxTeams);
        league.setCreator(owner);
        league = leagueRepository.save(league);

        FantasyTeam ownerTeam = new FantasyTeam(teamName.trim(), owner, league);
        ownerTeam = teamRepository.save(ownerTeam);

        teamInitializationService.initializeRoster(ownerTeam);

        return new LeagueDto(
                league.getId(),
                league.getName(),
                league.getMaxTeams(),
                1,
                true,
                ownerTeam.getId(),
                ownerTeam.getName(),
                league.getDraftStatus(),
                true,
                false,
                null
        );
    }

    @Transactional(readOnly = true)
    public List<LeagueDto> getAllLeaguesForUser(String username) {
        AppUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found."));

        Map<Long, FantasyTeam> userTeamsByLeagueId = teamRepository.findAllByOwner(user).stream()
                .filter(team -> team.getLeague() != null)
                .collect(Collectors.toMap(
                        team -> team.getLeague().getId(),
                        team -> team,
                        (first, second) -> first
                ));

        Instant now = Instant.now();
        return leagueRepository.findAll().stream()
                .map(league -> {
                    FantasyTeam myTeam = userTeamsByLeagueId.get(league.getId());
                    boolean myTurn = myTeam != null && isOnTheClock(league, myTeam);
                    Instant deadline = myTurn ? league.getPickDeadline() : null;
                    int maxTeams = league.getMaxTeams() != null ? league.getMaxTeams() : 10;
                    int currentTeams = league.getTeams() != null ? league.getTeams().size() : 0;
                    return new LeagueDto(
                            league.getId(),
                            league.getName(),
                            maxTeams,
                            currentTeams,
                            myTeam != null,
                            myTeam != null ? myTeam.getId() : null,
                            myTeam != null ? myTeam.getName() : null,
                            league.getDraftStatus(),
                            league.isCreatedBy(user),
                            myTurn,
                            deadline == null ? null
                                    : Math.max(0L, deadline.toEpochMilli() - now.toEpochMilli())
                    );
                })
                .toList();
    }

    /** Whether {@code team} is due to make the current pick in a running draft. */
    private static boolean isOnTheClock(FantasyLeague league, FantasyTeam team) {
        if (league.getDraftStatus() != DraftStatus.DRAFTING || league.getTeams() == null) {
            return false;
        }
        FantasyTeam onTheClock = SnakeDraft.teamOnTheClock(league.getTeams(), league.getPicksMade());
        return onTheClock != null && onTheClock.getId().equals(team.getId());
    }

    @Transactional(readOnly = true)
    public List<LeaguePlayerDto> getPlayersForLeague(Long leagueId, String username) {
        if (!leagueRepository.existsById(leagueId)) {
            throw new IllegalArgumentException("League not found.");
        }

        Map<Long, RosterSpot> draftedSpots = rosterSpotRepository.findDraftedSpotsInLeague(leagueId).stream()
                .collect(Collectors.toMap(
                        spot -> spot.getPlayer().getId(),
                        spot -> spot,
                        (first, second) -> first
                ));

        Instant now = Instant.now();
        return playerRepository.findAll().stream()
                .map(player -> {
                    RosterSpot spot = draftedSpots.get(player.getId());
                    String teamName = spot != null ? spot.getFantasyTeam().getName() : null;
                    return new LeaguePlayerDto(
                            player.getId(),
                            player.getFullName(),
                            player.getIsActive(),
                            spot != null,
                            teamName,
                            spot != null && username.equals(spot.getFantasyTeam().getOwner().getUsername()),
                            spot != null ? spot.getRole() : null,
                            spot == null ? List.of() : spot.getPowerUps().stream()
                                    .filter(powerUp -> powerUp.isActiveAt(now))
                                    .map(PlayerPowerUp::getType)
                                    .distinct()
                                    .toList()
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getLeagueStandings(Long leagueId) {
        FantasyLeague league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new IllegalArgumentException("League not found"));

        List<FantasyTeam> teams = league.getTeams();

        return teams.stream()
                .map(team -> {
                    double score = scoringService.getTeamTotalScore(team.getId());

                    java.util.Map<String, Object> teamData = new java.util.HashMap<>();
                    teamData.put("teamId", team.getId());
                    teamData.put("teamName", team.getName());
                    teamData.put("ownerName", team.getOwner().getUsername());
                    teamData.put("totalScore", score);

                    return teamData;
                })
                .sorted((t1, t2) -> {
                    Double score1 = (Double) t1.get("totalScore");
                    Double score2 = (Double) t2.get("totalScore");
                    return score2.compareTo(score1);
                })
                .toList();
    }
}