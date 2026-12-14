package com.example.nbafantasy.ui.player

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.nbafantasy.data.models.ActivePowerUp
import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.PlayerStats
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.ui.ComposeScreenTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStatsScreenTest : ComposeScreenTest() {

    private val lebron = PlayerStats(
        playerId = 2544,
        fullName = "LeBron James",
        gamesPlayed = 12,
        pointsPerGame = 24.25,
        reboundsPerGame = 7.5,
        assistsPerGame = 8.0,
        stealsPerGame = 1.2,
        blocksPerGame = 0.6,
        fantasyPointsPerGame = 51.3,
        fantasyTeamName = "My Team",
        myPlayer = true,
        role = LineupRole.STARTER,
        fantasyPointsEarned = 410.0,
        scoringStartDate = "2026-12-08"
    )

    private var backPressed = false

    private fun showStats(state: PlayerStatsState) = show {
        PlayerStatsContent(state = state, onIntent = { intents += it }, onBack = { backPressed = true })
    }

    @Test
    fun showsNameTeamFantasyPointsAndAverages() {
        showStats(PlayerStatsState(stats = lebron, isLoading = false))

        compose.onNodeWithText("LeBron James").assertExists()
        compose.onNodeWithText("Your team • Starter").assertExists()
        compose.onNodeWithText("410.0").assertExists()
        compose.onNodeWithText("Scored for My Team. League scoring began Dec 8.").assertExists()
        compose.onNodeWithText("12 games").assertExists()
        compose.onNodeWithText("24.3").assertExists() // one decimal, rounded
        compose.onNodeWithText("8.0").assertExists()
        compose.onNodeWithText("51.3 fantasy points per game", substring = true).assertExists()
        compose.onNodeWithText("No active power-ups.").assertExists()
    }

    @Test
    fun undraftedPlayerWithNoGames() {
        val freeAgent = PlayerStats(playerId = 1, fullName = "Free Agent")
        showStats(PlayerStatsState(stats = freeAgent, isLoading = false))

        compose.onNodeWithText("Undrafted in this league").assertExists()
        compose.onNodeWithText("—").assertExists()
        compose.onNodeWithText("Not on a team in this league.").assertExists()
        compose.onNodeWithText("No games played yet.").assertExists()
    }

    @Test
    fun powerUpThatDoesNotFitTheRoleIsFlagged() {
        val benched = lebron.copy(
            role = LineupRole.BENCH,
            activePowerUps = listOf(ActivePowerUp(PowerUpType.MVP, "2026-12-14", "2026-12-20"))
        )
        showStats(PlayerStatsState(stats = benched, isLoading = false))

        compose.onNodeWithText("★ MVP").assertExists()
        compose.onNodeWithText("Boosts games Dec 14 – Dec 20").assertExists()
        compose.onNodeWithText("Only boosts while in the starters.").assertExists()
    }

    @Test
    fun errorOffersRetryAndBackGoesBack() {
        showStats(PlayerStatsState(isLoading = false, error = "Couldn't load stats"))

        compose.onNodeWithText("Couldn't load stats").assertExists()
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf(PlayerStatsIntent.Load), intents)
        assertTrue(backPressed)
    }

    @Test
    fun headshotReplacesTheInitialsOnceItLoads() {
        showStats(PlayerStatsState(stats = lebron, isLoading = false))

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("LJ").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithContentDescription("LeBron James").assertExists()
    }
}
