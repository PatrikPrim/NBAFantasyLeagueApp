package com.example.nba.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "player_game_stats")
public class PlayerGameStats {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Which player did this?
    @ManyToOne
    @JoinColumn(name = "player_id")
    private Player player;

    private LocalDate date;

    // The raw stats
    private int points;
    private int rebounds;
    private int assists;
    private int steals;
    private int blocks;
    private int turnovers;

    // Calculated Fantasy Score (We store this so we don't have to recalc every time)
    private double fantasyPoints;

    public PlayerGameStats() {}

    public PlayerGameStats(Player player, LocalDate date, int pts, int reb, int ast, int stl, int blk, int to) {
        this.player = player;
        this.date = date;
        this.points = pts;
        this.rebounds = reb;
        this.assists = ast;
        this.steals = stl;
        this.blocks = blk;
        this.turnovers = to;
        this.fantasyPoints = calculateFantasyPoints();
    }

    // Standard ESPN/Yahoo Scoring Formula
    public double calculateFantasyPoints() {
        return points
                + (rebounds * 1.2)
                + (assists * 1.5)
                + (steals * 3.0)
                + (blocks * 3.0)
                - (turnovers * 1.0);
    }

    // Getters...
    public double getFantasyPoints() { return fantasyPoints; }
    public LocalDate getDate() { return date; }
    public int getPoints() { return points; }
    public int getRebounds() { return rebounds; }
    public int getAssists() { return assists; }
    public int getSteals() { return steals; }
    public int getBlocks() { return blocks; }
    public int getTurnovers() { return turnovers; }
}
