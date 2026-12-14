package com.example.nbafantasy.ui.team

import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.Player
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.ui.common.UiMessage

/** A player waiting to move into a full group; the user picks who in that group to swap with. */
data class PendingMove(val playerId: Long, val target: LineupRole)

data class TeamState(
    /** The user's own drafted players in this league. */
    val roster: List<Player> = emptyList(),
    val powerUpInventory: Map<PowerUpType, Int> = emptyMap(),
    /** Background refresh; cached data stays visible and interactive meanwhile. */
    val isLoading: Boolean = true,
    /** A lineup or power-up action is in flight; actions are disabled. */
    val isSubmitting: Boolean = false,
    val pendingMove: PendingMove? = null,
    /** Player whose power-up sheet is open. */
    val powerUpTargetId: Long? = null
) {
    fun playersIn(role: LineupRole): List<Player> = roster.filter { it.lineupRole == role }

    fun isFull(role: LineupRole): Boolean = role.limit?.let { playersIn(role).size >= it } ?: false

    val movingPlayer: Player?
        get() = pendingMove?.let { move -> roster.find { it.id == move.playerId } }

    val powerUpTarget: Player?
        get() = powerUpTargetId?.let { id -> roster.find { it.id == id } }

    val powerUpsLeft: Int
        get() = powerUpInventory.values.sum()
}

/** Rostered players always have a role; treat a missing one as bench defensively. */
val Player.lineupRole: LineupRole
    get() = role ?: LineupRole.BENCH

sealed interface TeamIntent {
    data object Refresh : TeamIntent

    /** Move a player to another group; if that group is full, start choosing who to swap with. */
    data class MovePlayer(val playerId: Long, val target: LineupRole) : TeamIntent
    /** Complete a pending move by exchanging roles with [otherPlayerId]. */
    data class SwapWith(val otherPlayerId: Long) : TeamIntent
    data object CancelMove : TeamIntent

    data class OpenPowerUps(val playerId: Long) : TeamIntent
    data object DismissPowerUps : TeamIntent
    data class ApplyPowerUp(val playerId: Long, val type: PowerUpType) : TeamIntent
}

sealed interface TeamEffect {
    data class ShowMessage(val message: UiMessage) : TeamEffect
}
