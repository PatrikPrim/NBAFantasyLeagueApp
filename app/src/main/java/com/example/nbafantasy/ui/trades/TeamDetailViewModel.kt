package com.example.nbafantasy.ui.trades

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.network.toUserMessage
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.launch

class TeamDetailViewModel(
    private val leagueId: Long,
    private val teamId: Long
) : MviViewModel<TeamDetailState, TeamDetailIntent, TeamDetailEffect>(TeamDetailState()) {

    init {
        onIntent(TeamDetailIntent.Load)
    }

    override fun onIntent(intent: TeamDetailIntent) {
        when (intent) {
            TeamDetailIntent.Load -> load()
        }
    }

    private fun load() {
        reduce { copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val api = RetrofitClient.nbaApiService
                val team = api.getLeagueTeams(leagueId).find { it.id == teamId }
                val league = api.getLeagues().find { it.id == leagueId }
                val roster = api.getTeamRoster(leagueId, teamId)
                reduce {
                    copy(
                        team = team,
                        ownTeamId = league?.myTeamId,
                        draftStatus = league?.draftStatus,
                        roster = roster,
                        isLoading = false,
                        error = if (team == null) "Team not found." else null
                    )
                }
            } catch (e: Exception) {
                reduce { copy(isLoading = false, error = e.toUserMessage()) }
            }
        }
    }
}

class TeamDetailViewModelFactory(
    private val leagueId: Long,
    private val teamId: Long
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TeamDetailViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TeamDetailViewModel(leagueId, teamId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
