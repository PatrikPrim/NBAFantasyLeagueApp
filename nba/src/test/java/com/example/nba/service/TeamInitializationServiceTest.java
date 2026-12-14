package com.example.nba.service;

import com.example.nba.model.FantasyTeam;
import com.example.nba.model.PowerUpType;
import com.example.nba.model.TeamPowerUpInventory;
import com.example.nba.repository.RosterSpotRepository;
import com.example.nba.repository.TeamPowerUpInventoryRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;

class TeamInitializationServiceTest {

    @Test
    void initializesThreeOfEveryPowerUpForNewTeams() {
        RosterSpotRepository rosterSpotRepository = mock(RosterSpotRepository.class);
        TeamPowerUpInventoryRepository inventoryRepository = mock(TeamPowerUpInventoryRepository.class);
        TeamInitializationService service = new TeamInitializationService(
                rosterSpotRepository,
                inventoryRepository
        );

        service.initializeRoster(new FantasyTeam());

        ArgumentCaptor<TeamPowerUpInventory> inventoryCaptor =
                ArgumentCaptor.forClass(TeamPowerUpInventory.class);
        verify(inventoryRepository, times(PowerUpType.values().length))
                .save(inventoryCaptor.capture());
        Map<PowerUpType, Integer> remainingByType = inventoryCaptor.getAllValues().stream()
                .collect(Collectors.toMap(TeamPowerUpInventory::getType, TeamPowerUpInventory::getRemaining));

        assertEquals(Arrays.stream(PowerUpType.values()).collect(Collectors.toSet()), remainingByType.keySet());
        assertEquals(PowerUpType.values().length, remainingByType.values().stream().filter(count -> count == 3).count());
        verify(rosterSpotRepository, times(15)).save(org.mockito.ArgumentMatchers.any());
    }
}
