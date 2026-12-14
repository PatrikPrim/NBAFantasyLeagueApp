package com.example.nba.controller;

import com.example.nba.service.ScoringService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller to handle requests related to fantasy team scoring and calculation.
 */
@RestController
@RequestMapping("/api/score") // Sets the base URL for this controller
public class ScoringController {

    private final ScoringService scoringService;

    // Spring injects the ScoringService instance here
    public ScoringController(ScoringService scoringService) {
        this.scoringService = scoringService;
    }

    /**
     * Endpoint to get the total accumulated fantasy score for a specific team.
     * URL: GET http://localhost:8080/api/score/{teamId}
     * * @param teamId The ID of the FantasyTeam.
     * @return A formatted string showing the calculated score.
     */
    @GetMapping("/{teamId}")
    public String getTeamScore(@PathVariable Long teamId) {
        // The @PathVariable Long teamId automatically captures the number from the URL
        double score = scoringService.getTeamTotalScore(teamId);

        return String.format("Total Fantasy Score for Team %d: %.2f points (calculated from DB)", teamId, score);
    }
}