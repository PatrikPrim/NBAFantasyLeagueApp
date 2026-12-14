package com.example.nbafantasy.ui.leagues

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.nbafantasy.Fixtures.league
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.ui.ComposeScreenTest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaguesScreenTest : ComposeScreenTest() {

    private fun showLeagues(state: LeaguesState) = show {
        LeaguesContent(state = state, onIntent = { intents += it })
    }

    @Test
    fun myLeaguesShowMyTeamAndHighlightWhenItsMyPick() {
        val drafting = league(2, myTurn = true, status = DraftStatus.DRAFTING)
        showLeagues(LeaguesState(leagues = listOf(league(1), drafting)))

        compose.onNodeWithText("Your pick").assertExists()
        compose.onAllNodesWithText("Open").assertCountEquals(2)

        compose.onNodeWithText("League 2").performClick()

        assertEquals(listOf(LeaguesIntent.SelectLeague(drafting)), intents)
    }

    @Test
    fun availableLeaguesCanOnlyBeJoinedBeforeTheDraftWithRoomLeft() {
        val open = league(3, joined = false, currentTeams = 2, maxTeams = 4)
        showLeagues(
            LeaguesState(
                leagues = listOf(
                    open,
                    league(4, joined = false, currentTeams = 4, maxTeams = 4),
                    league(5, joined = false, status = DraftStatus.DRAFTING)
                )
            )
        )

        compose.onNodeWithText("Full").assertIsNotEnabled()
        compose.onNodeWithText("Closed").assertIsNotEnabled()
        compose.onNodeWithText("Join").assertIsEnabled().performClick()

        assertEquals(listOf(LeaguesIntent.OpenJoinDialog(open)), intents)
    }

    @Test
    fun emptyListsExplainWhatToDo() {
        showLeagues(LeaguesState())

        compose.onNodeWithText(
            "You haven't joined any leagues yet. Create one with + or join an available league below."
        ).assertExists()
        compose.onNodeWithText("No other leagues available to join right now.").assertExists()
    }

    @Test
    fun toolbarAndPlusButtonSendTheirIntents() {
        showLeagues(LeaguesState())

        compose.onNodeWithContentDescription("Refresh leagues").performClick()
        compose.onNodeWithContentDescription("Create League").performClick()
        compose.onNodeWithContentDescription("Log out").performClick()

        assertEquals(
            listOf(LeaguesIntent.LoadLeagues, LeaguesIntent.OpenCreateDialog, LeaguesIntent.LogoutClicked),
            intents
        )
    }

    @Test
    fun createLeagueFormSendsEachFieldAndShowsServerErrors() {
        // Fields are controlled by state, so feed typing back in like the view model does.
        var state by mutableStateOf(LeaguesState(dialogError = "League name already taken"))
        show {
            CreateLeagueForm(state = state, onIntent = { intent ->
                intents += intent
                when (intent) {
                    is LeaguesIntent.CreateLeagueNameChanged -> state = state.copy(createLeagueName = intent.value)
                    is LeaguesIntent.CreateTeamNameChanged -> state = state.copy(createTeamName = intent.value)
                    else -> {}
                }
            })
        }

        compose.onNodeWithText("League name already taken").assertExists()
        compose.onNodeWithText("League Name").performTextInput("Friends")
        compose.onNodeWithText("Your Team Name").performTextInput("Ballers")

        assertEquals(
            listOf(LeaguesIntent.CreateLeagueNameChanged("Friends"), LeaguesIntent.CreateTeamNameChanged("Ballers")),
            intents
        )
        assertTrue("Valid form enables the Create button", state.copy(createMaxTeams = "10").isCreateFormValid)
    }

    @Test
    fun joinLeagueFormShowsTheTeamCountAndSendsTheName() {
        val target = league(3, joined = false, currentTeams = 2, maxTeams = 4)
        show { JoinLeagueForm(league = target, teamName = "", error = null, onIntent = { intents += it }) }

        compose.onNodeWithText("Create your team to join this league (2/4 teams).").assertExists()
        compose.onNodeWithText("Your Team Name").performTextInput("Ballers")

        assertEquals(listOf(LeaguesIntent.JoinTeamNameChanged("Ballers")), intents)
    }
}
