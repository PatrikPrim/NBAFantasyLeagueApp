package com.example.nba.repository;

import com.example.nba.model.TradeOffer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface TradeOfferRepository extends JpaRepository<TradeOffer, Long> {
    List<TradeOffer> findAllByReceivingTeam_League_IdOrderByCreatedAtDesc(Long leagueId);
    List<TradeOffer> findAllByOfferingTeam_League_IdOrderByCreatedAtDesc(Long leagueId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TradeOffer t WHERE t.id = :id")
    java.util.Optional<TradeOffer> lockById(@Param("id") Long id);

    /** Marks every still-pending offer created before {@code cutoff} as expired. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE TradeOffer t SET t.status = com.example.nba.model.TradeStatus.EXPIRED "
            + "WHERE t.status = com.example.nba.model.TradeStatus.PENDING AND t.createdAt < :cutoff")
    int expirePendingCreatedBefore(@Param("cutoff") Instant cutoff);
}
