package com.example.nbafantasy.ui.draft

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.nbafantasy.Fixtures.draft
import com.example.nbafantasy.Fixtures.player
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.ui.ComposeScreenTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DraftScreenTest : ComposeScreenTest() {

    private val players = listOf(
        player(1, "LeBron James"),
        player(2, "Stephen Curry", drafted = true).copy(draftedByTeamName = "Splash Bros")
    )

    private fun showDraft(state: DraftState) = show {
        DraftContent(state = state, onIntent = { intents += it })
    }

    private fun drafting(myTurn: Boolean) = DraftState(
        draft = draft(DraftStatus.DRAFTING, myTurn = myTurn).copy(onTheClockTeamName = "Rivals"),
        players = players,
        filteredPlayers = players,
        showAvailableOnly = false,
        isLoading = false
    )

    @Test
    fun onMyTurnICanDraftAvailablePlayers() {
        showDraft(drafting(myTurn = true))

        compose.onNodeWithText("Round 1 of 14 • Pick 1 of 28").assertExists()
        compose.onNodeWithText("You're on the clock! Pick a player below.").assertExists()
        compose.onNodeWithText("Drafted by Splash Bros").assertExists()
        compose.onNodeWithText("Drafted").assertIsNotEnabled()

        compose.onNodeWithText("Draft").assertIsEnabled().performClick()

        assertEquals(listOf(DraftIntent.DraftPlayer(1)), intents)
    }

    @Test
    fun whenSomeoneElseIsPickingDraftButtonsAreDisabled() {
        showDraft(drafting(myTurn = false))

        compose.onNodeWithText("On the clock: Rivals").assertExists()
        compose.onNodeWithText("Draft").assertIsNotEnabled()
    }

    @Test
    fun searchAndAvailableOnlyFilterSendIntents() {
        showDraft(drafting(myTurn = true).copy(showAvailableOnly = true))

        compose.onNodeWithText("Search players").performTextInput("curry")
        compose.onNodeWithText("Available players only").performClick()

        assertEquals(
            listOf(DraftIntent.SearchQueryChanged("curry"), DraftIntent.ShowAvailableOnlyChanged(false)),
            intents
        )
    }

    @Test
    fun creatorCanStartOnceEnoughTeamsHaveJoined() {
        val preDraft = draft(DraftStatus.PRE_DRAFT).copy(creator = true, canStart = false)
        showDraft(DraftState(draft = preDraft, isLoading = false))

        compose.onNodeWithText("Draft not started").assertExists()
        compose.onNodeWithText("Each pick has a 5-minute limit", substring = true).assertExists()
        compose.onNodeWithText("Start Draft").assertIsNotEnabled()
        compose.onNodeWithText("At least 2 teams must join before you can start the draft.").assertExists()
    }

    @Test
    fun startDraftButtonSendsTheIntent() {
        val ready = draft(DraftStatus.PRE_DRAFT).copy(creator = true, canStart = true)
        showDraft(DraftState(draft = ready, isLoading = false))

        compose.onNodeWithText("Once started, no more teams can join this league.").assertExists()
        compose.onNodeWithText("Start Draft").performClick()

        assertEquals(listOf(DraftIntent.StartDraft), intents)
    }

    @Test
    fun otherManagersWaitForTheCreator() {
        showDraft(DraftState(draft = draft(DraftStatus.PRE_DRAFT), isLoading = false))

        compose.onNodeWithText("Waiting for the league creator to start the draft.").assertExists()
        compose.onNodeWithText("Start Draft").assertDoesNotExist()
    }

    @Test
    fun completedDraftHasNoDraftButtons() {
        val done = draft(DraftStatus.COMPLETED).copy(scoringStartDate = "2026-12-08")
        showDraft(DraftState(draft = done, players = players, filteredPlayers = players, isLoading = false))

        compose.onNodeWithText("Draft complete").assertExists()
        compose.onNodeWithText("Players score for games from 2026-12-08 onward.").assertExists()
        compose.onNodeWithText("Draft").assertDoesNotExist()
        compose.onNodeWithText("Available players only").assertExists()
    }

    @Test
    fun loadErrorIsShownAboveTheList() {
        showDraft(DraftState(loadError = "Couldn't load the draft", isLoading = false))

        compose.onNodeWithText("Couldn't load the draft").assertExists()
    }
}
