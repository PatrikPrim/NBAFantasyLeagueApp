package com.example.nbafantasy.ui.standings

import com.example.nbafantasy.data.models.StandingEntry

data class StandingsState(
    val standings: List<StandingEntry> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

sealed interface StandingsIntent {
    data object LoadStandings : StandingsIntent
    data object Retry : StandingsIntent
}

sealed interface StandingsEffect
