package com.example.nba.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "player_power_ups")
public class PlayerPowerUp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "roster_spot_id", nullable = false)
    private RosterSpot rosterSpot;

    @Enumerated(EnumType.STRING)
    @Column(name = "power_up_type", nullable = false)
    private PowerUpType type;

    @Column(nullable = false)
    private Instant appliedAt;

    @Column(nullable = false)
    private Instant expiresAt;

    protected PlayerPowerUp() {}

    public PlayerPowerUp(RosterSpot rosterSpot, PowerUpType type, Instant appliedAt, Instant expiresAt) {
        this.rosterSpot = rosterSpot;
        this.type = type;
        this.appliedAt = appliedAt;
        this.expiresAt = expiresAt;
    }

    public PowerUpType getType() {
        return type;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    /** First game date this power-up boosts. */
    public java.time.LocalDate getFirstGameDate() {
        return ScoringCalendar.effectiveDate(appliedAt);
    }

    /** Last game date this power-up boosts (inclusive). */
    public java.time.LocalDate getLastGameDate() {
        return ScoringCalendar.effectiveDate(expiresAt).minusDays(1);
    }

    public void setRosterSpot(RosterSpot rosterSpot) {
        this.rosterSpot = rosterSpot;
    }

    public boolean isActiveAt(Instant instant) {
        return !instant.isBefore(appliedAt) && instant.isBefore(expiresAt);
    }

    public void expireAt(Instant instant) {
        if (instant.isBefore(expiresAt)) {
            expiresAt = instant;
        }
    }

    /**
     * Whether this power-up boosts a game played on {@code gameDate}. Like every scoring change it
     * takes effect from the next game day, so it can't boost a game already played: a 7-day
     * power-up applied on day D covers games on D+1 through D+7.
     */
    public boolean isActiveFor(java.time.LocalDate gameDate) {
        java.time.LocalDate startDate = ScoringCalendar.effectiveDate(appliedAt);
        java.time.LocalDate endDate = ScoringCalendar.effectiveDate(expiresAt);
        return !gameDate.isBefore(startDate) && gameDate.isBefore(endDate);
    }
}
