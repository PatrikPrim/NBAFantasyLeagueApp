package com.example.nba.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "draft_picks",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"league_id", "pick_number"}),
                @UniqueConstraint(columnNames = {"league_id", "player_id"})
        }
)
public class DraftPick {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "league_id", nullable = false)
    private FantasyLeague league;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fantasy_team_id", nullable = false)
    private FantasyTeam team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    /** 1-based overall pick number within the league's draft. */
    @Column(name = "pick_number", nullable = false)
    private int pickNumber;

    /** 1-based round number. */
    @Column(nullable = false)
    private int round;

    @Column(nullable = false)
    private Instant pickedAt;

    /** True if the team ran out of time and the player was chosen at random. */
    @Column(name = "auto_picked")
    private Boolean autoPicked = false;

    protected DraftPick() {}

    public DraftPick(FantasyLeague league, FantasyTeam team, Player player, int pickNumber, int round, Instant pickedAt) {
        this(league, team, player, pickNumber, round, pickedAt, false);
    }

    public DraftPick(FantasyLeague league, FantasyTeam team, Player player, int pickNumber, int round,
                     Instant pickedAt, boolean autoPicked) {
        this.league = league;
        this.team = team;
        this.player = player;
        this.pickNumber = pickNumber;
        this.round = round;
        this.pickedAt = pickedAt;
        this.autoPicked = autoPicked;
    }

    public Long getId() { return id; }
    public FantasyLeague getLeague() { return league; }
    public FantasyTeam getTeam() { return team; }
    public Player getPlayer() { return player; }
    public int getPickNumber() { return pickNumber; }
    public int getRound() { return round; }
    public Instant getPickedAt() { return pickedAt; }
    public boolean isAutoPicked() { return Boolean.TRUE.equals(autoPicked); }
}
