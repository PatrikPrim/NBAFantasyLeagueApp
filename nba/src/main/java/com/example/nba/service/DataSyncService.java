package com.example.nba.service;

import com.example.nba.dto.PlayerDto;
import com.example.nba.dto.GameStatDto;
import com.example.nba.model.Player;
import com.example.nba.model.PlayerGameStats;
import com.example.nba.repository.PlayerGameStatsRepository;
import com.example.nba.repository.PlayerRepository;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;

import java.util.List;

@Service
public class DataSyncService {

    private final NbaDataService nbaDataService;
    private final PlayerRepository playerRepository;
    private final PlayerGameStatsRepository gameStatsRepository;
    private final EntityManager entityManager;

    // Spring automatically injects both services here
    public DataSyncService(NbaDataService nbaDataService, PlayerRepository playerRepository, PlayerGameStatsRepository gameStatsRepository, EntityManager entityManager) {
        this.nbaDataService = nbaDataService;
        this.playerRepository = playerRepository;
        this.gameStatsRepository = gameStatsRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public void performPlayerSync() {
        System.out.println("2/4: Fetching players from Python (The Dependency)...");

        // Existing logic from your old syncPlayers method
        List<PlayerDto> dtos = nbaDataService.fetchActivePlayers();

        // Convert to Entities
        List<Player> entities = dtos.stream()
                .map(dto -> new Player(dto.id(), dto.fullName(), dto.isActive()))
                .toList();

        // Save
        playerRepository.saveAll(entities);
        System.out.println("Player list updated successfully. Committing transaction now.");
    }

    // The method that should run automatically at 4 AM
    @Scheduled(cron = "0 0 4 * * ?")
    @Transactional
    public void syncSeasonStats() {
        System.out.println("1/4: Starting Season Stats Sync Process...");

        // -----------------------------------------------------------------
        // STEP 1: Perform Player Sync (Runs, commits, but cache is stale)
        // -----------------------------------------------------------------
        performPlayerSync();

        // -----------------------------------------------------------------
        // STEP 2: CRUCIAL CACHE CLEAR FIX
        // Force Hibernate to recognize the committed changes from the previous transaction.
        // -----------------------------------------------------------------
        entityManager.flush();
        entityManager.clear();
        System.out.println("Hibernate cache manually cleared. Reading fresh player list.");

        // -----------------------------------------------------------------
        // STEP 3: The Stats Logic (Now runs against a fresh view of the DB)
        // -----------------------------------------------------------------

        System.out.println("3/4: Fetching stats from Python...");
        List<GameStatDto> dtos = nbaDataService.fetchSeasonStats();

        if (dtos == null || dtos.isEmpty()) {
            System.out.println("No stats found. Skipping save.");
            return;
        }

        // Clear old stats (optional, but good for testing)
        gameStatsRepository.deleteAll();

        int missingPlayerCount = 0;
        System.out.println("4/4: Mapping and saving stats to database...");

        List<PlayerGameStats> entities = dtos.stream()
                .map(dto -> {
                    Player playerRef;
                    try {
                        // This call should now reliably find the player if it was just synced.
                        playerRef = playerRepository.getReferenceById(Long.valueOf(dto.playerId()));
                    } catch (Exception e) { // Catching a general exception for safety
                        System.err.println("Skipping stat for unknown player ID: " + dto.playerId());
                        return null;
                    }

                    return new PlayerGameStats(
                            playerRef,
                            dto.gameDate(),
                            dto.points(),
                            dto.rebounds(),
                            dto.assists(),
                            dto.steals(),
                            dto.blocks(),
                            dto.turnovers()
                    );
                })
                .filter(java.util.Objects::nonNull)
                .toList();

        // Save to Database
        gameStatsRepository.saveAll(entities);

        System.out.println("Successfully synced " + entities.size() + " game stats!");
    }

    /*@PostConstruct // This runs when the app starts
    public void runTestSync() {
        try {
            syncPlayers();
        } catch (Exception e) {
            System.err.println("⚠️ WARNING: Could not sync with Python service.");
            System.err.println("Reason: " + e.getMessage());
            System.err.println("The app will start anyway, using existing database data.");
        }
    }*/
}