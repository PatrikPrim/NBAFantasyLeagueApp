package com.example.nba.controller;

import com.example.nba.model.LineupRole;
import com.example.nba.dto.ApplyPowerUpRequest;
import com.example.nba.dto.DraftStateDto;
import com.example.nba.dto.PowerUpInventoryDto;
import com.example.nba.service.DraftService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/draft")
public class DraftController {

    private final DraftService draftService;

    public DraftController(DraftService draftService) {
        this.draftService = draftService;
    }

    @GetMapping("/{leagueId}")
    public ResponseEntity<?> getDraftState(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            DraftStateDto state = draftService.getDraftState(user.getUsername(), leagueId);
            return ResponseEntity.ok(state);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{leagueId}/start")
    public ResponseEntity<String> startDraft(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            draftService.startDraft(user.getUsername(), leagueId);
            return ResponseEntity.ok("The draft has started.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Endpoint to draft a player. Only allowed while the draft is running and the
     * user's team is on the clock.
     * @param playerId The ID of the player to draft.
     * @param user The authenticated user details (provided automatically by Spring Security).
     * @return 200 OK on success, 400 Bad Request on failure.
     */
    @PostMapping("/{leagueId}/{playerId}")
    public ResponseEntity<String> draftPlayer(
            @PathVariable Long leagueId,
            @PathVariable Long playerId,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            draftService.draftPlayer(user.getUsername(), leagueId, playerId);
            return ResponseEntity.ok("Player drafted successfully.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Draft failed: " + e.getMessage());
        }
    }

    /** Moves a player to STARTER, BENCH or RESERVE (if that group has room). */
    @PutMapping("/{leagueId}/{playerId}/role")
    public ResponseEntity<String> setRole(
            @PathVariable Long leagueId,
            @PathVariable Long playerId,
            @RequestParam LineupRole role,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            return ResponseEntity.ok(draftService.setRole(user.getUsername(), leagueId, playerId, role));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /** Exchanges two players' lineup roles in one step. */
    @PutMapping("/{leagueId}/lineup/swap")
    public ResponseEntity<String> swapRoles(
            @PathVariable Long leagueId,
            @RequestParam Long playerId,
            @RequestParam Long otherPlayerId,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            return ResponseEntity.ok(draftService.swapRoles(user.getUsername(), leagueId, playerId, otherPlayerId));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{leagueId}/{playerId}/power-ups")
    public ResponseEntity<String> applyPowerUp(
            @PathVariable Long leagueId,
            @PathVariable Long playerId,
            @RequestBody ApplyPowerUpRequest request,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            draftService.applyPowerUp(user.getUsername(), leagueId, playerId, request.type());
            return ResponseEntity.ok(request.type() + " applied for 7 days.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/{leagueId}/power-ups")
    public List<PowerUpInventoryDto> getPowerUpInventory(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails user
    ) {
        return draftService.getPowerUpInventory(user.getUsername(), leagueId);
    }
}