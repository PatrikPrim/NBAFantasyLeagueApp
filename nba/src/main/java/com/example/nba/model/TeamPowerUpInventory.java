package com.example.nba.model;

import jakarta.persistence.*;

@Entity
@Table(
        name = "team_power_up_inventory",
        uniqueConstraints = @UniqueConstraint(columnNames = {"team_id", "power_up_type"})
)
public class TeamPowerUpInventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private FantasyTeam team;

    @Enumerated(EnumType.STRING)
    @Column(name = "power_up_type", nullable = false)
    private PowerUpType type;

    @Column(nullable = false)
    private int remaining;

    protected TeamPowerUpInventory() {}

    public TeamPowerUpInventory(FantasyTeam team, PowerUpType type, int remaining) {
        this.team = team;
        this.type = type;
        this.remaining = remaining;
    }

    public PowerUpType getType() {
        return type;
    }

    public int getRemaining() {
        return remaining;
    }

    public void add(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Power-up amount must be positive.");
        }
        remaining += amount;
    }

    public void consume() {
        if (remaining <= 0) {
            throw new IllegalStateException("No " + type + " power-ups remain.");
        }
        remaining--;
    }
}
