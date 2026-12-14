package com.example.nba.model;

import jakarta.persistence.*;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "trade_offers")
public class TradeOffer {

    /** How long an offer stays open before it is withdrawn automatically. */
    public static final Duration LIFETIME = Duration.ofDays(7);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "offering_team_id", nullable = false)
    private FantasyTeam offeringTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiving_team_id", nullable = false)
    private FantasyTeam receivingTeam;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TradeStatus status = TradeStatus.PENDING;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "tradeOffer", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TradeAsset> assets = new ArrayList<>();

    protected TradeOffer() {}

    public TradeOffer(FantasyTeam offeringTeam, FantasyTeam receivingTeam) {
        this.offeringTeam = offeringTeam;
        this.receivingTeam = receivingTeam;
    }

    public TradeOffer(FantasyTeam offeringTeam, FantasyTeam receivingTeam, Instant createdAt) {
        this(offeringTeam, receivingTeam);
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public FantasyTeam getOfferingTeam() { return offeringTeam; }
    public FantasyTeam getReceivingTeam() { return receivingTeam; }
    public TradeStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return createdAt.plus(LIFETIME); }
    public boolean isExpiredAt(Instant instant) { return !instant.isBefore(getExpiresAt()); }
    public List<TradeAsset> getAssets() { return assets; }
    public void addAsset(TradeAsset asset) {
        assets.add(asset);
        asset.setTradeOffer(this);
    }
    public void setStatus(TradeStatus status) { this.status = status; }
}
