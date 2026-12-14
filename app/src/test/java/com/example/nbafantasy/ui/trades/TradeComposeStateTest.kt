package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.Fixtures.player
import com.example.nbafantasy.Fixtures.playerAsset
import com.example.nbafantasy.Fixtures.roster
import com.example.nbafantasy.Fixtures.rosterAssets
import com.example.nbafantasy.Fixtures.team
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.data.models.TradeAssetSide.OFFERED
import com.example.nbafantasy.data.models.TradeAssetSide.REQUESTED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TradeComposeStateTest {

    /** A loaded form: my team has [mine] players, theirs has [theirs] (ids 100+). */
    private fun form(mine: Int = 14, theirs: Int = 14) = TradeComposeState(
        ownTeam = team(1, "Mine", score = 50.0),
        receivingTeam = team(2, "Rivals", score = 30.0),
        ownPlayers = roster(mine),
        targetPlayers = rosterAssets(theirs),
        isLoading = false
    )

    // ------------------------------------------------------------------ summary

    @Test
    fun summaryListsPlayersPowerUpsAndPoints() {
        val state = form().copy(
            offeredPlayerIds = setOf(1L),
            offeredPowerUps = mapOf(PowerUpType.MVP to 2, PowerUpType.SIXTH_MAN to 0),
            offeredPoints = "15"
        )

        assertEquals(listOf("Player 1", "2× MVP", "15 pts"), state.summaryFor(OFFERED))
        assertEquals(emptyList<String>(), state.summaryFor(REQUESTED))
    }

    @Test
    fun zeroOrInvalidPointsAreLeftOutOfTheSummary() {
        assertEquals(emptyList<String>(), form().copy(offeredPoints = "0").summaryFor(OFFERED))
        assertEquals(emptyList<String>(), form().copy(offeredPoints = "abc").summaryFor(OFFERED))
    }

    @Test
    fun bothSidesNeedSomething() {
        val giveOnly = form().copy(offeredPlayerIds = setOf(1L))
        assertFalse(giveOnly.hasBothSides)
        assertFalse(giveOnly.canSubmit)

        val both = giveOnly.copy(requestedPowerUps = mapOf(PowerUpType.MVP to 1))
        assertTrue(both.hasBothSides)
        assertTrue(both.canSubmit)
    }

    @Test
    fun requestedPlayerOptionsSkipAssetsWithoutAPlayer() {
        val state = form().copy(targetPlayers = listOf(playerAsset(100), playerAsset(null)))

        assertEquals(listOf(100L), state.playerOptionsFor(REQUESTED).map { it.id })
    }

    // ------------------------------------------------------------------ roster limit

    @Test
    fun twoForOneIsFineWhenItFitsUnderFifteen() {
        // I have 14 and get 2 for 1: I end with 15, they go from 14 to 13.
        val state = form(mine = 14, theirs = 14).copy(
            offeredPlayerIds = setOf(1L),
            requestedPlayerIds = setOf(100L, 101L)
        )

        assertNull(state.blockingIssue)
        assertTrue(state.canSubmit)
    }

    @Test
    fun gettingMorePlayersThanIHaveRoomForIsBlocked() {
        val state = form(mine = 15, theirs = 14).copy(
            offeredPlayerIds = setOf(1L),
            requestedPlayerIds = setOf(100L, 101L)
        )

        assertEquals(
            "You'd end up with 16 players (max 15). Give more players or ask for fewer.",
            state.blockingIssue
        )
        assertFalse(state.canSubmit)
    }

    @Test
    fun overfillingTheOtherTeamIsBlockedAndNamesThem() {
        val state = form(mine = 14, theirs = 15).copy(
            offeredPlayerIds = setOf(1L, 2L),
            requestedPlayerIds = setOf(100L)
        )

        assertEquals(
            "Rivals would end up with 16 players (max 15). Ask for more players or offer fewer.",
            state.blockingIssue
        )
    }

    // ------------------------------------------------------------------ points

    @Test
    fun pointsCannotExceedEitherTeamsScore() {
        assertEquals("You only have 50 points to offer.", form().copy(offeredPoints = "51").blockingIssue)
        assertEquals("Rivals only has 30 points.", form().copy(requestedPoints = "31").blockingIssue)
        assertNull(form().copy(offeredPoints = "50", requestedPoints = "30").blockingIssue)
    }

    // ------------------------------------------------------------------ loading states

    @Test
    fun nothingIsBlockedOrSendableWhileLoading() {
        val loading = form(mine = 15).copy(
            isLoading = true,
            requestedPlayerIds = setOf(100L),
            offeredPowerUps = mapOf(PowerUpType.MVP to 1)
        )

        assertNull("No warnings until the rosters are in", loading.blockingIssue)
        assertFalse(loading.canSubmit)
    }

    @Test
    fun cannotSendTwiceOrAfterALoadError() {
        val valid = form().copy(offeredPlayerIds = setOf(1L), requestedPlayerIds = setOf(100L))
        assertTrue(valid.canSubmit)

        assertFalse(valid.copy(isSubmitting = true).canSubmit)
        assertFalse(valid.copy(loadError = "Network down").canSubmit)
    }

    @Test
    fun sideAccessorsPickTheRightTeam() {
        val state = form().copy(offeredPoints = "5", requestedPoints = "7")

        assertEquals("Mine", state.teamFor(OFFERED)?.name)
        assertEquals("Rivals", state.teamFor(REQUESTED)?.name)
        assertEquals("5", state.pointsFor(OFFERED))
        assertEquals("7", state.pointsFor(REQUESTED))
        assertEquals(listOf(1L, 2L), form(mine = 2).playerOptionsFor(OFFERED).map { it.id })
        assertEquals(player(1).fullName, form(mine = 1).playerOptionsFor(OFFERED).single().name)
    }
}
