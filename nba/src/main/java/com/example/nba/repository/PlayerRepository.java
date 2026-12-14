package com.example.nba.repository;

import com.example.nba.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlayerRepository extends JpaRepository<Player, Long> {

    /** Active players no team in the league has drafted yet. */
    @Query("SELECT p FROM Player p WHERE p.isActive = true AND NOT EXISTS ("
            + "SELECT r FROM RosterSpot r WHERE r.player = p AND r.team.league.id = :leagueId)")
    List<Player> findUndraftedActivePlayers(@Param("leagueId") Long leagueId);
}
