package com.example.nbafantasy.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.network.toUserMessage
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.launch

class PlayerStatsViewModel(
    private val leagueId: Long,
    private val playerId: Long
) : MviViewModel<PlayerStatsState, PlayerStatsIntent, PlayerStatsEffect>(PlayerStatsState()) {

    init {
        onIntent(PlayerStatsIntent.Load)
    }

    override fun onIntent(intent: PlayerStatsIntent) {
        when (intent) {
            PlayerStatsIntent.Load -> load()
        }
    }

    private fun load() {
        reduce { copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val stats = RetrofitClient.nbaApiService.getPlayerStats(leagueId, playerId)
                reduce { copy(stats = stats, isLoading = false) }
            } catch (e: Exception) {
                reduce { copy(isLoading = false, error = e.toUserMessage()) }
            }
        }
    }
}

class PlayerStatsViewModelFactory(
    private val leagueId: Long,
    private val playerId: Long
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PlayerStatsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PlayerStatsViewModel(leagueId, playerId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
