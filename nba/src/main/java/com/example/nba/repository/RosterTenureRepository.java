package com.example.nba.repository;

import com.example.nba.model.RosterSpot;
import com.example.nba.model.RosterTenure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RosterTenureRepository extends JpaRepository<RosterTenure, Long> {

    Optional<RosterTenure> findByRosterSpotAndEndDateIsNull(RosterSpot rosterSpot);

    @Query("SELECT t FROM RosterTenure t JOIN FETCH t.player JOIN FETCH t.rosterSpot WHERE t.team.id = :teamId")
    List<RosterTenure> findAllForTeam(@Param("teamId") Long teamId);
}
