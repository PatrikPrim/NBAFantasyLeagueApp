package com.example.nba.model;

public enum TradeStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    /** Taken back by the offering manager before it was answered. */
    WITHDRAWN,
    /** Not answered within {@link TradeOffer#LIFETIME}; withdrawn automatically. */
    EXPIRED
}
