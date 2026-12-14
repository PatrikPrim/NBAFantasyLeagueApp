package com.example.nbafantasy.ui.standings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.launch

class StandingsViewModel(
    private val leagueId: Long
) : MviViewModel<StandingsState, StandingsIntent, StandingsEffect>(StandingsState()) {

    init {
        onIntent(StandingsIntent.LoadStandings)
    }

    override fun onIntent(intent: StandingsIntent) {
        when (intent) {
            StandingsIntent.LoadStandings,
            StandingsIntent.Retry -> fetchStandings()
        }
    }

    private fun fetchStandings() {
        reduce { copy(isLoading = true, error = null) }

        viewModelScope.launch {
            try {
                val standingsList = RetrofitClient.nbaApiService.getLeagueStandings(leagueId)
                reduce { copy(standings = standingsList, isLoading = false) }
            } catch (e: Exception) {
                reduce {
                    copy(
                        error = "Failed to load standings: ${e.message}",
                        isLoading = false
                    )
                }
            }
        }
    }
}

class StandingsViewModelFactory(private val leagueId: Long) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StandingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return StandingsViewModel(leagueId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}