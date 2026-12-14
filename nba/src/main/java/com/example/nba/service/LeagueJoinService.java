package com.example.nba.service;

import com.example.nba.model.AppUser;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.DraftStatus;
import com.example.nba.model.FantasyTeam;
import com.example.nba.repository.UserRepository;
import com.example.nba.repository.FantasyTeamRepository;
import com.example.nba.repository.FantasyLeagueRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeagueJoinService {

    private final UserRepository userRepository;
    private final FantasyTeamRepository teamRepository;
    private final FantasyLeagueRepository leagueRepository;
    private final TeamInitializationService teamInitializationService;

    // Inject all required services and repositories
    public LeagueJoinService(UserRepository userRepository, FantasyTeamRepository teamRepository,
                             FantasyLeagueRepository leagueRepository, TeamInitializationService teamInitializationService) {
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.leagueRepository = leagueRepository;
        this.teamInitializationService = teamInitializationService;
    }

    @Transactional
    public FantasyTeam joinLeague(String username, Long leagueId, String teamName) {
        if (teamName == null || teamName.isBlank()) {
            throw new IllegalArgumentException("Team name is required.");
        }

        // 1. Fetch User and League
        AppUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found."));

        // Lock so a join can't interleave with the creator starting the draft.
        FantasyLeague league = leagueRepository.lockById(leagueId)
                .orElseThrow(() -> new IllegalArgumentException("League not found."));

        if (league.getDraftStatus() != DraftStatus.PRE_DRAFT) {
            throw new IllegalStateException("The draft has already started; this league is closed to new teams.");
        }

        // 2. CHECK: Does the user already have a team in this league?
        if (teamRepository.findByOwnerAndLeague(user, league).isPresent()) {
            throw new IllegalStateException("User already has a team in this league.");
        }

        // 3. CHECK: Is the league already full?
        if (league.getMaxTeams() != null && league.getTeams().size() >= league.getMaxTeams()) {
            throw new IllegalStateException("League is already full.");
        }

        // 4. Create the FantasyTeam
        FantasyTeam newTeam = new FantasyTeam(teamName.trim(), user, league);
        teamRepository.save(newTeam);

        // 5. Initialize Roster Spots (15 empty spots)
        teamInitializationService.initializeRoster(newTeam);

        return newTeam;
    }

    public boolean hasTeamInLeague(String username, Long leagueId) {
        AppUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found."));

        FantasyLeague league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new IllegalArgumentException("League not found."));

        return teamRepository.findByOwnerAndLeague(user, league).isPresent();
    }
}