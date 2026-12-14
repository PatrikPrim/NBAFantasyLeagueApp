package com.example.nbafantasy.ui.draft

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.nbafantasy.data.models.Player
import com.example.nbafantasy.data.repository.LeaguePlayersRepository
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.network.toUserMessage
import com.example.nbafantasy.ui.common.UiMessage
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * The screen sends [DraftIntent.Refresh] periodically while visible. Each refresh fetches the
 * (small) draft state; the shared player list in [LeaguePlayersRepository] is only re-fetched
 * when the number of picks has changed since it was last synced.
 */
class DraftViewModel(
    private val leagueId: Long
) : MviViewModel<DraftState, DraftIntent, DraftEffect>(DraftState()) {

    private var refreshJob: Job? = null

    /** Pick count the shared player list is known to reflect; null = not synced by this screen yet. */
    private var playersSyncedPickCount: Int? = null

    init {
        viewModelScope.launch {
            LeaguePlayersRepository.players(leagueId).filterNotNull().collect { players ->
                reduce {
                    copy(
                        players = players,
                        filteredPlayers = filterDraftPlayers(players, searchQuery, showAvailableOnly)
                    )
                }
            }
        }
    }

    override fun onIntent(intent: DraftIntent) {
        when (intent) {
            DraftIntent.Refresh -> refresh(force = false)

            is DraftIntent.SearchQueryChanged -> reduce {
                copy(
                    searchQuery = intent.query,
                    filteredPlayers = filterDraftPlayers(players, intent.query, showAvailableOnly)
                )
            }

            is DraftIntent.ShowAvailableOnlyChanged -> reduce {
                copy(
                    showAvailableOnly = intent.value,
                    filteredPlayers = filterDraftPlayers(players, searchQuery, intent.value)
                )
            }

            DraftIntent.StartDraft -> startDraft()

            is DraftIntent.DraftPlayer -> draftPlayer(intent.playerId)
        }
    }

    private fun refresh(force: Boolean) {
        if (refreshJob?.isActive == true) {
            if (!force) return
            refreshJob?.cancel()
        }
        refreshJob = viewModelScope.launch {
            try {
                val draft = RetrofitClient.nbaApiService.getDraftState(leagueId)
                if (playersSyncedPickCount != draft.picks.size) {
                    // Fetched after the draft state, so the list reflects at least these picks.
                    LeaguePlayersRepository.refresh(leagueId)
                    playersSyncedPickCount = draft.picks.size
                }
                // Publish the draft state only once the player list matches it, so a player
                // who was just taken never shows as draftable.
                val deadline = draft.pickMillisRemaining?.let { SystemClock.elapsedRealtime() + it }
                reduce { copy(draft = draft, pickDeadlineElapsedMillis = deadline, isLoading = false, loadError = null) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                reduce { copy(isLoading = false, loadError = "Failed to load draft: ${e.toUserMessage()}") }
            }
        }
    }

    private fun startDraft() {
        if (currentState.isSubmitting || currentState.draft?.canStart != true) return

        reduce { copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                val message = RetrofitClient.nbaApiService.startDraft(leagueId).string()
                reduce { copy(isSubmitting = false) }
                showInfo(message.ifBlank { "The draft has started." })
            } catch (e: Exception) {
                reduce { copy(isSubmitting = false) }
                showError("Couldn't start the draft: ${e.toUserMessage()}")
            }
            refresh(force = true)
        }
    }

    private fun draftPlayer(playerId: Long) {
        if (!currentState.canPick) return
        val playerName = currentState.players.find { it.id == playerId }?.fullName ?: "Player"

        reduce { copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                LeaguePlayersRepository.draftPlayer(leagueId, playerId)
                reduce { copy(isSubmitting = false) }
                showInfo("You drafted $playerName.")
            } catch (e: Exception) {
                reduce { copy(isSubmitting = false) }
                showError("Draft failed: ${e.toUserMessage()}")
            }
            // Refresh either way: on failure our view of the draft was probably stale.
            refresh(force = true)
        }
    }

    private fun showInfo(text: String) = sendEffect(DraftEffect.ShowMessage(UiMessage.Info(text)))

    private fun showError(text: String) = sendEffect(DraftEffect.ShowMessage(UiMessage.Error(text)))

}

class DraftViewModelFactory(private val leagueId: Long) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DraftViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DraftViewModel(leagueId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
