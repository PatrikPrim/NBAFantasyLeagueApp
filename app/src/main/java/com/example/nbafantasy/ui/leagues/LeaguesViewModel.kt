package com.example.nbafantasy.ui.leagues

import com.example.nbafantasy.ui.common.pickDeadlineFrom
import com.example.nbafantasy.data.models.League
import androidx.lifecycle.viewModelScope
import com.example.nbafantasy.network.NbaApiService
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.ui.common.UiMessage
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException

class LeaguesViewModel : MviViewModel<LeaguesState, LeaguesIntent, LeaguesEffect>(LeaguesState()) {

    init {
        onIntent(LeaguesIntent.LoadLeagues)
    }

    override fun onIntent(intent: LeaguesIntent) {
        when (intent) {
            LeaguesIntent.LoadLeagues -> fetchLeagues()

            LeaguesIntent.PollLeagues -> pollLeagues()

            is LeaguesIntent.SelectLeague -> sendEffect(LeaguesEffect.NavigateToLeague(intent.league))

            LeaguesIntent.OpenCreateDialog -> reduce {
                copy(
                    showCreateDialog = true,
                    dialogError = null,
                    createLeagueName = "",
                    createMaxTeams = "10",
                    createTeamName = ""
                )
            }

            LeaguesIntent.DismissCreateDialog -> if (!currentState.isSubmitting) {
                reduce { copy(showCreateDialog = false) }
            }

            is LeaguesIntent.CreateLeagueNameChanged -> reduce {
                copy(createLeagueName = intent.value)
            }

            is LeaguesIntent.CreateMaxTeamsChanged -> reduce {
                copy(createMaxTeams = intent.value.filter { it.isDigit() })
            }

            is LeaguesIntent.CreateTeamNameChanged -> reduce {
                copy(createTeamName = intent.value)
            }

            LeaguesIntent.SubmitCreateLeague -> createLeague()

            is LeaguesIntent.OpenJoinDialog -> reduce {
                copy(leagueToJoin = intent.league, joinTeamName = "", dialogError = null)
            }

            LeaguesIntent.DismissJoinDialog -> if (!currentState.isSubmitting) {
                reduce { copy(leagueToJoin = null) }
            }

            is LeaguesIntent.JoinTeamNameChanged -> reduce {
                copy(joinTeamName = intent.value)
            }

            LeaguesIntent.SubmitJoinLeague -> joinLeague()

            LeaguesIntent.LogoutClicked -> sendEffect(LeaguesEffect.NavigateToLogin)
        }
    }

    private fun fetchLeagues() {
        reduce { copy(isLoading = true) }
        viewModelScope.launch {
            try {
                val leagues = RetrofitClient.nbaApiService.getLeagues()
                reduce { copy(leagues = leagues, pickDeadlines = deadlinesOf(leagues), isLoading = false) }
            } catch (e: Exception) {
                reduce { copy(isLoading = false) }
                sendEffect(LeaguesEffect.ShowMessage(UiMessage.Error("Failed to load leagues: ${extractErrorMessage(e)}")))
            }
        }
    }

    private fun pollLeagues() {
        if (currentState.isLoading) return
        viewModelScope.launch {
            val leagues = runCatching { RetrofitClient.nbaApiService.getLeagues() }.getOrNull() ?: return@launch
            reduce { copy(leagues = leagues, pickDeadlines = deadlinesOf(leagues)) }
        }
    }

    private fun deadlinesOf(leagues: List<League>): Map<Long, Long> =
        leagues.filter { it.myTurnToPick }
            .mapNotNull { league -> pickDeadlineFrom(league.pickMillisRemaining)?.let { league.id to it } }
            .toMap()

    private fun createLeague() {
        val state = currentState
        val maxTeams = state.createMaxTeams.toIntOrNull() ?: return
        if (!state.isCreateFormValid) return

        reduce { copy(isSubmitting = true, dialogError = null) }
        viewModelScope.launch {
            try {
                val created = RetrofitClient.nbaApiService.createLeague(
                    NbaApiService.CreateLeagueRequest(
                        name = state.createLeagueName.trim(),
                        maxTeams = maxTeams,
                        teamName = state.createTeamName.trim()
                    )
                )
                val updatedList = RetrofitClient.nbaApiService.getLeagues()
                reduce {
                    copy(
                        leagues = updatedList,
                        isSubmitting = false,
                        showCreateDialog = false
                    )
                }
                sendEffect(LeaguesEffect.NavigateToLeague(created))
            } catch (e: Exception) {
                reduce {
                    copy(
                        isSubmitting = false,
                        dialogError = "Failed to create league: ${extractErrorMessage(e)}"
                    )
                }
            }
        }
    }

    private fun joinLeague() {
        val targetLeague = currentState.leagueToJoin ?: return
        val teamName = currentState.joinTeamName.trim()
        if (teamName.isBlank()) return

        reduce { copy(isSubmitting = true, dialogError = null) }
        viewModelScope.launch {
            try {
                RetrofitClient.nbaApiService.joinLeague(
                    NbaApiService.JoinLeagueRequest(
                        leagueId = targetLeague.id,
                        teamName = teamName
                    )
                )
                val updatedList = RetrofitClient.nbaApiService.getLeagues()
                val joinedLeague = updatedList.find { it.id == targetLeague.id } ?: targetLeague
                reduce {
                    copy(
                        leagues = updatedList,
                        isSubmitting = false,
                        leagueToJoin = null
                    )
                }
                sendEffect(LeaguesEffect.ShowMessage(UiMessage.Info("You joined ${joinedLeague.name} as $teamName.")))
                sendEffect(LeaguesEffect.NavigateToLeague(joinedLeague))
            } catch (e: Exception) {
                reduce {
                    copy(
                        isSubmitting = false,
                        dialogError = "Failed to join league: ${extractErrorMessage(e)}"
                    )
                }
            }
        }
    }

    private fun extractErrorMessage(e: Exception): String {
        if (e is HttpException) {
            val body = e.response()?.errorBody()?.string()
            if (!body.isNullOrBlank()) return body
        }
        return e.message ?: "Unknown error"
    }
}
