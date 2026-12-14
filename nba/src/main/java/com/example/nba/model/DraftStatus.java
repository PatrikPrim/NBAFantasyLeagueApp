package com.example.nba.model;

public enum DraftStatus {
    /** Teams can join; nobody can draft yet. */
    PRE_DRAFT,
    /** Snake draft in progress; only the team on the clock can pick. */
    DRAFTING,
    /** Rosters are final; players can only move through trades. */
    COMPLETED
}
