package com.example.nba.model;

import jakarta.persistence.*;

@Entity
@Table(name = "players")
public class Player {

    @Id
    // We do NOT use @GeneratedValue because we want to use the REAL NBA IDs
    private Long id;

    private String fullName;
    private Boolean isActive;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fantasy_team_id")
    private FantasyTeam fantasyTeam;

    // JPA requires a default empty constructor
    public Player() {}

    public Player(Long id, String fullName, Boolean isActive) {
        this.id = id;
        this.fullName = fullName;
        this.isActive = isActive;
    }

    // Getters and Setters

    // IMPLEMENTATION OF getFantasyTeam()
    public FantasyTeam getFantasyTeam() {
        return fantasyTeam;
    }

    // IMPLEMENTATION OF setFantasyTeam()
    public void setFantasyTeam(FantasyTeam fantasyTeam) {
        this.fantasyTeam = fantasyTeam;
    }
    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public Boolean getIsActive() { return isActive; }
    public void setId(Long id) {
        this.id = id;
    }
}
