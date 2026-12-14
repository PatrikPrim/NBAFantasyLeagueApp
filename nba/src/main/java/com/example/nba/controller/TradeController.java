package com.example.nba.controller;

import com.example.nba.dto.CreateTradeRequest;
import com.example.nba.dto.TradeAssetDto;
import com.example.nba.dto.TradeOfferDto;
import com.example.nba.dto.TradeTeamDto;
import com.example.nba.service.TradeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leagues/{leagueId}")
public class TradeController {

    private final TradeService tradeService;

    public TradeController(TradeService tradeService) {
        this.tradeService = tradeService;
    }

    @GetMapping("/teams")
    public List<TradeTeamDto> getTeams(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails user
    ) {
        return tradeService.getLeagueTeams(user.getUsername(), leagueId);
    }

    @GetMapping("/teams/{teamId}/roster")
    public List<TradeAssetDto> getTeamRoster(
            @PathVariable Long leagueId,
            @PathVariable Long teamId,
            @AuthenticationPrincipal UserDetails user
    ) {
        return tradeService.getTeamRoster(user.getUsername(), leagueId, teamId);
    }

    @PostMapping("/trades")
    public ResponseEntity<?> createTrade(
            @PathVariable Long leagueId,
            @RequestBody CreateTradeRequest request,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            return ResponseEntity.ok(tradeService.createOffer(user.getUsername(), leagueId, request));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/trades")
    public List<TradeOfferDto> getTrades(
            @PathVariable Long leagueId,
            @AuthenticationPrincipal UserDetails user
    ) {
        return tradeService.getOffers(user.getUsername(), leagueId);
    }

    @PostMapping("/trades/{tradeId}/accept")
    public ResponseEntity<?> acceptTrade(
            @PathVariable Long leagueId,
            @PathVariable Long tradeId,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            return ResponseEntity.ok(tradeService.acceptOffer(user.getUsername(), leagueId, tradeId));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/trades/{tradeId}/withdraw")
    public ResponseEntity<?> withdrawTrade(
            @PathVariable Long leagueId,
            @PathVariable Long tradeId,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            return ResponseEntity.ok(tradeService.withdrawOffer(user.getUsername(), leagueId, tradeId));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/trades/{tradeId}/decline")
    public ResponseEntity<?> declineTrade(
            @PathVariable Long leagueId,
            @PathVariable Long tradeId,
            @AuthenticationPrincipal UserDetails user
    ) {
        try {
            return ResponseEntity.ok(tradeService.declineOffer(user.getUsername(), leagueId, tradeId));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
