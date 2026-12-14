package com.example.nbafantasy.ui.team

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.nbafantasy.Fixtures.player
import com.example.nbafantasy.Fixtures.roster
import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.ui.ComposeScreenTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TeamScreenTest : ComposeScreenTest() {

    /** 3 starters (ids 1-3), a full bench (ids 10-14) and 2 reserves (ids 20-21): 10 players. */
    private val state = TeamState(
        roster = roster(3, firstId = 1, role = LineupRole.STARTER) +
            roster(5, firstId = 10, role = LineupRole.BENCH) +
            roster(2, firstId = 20, role = LineupRole.RESERVE),
        isLoading = false
    )

    private val openedPlayers = mutableListOf<Long>()

    private fun showTeam(state: TeamState) = show {
        TeamContent(state = state, onIntent = { intents += it }, onPlayerSelected = { openedPlayers += it })
    }

    @Test
    fun showsEachGroupWithItsCountAndOpenSpots() {
        showTeam(state)

        compose.onNodeWithText("Starters").assertExists()
        compose.onNodeWithText("3/5", substring = true).assertExists()
        compose.onNodeWithText("5/5", substring = true).assertExists()
        compose.onNodeWithText("Reserves").assertExists()
        compose.onAllNodesWithText("Open starter spot").assertCountEquals(2)
        compose.onAllNodesWithText("Open bench spot").assertCountEquals(0)
        compose.onNodeWithText("5 open roster spots (15 max) for uneven trades.", substring = true).assertExists()
    }

    @Test
    fun tappingAPlayerOpensTheirStats() {
        showTeam(state)

        compose.onNodeWithText("Player 20").performClick()

        assertEquals(listOf(20L), openedPlayers)
    }

    @Test
    fun moveMenuOffersTheOtherGroupsAndWarnsWhenOneIsFull() {
        showTeam(state)

        // Rows are in order starters, bench, reserves: index 8 is the first reserve (player 20).
        compose.onAllNodesWithText("Move")[8].performClick()

        compose.onNodeWithText("To Starters").assertExists()
        compose.onNodeWithText("Full, pick someone to swap with").assertExists()
        compose.onNodeWithText("To Bench").performClick()

        assertEquals(listOf(TeamIntent.MovePlayer(20, LineupRole.BENCH)), intents)
    }

    @Test
    fun pendingSwapOffersSwapOnlyOnPlayersInTheFullGroup() {
        showTeam(state.copy(pendingMove = PendingMove(playerId = 20, target = LineupRole.BENCH)))

        compose.onNodeWithText("The bench is full. Tap Swap on the player Player 20 should replace.").assertExists()
        compose.onAllNodesWithText("Swap").assertCountEquals(5)
        compose.onAllNodesWithText("Move").assertCountEquals(0)

        compose.onAllNodesWithText("Swap")[0].performClick()
        compose.onAllNodesWithText("Cancel")[0].performClick()

        assertEquals(listOf(TeamIntent.SwapWith(10), TeamIntent.CancelMove), intents)
    }

    @Test
    fun lineupActionsAreDisabledWhileAChangeIsBeingSaved() {
        showTeam(state.copy(isSubmitting = true))

        compose.onAllNodesWithText("Move")[0].assertIsNotEnabled()
        compose.onNodeWithContentDescription("Power-ups for Player 1").assertIsNotEnabled()
    }

    @Test
    fun starOpensThePowerUpSheetAndShowsHowManyAreLeft() {
        showTeam(state.copy(powerUpInventory = mapOf(PowerUpType.MVP to 2, PowerUpType.SIXTH_MAN to 1)))

        compose.onNodeWithText("(3 left)", substring = true).assertExists()
        compose.onNodeWithContentDescription("Power-ups for Player 10").assertIsEnabled().performClick()

        assertEquals(listOf(TeamIntent.OpenPowerUps(10)), intents)
    }

    @Test
    fun emptyRosterExplainsThatTheDraftFillsIt() {
        showTeam(TeamState(isLoading = false))

        compose.onNodeWithText("No players yet. Your roster fills up during the draft.").assertExists()
        compose.onNodeWithText("Starters").assertDoesNotExist()
    }

    @Test
    fun powerUpSheetWarnsAboutRoleAndOnlyOffersOnesInStock() {
        val reserve = player(20, role = LineupRole.RESERVE, mine = true)
        val applied = mutableListOf<PowerUpType>()
        show {
            PowerUpSheet(
                player = reserve,
                inventory = mapOf(PowerUpType.SHOOTING_BOOST to 1),
                enabled = true,
                onApply = { applied += it },
                onDismiss = {}
            )
        }

        compose.onNodeWithText("Reserves don't score, so a power-up only helps once this player is moved up.").assertExists()
        compose.onNodeWithText("Only boosts starters.").assertExists()
        compose.onNodeWithText("Only boosts bench players.").assertExists()

        compose.onNodeWithText("Assist Boost").performClick() // none left: ignored
        compose.onNodeWithText("Shooting Boost").performClick()

        assertEquals(listOf(PowerUpType.SHOOTING_BOOST), applied)
    }
}
