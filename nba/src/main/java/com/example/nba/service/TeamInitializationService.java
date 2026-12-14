package com.example.nba.service;

import com.example.nba.model.FantasyTeam;
import com.example.nba.model.PowerUpType;
import com.example.nba.model.RosterSpot;
import com.example.nba.model.TeamPowerUpInventory;
import com.example.nba.repository.RosterSpotRepository;
import com.example.nba.repository.TeamPowerUpInventoryRepository;
import org.springframework.stereotype.Service;

@Service
public class TeamInitializationService {

    private final RosterSpotRepository rosterSpotRepository;
    private final TeamPowerUpInventoryRepository inventoryRepository;
    /** Most players a team may hold (the draft fills all but one spot, see {@link SnakeDraft#ROUNDS}). */
    public static final int ROSTER_SIZE = 15;

    public TeamInitializationService(
            RosterSpotRepository rosterSpotRepository,
            TeamPowerUpInventoryRepository inventoryRepository
    ) {
        this.rosterSpotRepository = rosterSpotRepository;
        this.inventoryRepository = inventoryRepository;
    }

    /**
     * Creates and saves 15 empty RosterSpot entities for a newly created team.
     */
    public void initializeRoster(FantasyTeam team) {
        for (int i = 0; i < ROSTER_SIZE; i++) {
            RosterSpot spot = new RosterSpot();
            spot.setFantasyTeam(team);



            rosterSpotRepository.save(spot);
        }
        for (PowerUpType type : PowerUpType.values()) {
            inventoryRepository.save(new TeamPowerUpInventory(team, type, 3));
        }
        System.out.println("Initialized " + ROSTER_SIZE + " empty roster spots for team: " + team.getName());
    }
}