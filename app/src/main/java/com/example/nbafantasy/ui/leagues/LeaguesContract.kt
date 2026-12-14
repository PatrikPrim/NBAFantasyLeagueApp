package com.example.nbafantasy.ui.leagues

import com.example.nbafantasy.data.models.League
import com.example.nbafantasy.ui.common.UiMessage

data class LeaguesState(
    val leagues: List<League> = emptyList(),
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    /** Error from creating/joining; shown inside the open dialog (a snackbar would be hidden behind it). */
    val dialogError: String? = null,
    val showCreateDialog: Boolean = false,
    val createLeagueName: String = "",
    val createMaxTeams: String = "10",
    val createTeamName: String = "",
    val leagueToJoin: League? = null,
    val joinTeamName: String = "",
    /** League id -> the user's pick deadline (elapsedRealtime), for leagues where it's their pick. */
    val pickDeadlines: Map<Long, Long> = emptyMap()
) {
    /** The user's leagues; any where it's their pick come first. */
    val myLeagues: List<League>
        get() = leagues.filter { it.joined }.sortedByDescending { it.myTurnToPick }

    val availableLeagues: List<League>
        get() = leagues.filter { !it.joined }

    val isCreateFormValid: Boolean
        get() {
            val maxTeams = createMaxTeams.toIntOrNull()
            return createLeagueName.isNotBlank() &&
                createTeamName.isNotBlank() &&
                maxTeams != null &&
                maxTeams in 2..30
        }
}

sealed interface LeaguesIntent {
    data object LoadLeagues : LeaguesIntent
    /** Quiet background refresh (no spinner, no error message) while the screen is visible. */
    data object PollLeagues : LeaguesIntent
    data class SelectLeague(val league: League) : LeaguesIntent
    data object OpenCreateDialog : LeaguesIntent
    data object DismissCreateDialog : LeaguesIntent
    data class CreateLeagueNameChanged(val value: String) : LeaguesIntent
    data class CreateMaxTeamsChanged(val value: String) : LeaguesIntent
    data class CreateTeamNameChanged(val value: String) : LeaguesIntent
    data object SubmitCreateLeague : LeaguesIntent
    data class OpenJoinDialog(val league: League) : LeaguesIntent
    data object DismissJoinDialog : LeaguesIntent
    data class JoinTeamNameChanged(val value: String) : LeaguesIntent
    data object SubmitJoinLeague : LeaguesIntent
    data object LogoutClicked : LeaguesIntent
}

sealed interface LeaguesEffect {
    data class ShowMessage(val message: UiMessage) : LeaguesEffect
    data class NavigateToLeague(val league: League) : LeaguesEffect
    data object NavigateToLogin : LeaguesEffect
}
