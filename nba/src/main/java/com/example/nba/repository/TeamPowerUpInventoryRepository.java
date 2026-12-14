package com.example.nba.repository;

import com.example.nba.model.FantasyTeam;
import com.example.nba.model.TeamPowerUpInventory;
import com.example.nba.model.PowerUpType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TeamPowerUpInventoryRepository extends JpaRepository<TeamPowerUpInventory, Long> {
    List<TeamPowerUpInventory> findAllByTeamOrderByType(FantasyTeam team);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TeamPowerUpInventory> findByTeamAndType(FantasyTeam team, PowerUpType type);

    @Query("SELECT i FROM TeamPowerUpInventory i WHERE i.team.id = :teamId AND i.type = :type")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TeamPowerUpInventory> lockByTeamIdAndType(@Param("teamId") Long teamId, @Param("type") PowerUpType type);
}
