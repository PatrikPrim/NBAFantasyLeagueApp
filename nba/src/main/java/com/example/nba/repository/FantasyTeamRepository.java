package com.example.nba.repository;

import com.example.nba.model.AppUser;
import com.example.nba.model.FantasyLeague;
import com.example.nba.model.FantasyTeam;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface FantasyTeamRepository extends JpaRepository<FantasyTeam, Long> {

    Optional<FantasyTeam> findByOwnerAndLeague(AppUser owner, FantasyLeague league);

    Optional<FantasyTeam> findByOwnerAndLeagueId(AppUser owner, Long leagueId);

    List<FantasyTeam> findAllByOwner(AppUser owner);

    List<FantasyTeam> findAllByLeagueId(Long leagueId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM FantasyTeam t WHERE t.id = :id")
    Optional<FantasyTeam> lockById(@Param("id") Long id);
}