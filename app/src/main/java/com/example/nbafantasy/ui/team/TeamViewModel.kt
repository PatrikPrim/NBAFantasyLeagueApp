package com.example.nbafantasy.ui.team

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.data.repository.LeaguePlayersRepository
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.network.toUserMessage
import com.example.nbafantasy.ui.common.UiMessage
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class TeamViewModel(
    private val leagueId: Long
) : MviViewModel<TeamState, TeamIntent, TeamEffect>(TeamState()) {

    init {
        // The roster follows the shared cache, so picks made on the Draft tab show up here too.
        viewModelScope.launch {
            LeaguePlayersRepository.players(leagueId).filterNotNull().collect { players ->
                val roster = players.filter { it.myRosterPlayer }
                reduce {
                    copy(
                        roster = roster,
                        // Drop selections that no longer make sense after a roster change.
                        pendingMove = pendingMove?.takeIf { move ->
                            roster.any { it.id == move.playerId && it.lineupRole != move.target }
                        },
                        powerUpTargetId = powerUpTargetId?.takeIf { id -> roster.any { it.id == id } }
                    )
                }
            }
        }
    }

    override fun onIntent(intent: TeamIntent) {
        when (intent) {
            TeamIntent.Refresh -> refresh()

            is TeamIntent.MovePlayer -> move(intent)

            is TeamIntent.SwapWith -> {
                val move = currentState.pendingMove ?: return
                runAction("Unable to swap players") {
                    LeaguePlayersRepository.swapRoles(leagueId, move.playerId, intent.otherPlayerId)
                }
            }

            TeamIntent.CancelMove -> reduce { copy(pendingMove = null) }

            is TeamIntent.OpenPowerUps -> reduce { copy(powerUpTargetId = intent.playerId) }

            TeamIntent.DismissPowerUps -> reduce { copy(powerUpTargetId = null) }

            is TeamIntent.ApplyPowerUp -> applyPowerUp(intent.playerId, intent.type)
        }
    }

    private fun move(intent: TeamIntent.MovePlayer) {
        val state = currentState
        if (state.isSubmitting) return
        val player = state.roster.find { it.id == intent.playerId } ?: return
        if (player.lineupRole == intent.target) return

        if (state.isFull(intent.target)) {
            reduce { copy(pendingMove = PendingMove(intent.playerId, intent.target)) }
        } else {
            runAction("Unable to update lineup") {
                LeaguePlayersRepository.setRole(leagueId, intent.playerId, intent.target)
            }
        }
    }

    private fun refresh() {
        reduce { copy(isLoading = true) }
        viewModelScope.launch {
            try {
                LeaguePlayersRepository.refresh(leagueId)
                loadInventory()
                reduce { copy(isLoading = false) }
            } catch (e: Exception) {
                reduce { copy(isLoading = false) }
                showError("Failed to load your team: ${e.toUserMessage()}")
            }
        }
    }

    private fun applyPowerUp(playerId: Long, type: PowerUpType) {
        reduce { copy(powerUpTargetId = null) }
        runAction("Unable to apply power-up") {
            LeaguePlayersRepository.applyPowerUp(leagueId, playerId, type).also {
                // Best-effort: the power-up was applied even if the count can't be reloaded now.
                runCatching { loadInventory() }
            }
        }
    }

    /** Runs one lineup/power-up action at a time and reports its message or error. */
    private fun runAction(errorPrefix: String, action: suspend () -> String) {
        if (currentState.isSubmitting) return
        reduce { copy(isSubmitting = true, pendingMove = null) }
        viewModelScope.launch {
            try {
                val message = action()
                reduce { copy(isSubmitting = false) }
                if (message.isNotBlank()) sendEffect(TeamEffect.ShowMessage(UiMessage.Info(message)))
            } catch (e: Exception) {
                reduce { copy(isSubmitting = false) }
                showError("$errorPrefix: ${e.toUserMessage()}")
            }
        }
    }

    private fun showError(text: String) = sendEffect(TeamEffect.ShowMessage(UiMessage.Error(text)))

    private suspend fun loadInventory() {
        val inventory = RetrofitClient.nbaApiService.getPowerUpInventory(leagueId)
        reduce { copy(powerUpInventory = inventory.associate { it.type to it.remaining }) }
    }
}

class TeamViewModelFactory(private val leagueId: Long) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TeamViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TeamViewModel(leagueId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
