package com.example.nba.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import java.time.Instant;

@Entity
@Table(name = "roster_spots")
public class RosterSpot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Which Fantasy Team owns this spot?
    @ManyToOne
    @JoinColumn(name = "fantasy_team_id")
    @JsonIgnore // Stop infinite loops when printing JSON
    private FantasyTeam team;

    // Which Real NBA Player is in this spot?
    @ManyToOne
    @JoinColumn(name = "player_id")
    private Player player;

    /** Meaningful only while the spot holds a player. */
    @Enumerated(EnumType.STRING)
    @Column(name = "lineup_role", length = 10, nullable = false)
    private LineupRole role = LineupRole.BENCH;

    @OneToMany(mappedBy = "rosterSpot", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PlayerPowerUp> powerUps = new ArrayList<>();

    public RosterSpot() {}

    public RosterSpot(FantasyTeam fantasyTeam, Player player) {
        this.team = fantasyTeam;
        this.player = player;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public FantasyTeam getFantasyTeam() { return team; }
    public Player getPlayer() { return player; }
    public LineupRole getRole() { return role; }
    public boolean isStarter() { return role == LineupRole.STARTER; }
    public List<PlayerPowerUp> getPowerUps() { return powerUps; }
    public void setPlayer(Player player) { this.player = player; }
    public void setRole(LineupRole role) { this.role = role; }
    public void setFantasyTeam(FantasyTeam team) { this.team = team; }

    public void transferActivePowerUpsTo(RosterSpot destination, Instant now) {
        List<PlayerPowerUp> active = powerUps.stream()
                .filter(powerUp -> powerUp.isActiveAt(now))
                .toList();
        for (PlayerPowerUp powerUp : active) {
            powerUps.remove(powerUp);
            powerUp.setRosterSpot(destination);
            destination.getPowerUps().add(powerUp);
        }
    }
}
