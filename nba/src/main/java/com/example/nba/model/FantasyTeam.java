package com.example.nba.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.Set;

@Entity
@Table(
        name = "fantasy_teams",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "league_id"})
)
public class FantasyTeam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(nullable = false, columnDefinition = "double precision default 0")
    private double scoreAdjustment = 0.0;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser owner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "league_id", nullable = false)
    @JsonBackReference
    private FantasyLeague league;

    /** 1-based slot in the league's first-round draft order; null until the draft starts. */
    private Integer draftPosition;

    // We keep the roster spots link, but it doesn't create a column in this table
    @OneToMany(mappedBy = "team", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JsonIgnore
    private Set<RosterSpot> rosterSpots;

    // ==========================================
    // 1. No-Arg Constructor (REQUIRED by JPA)
    // ==========================================
    public FantasyTeam() {
    }

    // ==========================================
    // 2. Convenience Constructor (Optional but helpful)
    // ==========================================
    // This makes it easy to create a new team in one line of code:
    // FantasyTeam team = new FantasyTeam("My Team", user, league);
    public FantasyTeam(String name, AppUser owner, FantasyLeague league) {
        this.name = name;
        this.owner = owner;
        this.league = league;
    }

    // ==========================================
    // Getters and Setters
    // ==========================================
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public double getScoreAdjustment() { return scoreAdjustment; }
    public void adjustScore(double amount) { this.scoreAdjustment += amount; }

    public AppUser getOwner() { return owner; }
    public void setOwner(AppUser owner) { this.owner = owner; }

    public FantasyLeague getLeague() { return league; }
    public void setLeague(FantasyLeague league) { this.league = league; }

    public Integer getDraftPosition() { return draftPosition; }
    public void setDraftPosition(Integer draftPosition) { this.draftPosition = draftPosition; }

    public Set<RosterSpot> getRosterSpots() { return rosterSpots; }
    public void setRosterSpots(Set<RosterSpot> rosterSpots) { this.rosterSpots = rosterSpots; }
}