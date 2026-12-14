package com.example.nba.controller;

import com.example.nba.service.DataSyncService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/sync")
public class DataSyncController {

    private final DataSyncService dataSyncService;

    public DataSyncController(DataSyncService dataSyncService) {
        this.dataSyncService = dataSyncService;
    }

    // http://localhost:8080/admin/sync/stats
    @GetMapping("/stats")
    public String triggerStatsSync() {
        // We explicitly separate the steps in the controller flow
        // The service methods will handle their own transactions (commit/clear cache)

        try {
            // STEP 1: Must succeed and commit first
            dataSyncService.performPlayerSync();

            // STEP 2: Only proceed if players are synced
            dataSyncService.syncSeasonStats();

            return "Synchronization SUCCESSFUL! Data is now in the database.";

        } catch (Exception e) {
            System.err.println("Synchronization FAILED: " + e.getMessage());
            e.printStackTrace();
            return "Synchronization FAILED. Check console for details. Error: " + e.getMessage();
        }
    }
}