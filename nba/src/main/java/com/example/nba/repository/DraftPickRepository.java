package com.example.nba.repository;

import com.example.nba.model.DraftPick;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DraftPickRepository extends JpaRepository<DraftPick, Long> {

    @Query("SELECT p FROM DraftPick p JOIN FETCH p.team JOIN FETCH p.player " +
            "WHERE p.league.id = :leagueId ORDER BY p.pickNumber")
    List<DraftPick> findAllForLeague(@Param("leagueId") Long leagueId);
}
