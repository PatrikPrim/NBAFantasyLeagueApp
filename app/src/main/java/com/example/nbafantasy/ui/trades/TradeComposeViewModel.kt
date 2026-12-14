package com.example.nbafantasy.ui.trades

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.data.models.TradeAssetSide
import com.example.nbafantasy.data.models.TradeAssetType
import com.example.nbafantasy.data.repository.LeaguePlayersRepository
import com.example.nbafantasy.network.NbaApiService
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.network.toUserMessage
import com.example.nbafantasy.ui.common.UiMessage
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.launch

class TradeComposeViewModel(
    private val leagueId: Long,
    private val receivingTeamId: Long
) : MviViewModel<TradeComposeState, TradeComposeIntent, TradeComposeEffect>(TradeComposeState()) {

    init {
        onIntent(TradeComposeIntent.Load)
    }

    override fun onIntent(intent: TradeComposeIntent) {
        when (intent) {
            TradeComposeIntent.Load -> load()
            is TradeComposeIntent.SideSelected -> reduce { copy(selectedSide = intent.side) }
            is TradeComposeIntent.PlayerToggled -> togglePlayer(intent)
            is TradeComposeIntent.PowerUpQuantityChanged -> changePowerUpQuantity(intent)
            is TradeComposeIntent.PointsChanged -> changePoints(intent)
            TradeComposeIntent.Submit -> submit()
        }
    }

    private fun load() {
        reduce { copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            try {
                val api = RetrofitClient.nbaApiService
                val teams = api.getLeagueTeams(leagueId)
                val myTeamId = api.getLeagues().find { it.id == leagueId }?.myTeamId
                val ownTeam = teams.find { it.id == myTeamId }
                val receivingTeam = teams.find { it.id == receivingTeamId }
                val ownPlayers = LeaguePlayersRepository.refresh(leagueId).filter { it.myRosterPlayer }
                val targetPlayers = api.getTeamRoster(leagueId, receivingTeamId)
                reduce {
                    copy(
                        ownTeam = ownTeam,
                        receivingTeam = receivingTeam,
                        ownPlayers = ownPlayers,
                        targetPlayers = targetPlayers,
                        isLoading = false,
                        loadError = if (ownTeam == null || receivingTeam == null) {
                            "Unable to load both teams."
                        } else null
                    )
                }
            } catch (e: Exception) {
                reduce { copy(isLoading = false, loadError = e.toUserMessage()) }
            }
        }
    }

    private fun togglePlayer(intent: TradeComposeIntent.PlayerToggled) {
        val current = currentState.playerIdsFor(intent.side)
        val updated = if (intent.selected) current + intent.playerId else current - intent.playerId
        reduce {
            if (intent.side == TradeAssetSide.OFFERED) copy(offeredPlayerIds = updated)
            else copy(requestedPlayerIds = updated)
        }
    }

    private fun changePowerUpQuantity(intent: TradeComposeIntent.PowerUpQuantityChanged) {
        val available = currentState.teamFor(intent.side)?.powerUps
            ?.find { it.type == intent.type }?.remaining ?: 0
        val current = currentState.powerUpsFor(intent.side)
        val newCount = ((current[intent.type] ?: 0) + intent.delta).coerceIn(0, available)
        val updated = if (newCount == 0) current - intent.type else current + (intent.type to newCount)
        reduce {
            if (intent.side == TradeAssetSide.OFFERED) copy(offeredPowerUps = updated)
            else copy(requestedPowerUps = updated)
        }
    }

    private fun changePoints(intent: TradeComposeIntent.PointsChanged) {
        val digits = intent.value.filter(Char::isDigit)
        reduce {
            if (intent.side == TradeAssetSide.OFFERED) copy(offeredPoints = digits)
            else copy(requestedPoints = digits)
        }
    }

    private fun submit() {
        val state = currentState
        // The screen disables Send and explains why; this guards against stray taps.
        if (!state.canSubmit) return

        val offered = buildAssetRequests(state, TradeAssetSide.OFFERED)
        val requested = buildAssetRequests(state, TradeAssetSide.REQUESTED)

        reduce { copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                RetrofitClient.nbaApiService.createTrade(
                    leagueId,
                    NbaApiService.CreateTradeRequest(receivingTeamId, offered, requested)
                )
                reduce { copy(isSubmitting = false) }
                val teamName = state.receivingTeam?.name ?: "the other team"
                sendEffect(TradeComposeEffect.ShowMessage(UiMessage.Info("Trade offer sent to $teamName.")))
                sendEffect(TradeComposeEffect.TradeSent)
            } catch (e: Exception) {
                reduce { copy(isSubmitting = false) }
                showError(e.toUserMessage())
            }
        }
    }

    private fun showError(text: String) =
        sendEffect(TradeComposeEffect.ShowMessage(UiMessage.Error(text)))

    private fun buildAssetRequests(
        state: TradeComposeState,
        side: TradeAssetSide
    ): List<NbaApiService.TradeAssetRequest> = buildList {
        state.playerIdsFor(side).forEach { id ->
            add(NbaApiService.TradeAssetRequest(TradeAssetType.PLAYER, playerId = id))
        }
        val powerUps = state.powerUpsFor(side)
        PowerUpType.entries.forEach { type ->
            val count = powerUps[type] ?: 0
            if (count > 0) {
                add(
                    NbaApiService.TradeAssetRequest(
                        type = TradeAssetType.POWER_UP,
                        powerUpType = type,
                        quantity = count.toDouble()
                    )
                )
            }
        }
        state.pointsFor(side).toDoubleOrNull()?.takeIf { it > 0 }?.let {
            add(NbaApiService.TradeAssetRequest(TradeAssetType.POINTS, quantity = it))
        }
    }
}

class TradeComposeViewModelFactory(
    private val leagueId: Long,
    private val receivingTeamId: Long
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TradeComposeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TradeComposeViewModel(leagueId, receivingTeamId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
