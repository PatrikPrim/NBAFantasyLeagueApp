package com.example.nba.repository;

import com.example.nba.model.FantasyLeague;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface FantasyLeagueRepository extends JpaRepository<FantasyLeague, Long> {

    /** Serializes draft actions (start, picks) and joins for a single league. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM FantasyLeague l WHERE l.id = :id")
    Optional<FantasyLeague> lockById(@Param("id") Long id);

    /** Running drafts whose current pick started before {@code cutoff} (or has no clock yet). */
    @Query("SELECT l.id FROM FantasyLeague l WHERE l.draftStatus = com.example.nba.model.DraftStatus.DRAFTING "
            + "AND (l.currentPickStartedAt IS NULL OR l.currentPickStartedAt <= :cutoff)")
    List<Long> findDraftsNeedingClockAction(@Param("cutoff") Instant cutoff);
}
