package com.example.nbafantasy.ui.team

import com.example.nbafantasy.Fixtures.player
import com.example.nbafantasy.Fixtures.roster
import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.PowerUpType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamStateTest {

    /** 3 starters (ids 1-3), a full bench (ids 10-14) and 2 reserves (ids 20-21). */
    private val state = TeamState(
        roster = roster(3, firstId = 1, role = LineupRole.STARTER) +
            roster(5, firstId = 10, role = LineupRole.BENCH) +
            roster(2, firstId = 20, role = LineupRole.RESERVE),
        isLoading = false
    )

    @Test
    fun playersAreGroupedByRole() {
        assertEquals(listOf(1L, 2L, 3L), state.playersIn(LineupRole.STARTER).map { it.id })
        assertEquals(5, state.playersIn(LineupRole.BENCH).size)
        assertEquals(listOf(20L, 21L), state.playersIn(LineupRole.RESERVE).map { it.id })
    }

    @Test
    fun startersAndBenchFillAtFiveButReservesNever() {
        assertFalse(state.isFull(LineupRole.STARTER))
        assertTrue(state.isFull(LineupRole.BENCH))
        assertFalse(state.isFull(LineupRole.RESERVE))

        val twelveReserves = TeamState(roster = roster(12, role = LineupRole.RESERVE))
        assertFalse(twelveReserves.isFull(LineupRole.RESERVE))
    }

    @Test
    fun aRosteredPlayerWithoutARoleCountsAsBench() {
        val unknown = player(99, role = null, mine = true)

        assertEquals(LineupRole.BENCH, unknown.lineupRole)
        assertTrue(TeamState(roster = listOf(unknown)).playersIn(LineupRole.BENCH).contains(unknown))
    }

    @Test
    fun pendingMoveAndPowerUpTargetResolveToPlayers() {
        assertNull(state.movingPlayer)
        val moving = state.copy(pendingMove = PendingMove(playerId = 20, target = LineupRole.BENCH))
        assertEquals(20L, moving.movingPlayer?.id)

        assertEquals(10L, state.copy(powerUpTargetId = 10).powerUpTarget?.id)
        assertNull("A player who left the roster closes the sheet", state.copy(powerUpTargetId = 999).powerUpTarget)
    }

    @Test
    fun powerUpsLeftAddsUpTheInventory() {
        assertEquals(0, state.powerUpsLeft)
        assertEquals(5, state.copy(powerUpInventory = mapOf(PowerUpType.MVP to 3, PowerUpType.SIXTH_MAN to 2)).powerUpsLeft)
    }

    @Test
    fun openRosterSpotNoteOnlyWhenThereIsRoom() {
        assertEquals("", openRosterSpotsNote(0))
        assertEquals(" 1 open roster spot (15 max) for uneven trades.", openRosterSpotsNote(14))
        assertEquals(" 2 open roster spots (15 max) for uneven trades.", openRosterSpotsNote(13))
        assertEquals("", openRosterSpotsNote(15))
    }
}
