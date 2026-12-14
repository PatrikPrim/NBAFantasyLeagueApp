package com.example.nba.model;

import jakarta.persistence.*;

@Entity
@Table(name = "trade_assets")
public class TradeAsset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trade_offer_id", nullable = false)
    private TradeOffer tradeOffer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TradeAssetSide side;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TradeAssetType type;

    private Long playerId;

    @Enumerated(EnumType.STRING)
    private PowerUpType powerUpType;

    @Column(nullable = false)
    private double quantity;

    protected TradeAsset() {}

    public TradeAsset(TradeAssetSide side, TradeAssetType type, Long playerId, PowerUpType powerUpType, double quantity) {
        this.side = side;
        this.type = type;
        this.playerId = playerId;
        this.powerUpType = powerUpType;
        this.quantity = quantity;
    }

    public TradeAssetSide getSide() { return side; }
    public TradeAssetType getType() { return type; }
    public Long getPlayerId() { return playerId; }
    public PowerUpType getPowerUpType() { return powerUpType; }
    public double getQuantity() { return quantity; }
    void setTradeOffer(TradeOffer tradeOffer) { this.tradeOffer = tradeOffer; }
}
