package com.example.nbafantasy.ui.leagues

import com.example.nbafantasy.Fixtures.league
import com.example.nbafantasy.data.models.DraftStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaguesStateTest {

    @Test
    fun leaguesWhereItsMyPickComeFirstOtherwiseOrderIsKept() {
        val state = LeaguesState(
            leagues = listOf(
                league(1),
                league(2, myTurn = true, status = DraftStatus.DRAFTING),
                league(3),
                league(4, joined = false)
            )
        )

        assertEquals(listOf(2L, 1L, 3L), state.myLeagues.map { it.id })
        assertEquals(listOf(4L), state.availableLeagues.map { it.id })
    }

    @Test
    fun createFormNeedsBothNamesAndTwoToThirtyTeams() {
        val valid = LeaguesState(createLeagueName = "Friends", createTeamName = "Ballers", createMaxTeams = "10")
        assertTrue(valid.isCreateFormValid)

        assertTrue(valid.copy(createMaxTeams = "2").isCreateFormValid)
        assertTrue(valid.copy(createMaxTeams = "30").isCreateFormValid)
        assertFalse(valid.copy(createMaxTeams = "1").isCreateFormValid)
        assertFalse(valid.copy(createMaxTeams = "31").isCreateFormValid)
        assertFalse(valid.copy(createMaxTeams = "ten").isCreateFormValid)
        assertFalse(valid.copy(createLeagueName = "   ").isCreateFormValid)
        assertFalse(valid.copy(createTeamName = "").isCreateFormValid)
    }

    @Test
    fun leaguesAreOpenToJoinOnlyBeforeTheDraftAndWithRoomLeft() {
        assertTrue(league(1, status = DraftStatus.PRE_DRAFT, currentTeams = 3, maxTeams = 4).isOpenToJoin)

        assertFalse(league(1, status = DraftStatus.PRE_DRAFT, currentTeams = 4, maxTeams = 4).isOpenToJoin)
        assertFalse(league(1, status = DraftStatus.DRAFTING, currentTeams = 2, maxTeams = 4).isOpenToJoin)
        assertFalse(league(1, status = DraftStatus.COMPLETED, currentTeams = 2, maxTeams = 4).isOpenToJoin)
        // No status from an older backend: treated as not started yet.
        assertTrue(league(1, status = null, currentTeams = 2, maxTeams = 4).isOpenToJoin)
    }
}
