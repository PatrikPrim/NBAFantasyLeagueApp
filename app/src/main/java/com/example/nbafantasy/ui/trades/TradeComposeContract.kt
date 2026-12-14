package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.Player
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.data.models.TradeAsset
import com.example.nbafantasy.data.models.TradeAssetSide
import com.example.nbafantasy.data.models.TradeTeam
import com.example.nbafantasy.ui.common.UiMessage

/** Roster spots per team; the backend rejects trades that would push a team past it. */
const val ROSTER_SIZE = 15

/** A player that can be picked on either side of the trade, normalized for display. */
data class TradePlayerOption(
    val id: Long,
    val name: String,
    val role: LineupRole?,
    val activePowerUp: PowerUpType?
)

data class TradeComposeState(
    val ownTeam: TradeTeam? = null,
    val receivingTeam: TradeTeam? = null,
    val ownPlayers: List<Player> = emptyList(),
    val targetPlayers: List<TradeAsset> = emptyList(),
    val offeredPlayerIds: Set<Long> = emptySet(),
    val requestedPlayerIds: Set<Long> = emptySet(),
    val offeredPowerUps: Map<PowerUpType, Int> = emptyMap(),
    val requestedPowerUps: Map<PowerUpType, Int> = emptyMap(),
    val offeredPoints: String = "",
    val requestedPoints: String = "",
    /** Which side's assets are being edited (the "You give" / "You get" tab). */
    val selectedSide: TradeAssetSide = TradeAssetSide.OFFERED,
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    /** Teams/rosters couldn't be loaded; shown inline since the form is unusable without them. */
    val loadError: String? = null
) {
    /** OFFERED = assets leaving the user's team, REQUESTED = assets asked from the other team. */
    fun teamFor(side: TradeAssetSide): TradeTeam? =
        if (side == TradeAssetSide.OFFERED) ownTeam else receivingTeam

    fun playerIdsFor(side: TradeAssetSide): Set<Long> =
        if (side == TradeAssetSide.OFFERED) offeredPlayerIds else requestedPlayerIds

    fun powerUpsFor(side: TradeAssetSide): Map<PowerUpType, Int> =
        if (side == TradeAssetSide.OFFERED) offeredPowerUps else requestedPowerUps

    fun pointsFor(side: TradeAssetSide): String =
        if (side == TradeAssetSide.OFFERED) offeredPoints else requestedPoints

    fun playerOptionsFor(side: TradeAssetSide): List<TradePlayerOption> =
        if (side == TradeAssetSide.OFFERED) {
            ownPlayers.map { TradePlayerOption(it.id, it.fullName, it.role, it.activePowerUps.firstOrNull()) }
        } else {
            targetPlayers.mapNotNull { asset ->
                asset.playerId?.let { id ->
                    TradePlayerOption(id, asset.playerName ?: "Player", asset.role, asset.activePowerUps.firstOrNull())
                }
            }
        }

    /** Human-readable list of everything selected on one side, for the summary bar. */
    fun summaryFor(side: TradeAssetSide): List<String> {
        val names = playerOptionsFor(side).associate { it.id to it.name }
        val powerUps = powerUpsFor(side)
        return buildList {
            playerIdsFor(side).forEach { add(names[it] ?: "Player") }
            PowerUpType.entries.forEach { type ->
                powerUps[type]?.takeIf { it > 0 }?.let { add("$it× ${type.displayName}") }
            }
            pointsFor(side).toIntOrNull()?.takeIf { it > 0 }?.let { add("$it pts") }
        }
    }

    val hasBothSides: Boolean
        get() = summaryFor(TradeAssetSide.OFFERED).isNotEmpty() && summaryFor(TradeAssetSide.REQUESTED).isNotEmpty()

    /** A problem the backend would reject, explained up front; null when the offer can be sent. */
    val blockingIssue: String?
        get() {
            if (isLoading || loadError != null) return null
            val theirName = receivingTeam?.name ?: "They"
            val give = offeredPlayerIds.size
            val get = requestedPlayerIds.size
            val mineAfter = ownPlayers.size - give + get
            val theirsAfter = targetPlayers.size - get + give
            val offeredPoints = offeredPoints.toIntOrNull() ?: 0
            val requestedPoints = requestedPoints.toIntOrNull() ?: 0
            return when {
                mineAfter > ROSTER_SIZE ->
                    "You'd end up with $mineAfter players (max $ROSTER_SIZE). Give more players or ask for fewer."
                theirsAfter > ROSTER_SIZE ->
                    "$theirName would end up with $theirsAfter players (max $ROSTER_SIZE). Ask for more players or offer fewer."
                ownTeam != null && offeredPoints > ownTeam.score ->
                    "You only have ${ownTeam.score.toInt()} points to offer."
                receivingTeam != null && requestedPoints > receivingTeam.score ->
                    "$theirName only has ${receivingTeam.score.toInt()} points."
                else -> null
            }
        }

    val canSubmit: Boolean
        get() = !isLoading && !isSubmitting && loadError == null && hasBothSides && blockingIssue == null
}

sealed interface TradeComposeIntent {
    data object Load : TradeComposeIntent
    data class SideSelected(val side: TradeAssetSide) : TradeComposeIntent
    data class PlayerToggled(
        val side: TradeAssetSide,
        val playerId: Long,
        val selected: Boolean
    ) : TradeComposeIntent
    data class PowerUpQuantityChanged(
        val side: TradeAssetSide,
        val type: PowerUpType,
        val delta: Int
    ) : TradeComposeIntent
    data class PointsChanged(val side: TradeAssetSide, val value: String) : TradeComposeIntent
    data object Submit : TradeComposeIntent
}

sealed interface TradeComposeEffect {
    data class ShowMessage(val message: UiMessage) : TradeComposeEffect
    data object TradeSent : TradeComposeEffect
}
