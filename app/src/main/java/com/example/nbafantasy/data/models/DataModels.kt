package com.example.nbafantasy.data.models

// Corresponds to LeagueDto from Java
data class League(
    val id: Long,
    val name: String,
    val maxTeams: Int,
    val currentTeams: Int,
    val joined: Boolean,
    val myTeamId: Long?,
    val myTeamName: String?,
    // Nullable because Gson bypasses Kotlin defaults when a field is missing.
    val draftStatus: DraftStatus? = null,
    val creator: Boolean = false,
    /** The draft is running and the user's team is on the clock. */
    val myTurnToPick: Boolean = false,
    /** Time left for the user's pick when this was fetched; null unless [myTurnToPick]. */
    val pickMillisRemaining: Long? = null
) {
    val isOpenToJoin: Boolean
        get() = (draftStatus ?: DraftStatus.PRE_DRAFT) == DraftStatus.PRE_DRAFT &&
            currentTeams < maxTeams
}

enum class DraftStatus(val displayName: String) {
    PRE_DRAFT("Waiting for draft"),
    DRAFTING("Draft in progress"),
    COMPLETED("Draft complete")
}

// Corresponds to DraftStateDto from Java
data class DraftOverview(
    val leagueId: Long,
    val status: DraftStatus,
    val creator: Boolean,
    val canStart: Boolean,
    val teamCount: Int,
    val rounds: Int,
    val totalPicks: Int,
    val currentPickNumber: Int?,
    val currentRound: Int?,
    val onTheClockTeamId: Long?,
    val onTheClockTeamName: String?,
    val myTeamId: Long?,
    val myTurn: Boolean,
    /** Time left for the current pick, measured on the server when this snapshot was made. */
    val pickMillisRemaining: Long? = null,
    val pickTimeLimitSeconds: Int = 300,
    val order: List<DraftOrderEntry> = emptyList(),
    val picks: List<DraftPick> = emptyList(),
    /** ISO date (yyyy-MM-dd) of the first game that counts for scoring; null until the draft completes. */
    val scoringStartDate: String? = null
)

data class DraftOrderEntry(
    val teamId: Long,
    val teamName: String,
    val ownerName: String,
    val position: Int?
)

data class DraftPick(
    val pickNumber: Int,
    val round: Int,
    val teamId: Long,
    val teamName: String,
    val playerId: Long,
    val playerName: String,
    /** The team ran out of time and this player was drafted for it at random. */
    val autoPicked: Boolean = false
)

// Corresponds to LeaguePlayerDto from Java
data class Player(
    val id: Long,
    val fullName: String,
    val isActive: Boolean,
    val drafted: Boolean = false,
    val draftedByTeamName: String? = null,
    val myRosterPlayer: Boolean = false,
    /** Lineup role on the holding team; null if not rostered. */
    val role: LineupRole? = null,
    val activePowerUps: List<PowerUpType> = emptyList()
)

// Corresponds to PlayerStatsDto from Java. Dates are ISO strings (yyyy-MM-dd).
data class PlayerStats(
    val playerId: Long,
    val fullName: String,
    val isActive: Boolean? = null,
    val gamesPlayed: Int = 0,
    val pointsPerGame: Double = 0.0,
    val reboundsPerGame: Double = 0.0,
    val assistsPerGame: Double = 0.0,
    val stealsPerGame: Double = 0.0,
    val blocksPerGame: Double = 0.0,
    val fantasyPointsPerGame: Double = 0.0,
    val fantasyTeamId: Long? = null,
    val fantasyTeamName: String? = null,
    val myPlayer: Boolean = false,
    /** Lineup role on the holding team; null if not rostered. */
    val role: LineupRole? = null,
    val activePowerUps: List<ActivePowerUp> = emptyList(),
    /** Points scored for the fantasy team that holds the player; null if undrafted. */
    val fantasyPointsEarned: Double? = null,
    val scoringStartDate: String? = null
)

data class ActivePowerUp(
    val type: PowerUpType,
    val firstGameDate: String,
    val lastGameDate: String
)

/** Starters score 2x, bench 1x, reserves nothing. Starters and bench hold 5 players each. */
enum class LineupRole(
    val displayName: String,
    val groupName: String,
    val limit: Int?,
    val scoringLabel: String
) {
    STARTER("Starter", "Starters", 5, "2×"),
    BENCH("Bench", "Bench", 5, "1×"),
    RESERVE("Reserve", "Reserves", null, "no points");

    /** "Starter • 2×", "Reserve • no points". */
    val roleLine: String get() = "$displayName • $scoringLabel"
}

enum class PowerUpType(val displayName: String, val description: String) {
    SHOOTING_BOOST("Shooting Boost", "Doubles fantasy points from points scored."),
    REBOUNDING_BOOST("Rebounding Boost", "Doubles fantasy points from rebounds."),
    ASSIST_BOOST("Assist Boost", "Doubles fantasy points from assists."),
    DEFENSE_BOOST("Defense Boost", "Doubles fantasy points from steals and blocks."),
    SIXTH_MAN("6th Man", "Doubles fantasy points while on the bench."),
    MVP("MVP", "Doubles fantasy points while in the starters.")
}

data class PowerUpInventory(
    val type: PowerUpType,
    val remaining: Int
)

data class TradeTeam(
    val id: Long,
    val name: String,
    val ownerName: String,
    val score: Double,
    val powerUps: List<PowerUpInventory> = emptyList()
)

enum class TradeAssetType {
    PLAYER,
    POWER_UP,
    POINTS
}

enum class TradeAssetSide {
    OFFERED,
    REQUESTED
}

enum class TradeStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    WITHDRAWN,
    EXPIRED
}

data class TradeAsset(
    val side: TradeAssetSide,
    val type: TradeAssetType,
    val playerId: Long? = null,
    val playerName: String? = null,
    val powerUpType: PowerUpType? = null,
    val quantity: Double = 1.0,
    /** Lineup role on the holding team; null if not rostered. */
    val role: LineupRole? = null,
    val activePowerUps: List<PowerUpType> = emptyList()
)

data class TradeOffer(
    val id: Long,
    val offeringTeamId: Long,
    val offeringTeamName: String,
    val offeringOwnerName: String,
    val receivingTeamId: Long,
    val receivingTeamName: String,
    val receivingOwnerName: String,
    val status: TradeStatus,
    val createdAt: String,
    /** ISO-8601 UTC instant; a pending offer is withdrawn automatically at this time. */
    val expiresAt: String? = null,
    val assets: List<TradeAsset> = emptyList()
)

// Corresponds to a row in your League Standings endpoint
data class StandingEntry(
    val teamId: Long,
    val teamName: String,
    val ownerName: String,
    val totalScore: Double
)