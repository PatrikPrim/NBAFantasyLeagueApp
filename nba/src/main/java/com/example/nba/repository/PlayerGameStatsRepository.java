package com.example.nba.repository;

import com.example.nba.model.PlayerGameStats;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface PlayerGameStatsRepository extends JpaRepository<PlayerGameStats, Long> {
    List<PlayerGameStats> findByPlayerId(Long playerId);


    /** Games for a player with {@code from <= date < to}. */
    List<PlayerGameStats> findByPlayerIdAndDateGreaterThanEqualAndDateLessThan(
            Long playerId, LocalDate from, LocalDate to);
}
