package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.network.NbaApiService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.network.toUserMessage
import com.example.nbafantasy.ui.common.UiMessage
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.launch

/**
 * Loading is triggered by the screen (not in init) so the list refreshes every time
 * the Trades tab is shown, e.g. after sending an offer from the compose screen.
 */
class TradesViewModel(
    private val leagueId: Long
) : MviViewModel<TradesState, TradesIntent, TradesEffect>(TradesState()) {

    override fun onIntent(intent: TradesIntent) {
        when (intent) {
            TradesIntent.LoadTrades -> loadTrades()
            is TradesIntent.AcceptTrade -> respond(intent.tradeId, accept = true)
            is TradesIntent.DeclineTrade -> respond(intent.tradeId, accept = false)
            is TradesIntent.RequestWithdraw -> reduce { copy(confirmWithdrawTradeId = intent.tradeId) }
            TradesIntent.DismissWithdraw -> reduce { copy(confirmWithdrawTradeId = null) }
            TradesIntent.ConfirmWithdraw -> withdraw()
            TradesIntent.OpenTeamPicker -> openTeamPicker()
            TradesIntent.DismissTeamPicker -> reduce { copy(showTeamPicker = false) }
        }
    }

    private fun loadTrades() {
        reduce { copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            try {
                val api = RetrofitClient.nbaApiService
                val league = api.getLeagues().find { it.id == leagueId }
                val trades = api.getTrades(leagueId)
                reduce {
                    copy(
                        trades = trades,
                        myTeamId = league?.myTeamId,
                        draftStatus = league?.draftStatus,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                reduce { copy(isLoading = false, loadError = e.toUserMessage()) }
            }
        }
    }

    private fun openTeamPicker() {
        reduce { copy(showTeamPicker = true) }
        if (currentState.teams.isNotEmpty() || currentState.isLoadingTeams) return

        // Loaded on demand: the teams endpoint computes every team's score.
        reduce { copy(isLoadingTeams = true) }
        viewModelScope.launch {
            try {
                val teams = RetrofitClient.nbaApiService.getLeagueTeams(leagueId)
                reduce { copy(teams = teams, isLoadingTeams = false) }
            } catch (e: Exception) {
                reduce { copy(isLoadingTeams = false, showTeamPicker = false) }
                sendEffect(TradesEffect.ShowMessage(UiMessage.Error("Couldn't load teams: ${e.toUserMessage()}")))
            }
        }
    }

    private fun respond(tradeId: Long, accept: Boolean) {
        runTradeAction(
            tradeId,
            successMessage = if (accept) "Trade accepted. Rosters have been updated." else "Trade declined."
        ) { api ->
            if (accept) api.acceptTrade(leagueId, tradeId) else api.declineTrade(leagueId, tradeId)
        }
    }

    private fun withdraw() {
        val tradeId = currentState.confirmWithdrawTradeId ?: return
        reduce { copy(confirmWithdrawTradeId = null) }
        runTradeAction(tradeId, successMessage = "Trade offer withdrawn.") { api ->
            api.withdrawTrade(leagueId, tradeId)
        }
    }

    /**
     * Runs an accept/decline/withdraw call, then reloads the list. The list is reloaded on failure
     * too: the usual cause is that the offer changed meanwhile (answered, withdrawn or expired).
     */
    private fun runTradeAction(
        tradeId: Long,
        successMessage: String,
        action: suspend (NbaApiService) -> Unit
    ) {
        if (currentState.pendingTradeId != null) return

        reduce { copy(pendingTradeId = tradeId) }
        viewModelScope.launch {
            val api = RetrofitClient.nbaApiService
            val message = try {
                action(api)
                UiMessage.Info(successMessage)
            } catch (e: Exception) {
                UiMessage.Error(e.toUserMessage())
            }
            val trades = runCatching { api.getTrades(leagueId) }.getOrNull()
            reduce { copy(trades = trades ?: this.trades, pendingTradeId = null) }
            sendEffect(TradesEffect.ShowMessage(message))
        }
    }
}

class TradesViewModelFactory(private val leagueId: Long) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TradesViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TradesViewModel(leagueId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
