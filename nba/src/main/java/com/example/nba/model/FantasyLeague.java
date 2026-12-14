package com.example.nba.model;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "fantasy_leagues")
public class FantasyLeague {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // Auto-increment ID
    private Long id;

    private String name;
    private Integer maxTeams;

    // RELATIONSHIP: One League contains many Teams
    @OneToMany(mappedBy = "league", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference // Prevents infinite JSON loops
    private List<FantasyTeam> teams = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id", nullable = false)
    private AppUser creator;

    @Enumerated(EnumType.STRING)
    @Column(name = "draft_status", length = 20, nullable = false)
    private DraftStatus draftStatus = DraftStatus.PRE_DRAFT;

    /** Number of picks made so far; the next pick index (0-based) in the snake order. */
    @Column(name = "picks_made", nullable = false)
    private int picksMade = 0;

    /** When the last pick was made; null until the draft is completed. */
    @Column(name = "draft_completed_at")
    private Instant draftCompletedAt;

    /** Each team gets this long to make its pick before a random player is drafted for it. */
    public static final Duration PICK_TIME_LIMIT = Duration.ofMinutes(5);

    /** When the team now on the clock got the pick; null when no draft is running. */
    @Column(name = "current_pick_started_at")
    private Instant currentPickStartedAt;

    public FantasyLeague() {}

    public FantasyLeague(String name, Integer maxTeams) {
        this.name = name;
        this.maxTeams = maxTeams;
    }

    // Helper method to add teams easily
    public void addTeam(FantasyTeam team) {
        teams.add(team);
        team.setLeague(this);
    }

    // Getters and Setters
    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getMaxTeams() { return maxTeams; }
    public void setMaxTeams(Integer maxTeams) { this.maxTeams = maxTeams; }
    public List<FantasyTeam> getTeams() { return teams; }
    public void setTeams(List<FantasyTeam> teams) { this.teams = teams; }

    public AppUser getCreator() { return creator; }
    public void setCreator(AppUser creator) { this.creator = creator; }

    public boolean isCreatedBy(AppUser user) {
        return creator != null && user != null && creator.getUsername().equals(user.getUsername());
    }

    public DraftStatus getDraftStatus() { return draftStatus; }

    public int getPicksMade() { return picksMade; }

    public void startDraft() {
        startDraft(Instant.now());
    }

    public void startDraft(Instant startedAt) {
        if (draftStatus != DraftStatus.PRE_DRAFT) {
            throw new IllegalStateException("The draft has already started.");
        }
        draftStatus = DraftStatus.DRAFTING;
        picksMade = 0;
        currentPickStartedAt = startedAt;
    }

    public void recordPick(int totalPicks) {
        recordPick(totalPicks, Instant.now());
    }

    /** Advances the draft by one pick and completes it once every pick has been made. */
    public void recordPick(int totalPicks, Instant pickedAt) {
        if (draftStatus != DraftStatus.DRAFTING) {
            throw new IllegalStateException("The draft is not in progress.");
        }
        picksMade++;
        if (picksMade >= totalPicks) {
            draftStatus = DraftStatus.COMPLETED;
            draftCompletedAt = pickedAt;
            currentPickStartedAt = null;
        } else {
            // The next team's clock starts now.
            currentPickStartedAt = pickedAt;
        }
    }

    /** When the current pick must be made by; null when no draft is running. */
    public Instant getPickDeadline() {
        if (draftStatus != DraftStatus.DRAFTING || currentPickStartedAt == null) {
            return null;
        }
        return currentPickStartedAt.plus(PICK_TIME_LIMIT);
    }

    public boolean isPickOverdueAt(Instant now) {
        Instant deadline = getPickDeadline();
        return deadline != null && !now.isBefore(deadline);
    }

    /** Starts the clock for drafts that were already running before pick clocks existed. */
    public void startPickClockIfMissing(Instant now) {
        if (draftStatus == DraftStatus.DRAFTING && currentPickStartedAt == null) {
            currentPickStartedAt = now;
        }
    }

    public Instant getDraftCompletedAt() { return draftCompletedAt; }

    /**
     * First game date whose stats count toward team scores: the day after the draft completed.
     * Games on the completion day itself are excluded because they may already have been played.
     * Null until the draft is {@link DraftStatus#COMPLETED}.
     */
    public LocalDate getScoringStartDate() {
        if (draftCompletedAt == null) {
            return null;
        }
        return ScoringCalendar.effectiveDate(draftCompletedAt);
    }
}