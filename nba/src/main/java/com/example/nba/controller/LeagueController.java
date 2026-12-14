package com.example.nba.controller;

import com.example.nba.dto.CreateLeagueRequest;
import com.example.nba.dto.LeagueDto;
import com.example.nba.dto.LeaguePlayerDto;
import com.example.nba.service.LeagueJoinService;
import com.example.nba.service.LeagueService;
import com.example.nba.service.PlayerStatsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/leagues")
public class LeagueController {

    private final LeagueService leagueService;
    private final LeagueJoinService leagueJoinService;
    private final PlayerStatsService playerStatsService;

    public LeagueController(LeagueService leagueService,
                            LeagueJoinService leagueJoinService,
                            PlayerStatsService playerStatsService) {
        this.leagueService = leagueService;
        this.leagueJoinService = leagueJoinService;
        this.playerStatsService = playerStatsService;
    }

    public static class JoinLeagueRequest {
        public Long leagueId;
        public String teamName;
    }

    @PostMapping
    public ResponseEntity<?> createLeague(
            @RequestBody CreateLeagueRequest request,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            LeagueDto created = leagueService.createLeague(
                    user.getUsername(),
                    request.name(),
                    request.maxTeams(),
                    request.teamName()
            );
            return ResponseEntity.ok(created);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping
    public List<LeagueDto> getLeagues(@AuthenticationPrincipal UserDetails user) {
        return leagueService.getAllLeaguesForUser(user.getUsername());
    }

    @GetMapping("/{leagueId}/standings")
    public List<Map<String, Object>> getStandings(@PathVariable Long leagueId) {
        return leagueService.getLeagueStandings(leagueId);
    }

    @GetMapping("/{leagueId}/players")
    public List<LeaguePlayerDto> getLeaguePlayers(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails user
    ) {
        return leagueService.getPlayersForLeague(leagueId, user.getUsername());
    }

    @GetMapping("/{leagueId}/players/{playerId}/stats")
    public ResponseEntity<?> getPlayerStats(
            @PathVariable Long leagueId,
            @PathVariable Long playerId,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            return ResponseEntity.ok(playerStatsService.getPlayerStats(leagueId, playerId, user.getUsername()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(e.getMessage());
        }
    }

    @PostMapping("/join")
    public ResponseEntity<String> joinLeague(
            @RequestBody JoinLeagueRequest request,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            leagueJoinService.joinLeague(user.getUsername(), request.leagueId, request.teamName);
            return ResponseEntity.ok("Successfully joined league and created team: " + request.teamName);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to join league: " + e.getMessage());
        }
    }

    @GetMapping("/team-status")
    public ResponseEntity<Boolean> getUserTeamStatus(
            @RequestParam(defaultValue = "1") Long leagueId,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            boolean hasTeam = leagueJoinService.hasTeamInLeague(user.getUsername(), leagueId);
            return ResponseEntity.ok(hasTeam);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(false);
        }
    }
}