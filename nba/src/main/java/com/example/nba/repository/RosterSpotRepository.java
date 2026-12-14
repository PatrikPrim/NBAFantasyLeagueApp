package com.example.nba.repository;

import com.example.nba.model.LineupRole;
import com.example.nba.model.FantasyTeam;
import com.example.nba.model.Player;
import com.example.nba.model.RosterSpot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface RosterSpotRepository extends JpaRepository<RosterSpot, Long> {

    @Query("SELECT COUNT(r) > 0 FROM RosterSpot r WHERE r.player = :player AND r.team.league.id = :leagueId")
    boolean isPlayerDraftedInLeague(@Param("player") Player player, @Param("leagueId") Long leagueId);

    @Query("SELECT r FROM RosterSpot r JOIN FETCH r.team WHERE r.team.league.id = :leagueId AND r.player IS NOT NULL")
    List<RosterSpot> findDraftedSpotsInLeague(@Param("leagueId") Long leagueId);

    @Query("SELECT r FROM RosterSpot r JOIN FETCH r.team t JOIN FETCH t.owner "
            + "WHERE t.league.id = :leagueId AND r.player.id = :playerId")
    Optional<RosterSpot> findInLeagueByPlayerId(@Param("leagueId") Long leagueId, @Param("playerId") Long playerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RosterSpot> findByPlayerAndTeam(Player player, FantasyTeam team);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<RosterSpot> findAllByTeam(FantasyTeam team);

    /** Players currently in {@code role} on the team (empty spots don't count). */
    long countByTeamAndRoleAndPlayerIsNotNull(FantasyTeam team, LineupRole role);
}
