package com.example.nba.model;

import jakarta.persistence.*;

import java.time.LocalDate;

/**
 * One continuous stretch of a player sitting in a team's roster spot with a fixed lineup role.
 * A game played on date D scores for the team whose tenure covers D, using that tenure's role.
 *
 * <p>Dates are game dates: {@code startDate} inclusive, {@code endDate} exclusive. A null
 * {@code endDate} means the tenure is still open.
 */
@Entity
@Table(name = "roster_tenures")
public class RosterTenure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fantasy_team_id", nullable = false)
    private FantasyTeam team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    /** The spot the player occupied; its power-ups apply to this tenure. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "roster_spot_id", nullable = false)
    private RosterSpot rosterSpot;

    @Enumerated(EnumType.STRING)
    @Column(name = "lineup_role", length = 10, nullable = false)
    private LineupRole role;

    @Column(nullable = false)
    private LocalDate startDate;

    private LocalDate endDate;

    protected RosterTenure() {}

    public RosterTenure(FantasyTeam team, Player player, RosterSpot rosterSpot, LineupRole role, LocalDate startDate) {
        this.team = team;
        this.player = player;
        this.rosterSpot = rosterSpot;
        this.role = role;
        this.startDate = startDate;
    }

    public Long getId() { return id; }
    public FantasyTeam getTeam() { return team; }
    public Player getPlayer() { return player; }
    public RosterSpot getRosterSpot() { return rosterSpot; }
    public LineupRole getRole() { return role; }
    public boolean isStarter() { return role == LineupRole.STARTER; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }

    /** True if closing at {@code endDate} would leave a tenure that covers no game dates. */
    public boolean wouldBeEmptyIfClosedAt(LocalDate endDate) {
        return !startDate.isBefore(endDate);
    }

    public void close(LocalDate endDate) {
        this.endDate = endDate;
    }
}
