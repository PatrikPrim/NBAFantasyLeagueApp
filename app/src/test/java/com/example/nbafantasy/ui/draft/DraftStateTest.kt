package com.example.nbafantasy.ui.draft

import com.example.nbafantasy.Fixtures.draft
import com.example.nbafantasy.Fixtures.player
import com.example.nbafantasy.data.models.DraftStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftStateTest {

    @Test
    fun canPickOnlyOnYourTurnDuringTheDraftAndNotWhileSubmitting() {
        assertTrue(DraftState(draft = draft(DraftStatus.DRAFTING, myTurn = true)).canPick)

        assertFalse(DraftState(draft = draft(DraftStatus.DRAFTING, myTurn = false)).canPick)
        assertFalse(DraftState(draft = draft(DraftStatus.DRAFTING, myTurn = true), isSubmitting = true).canPick)
        assertFalse(DraftState(draft = draft(DraftStatus.PRE_DRAFT, myTurn = true)).canPick)
        assertFalse(DraftState(draft = null).canPick)
    }

    @Test
    fun pollingStopsOnceTheDraftIsComplete() {
        assertTrue("Keep polling until the draft state has loaded", DraftState(draft = null).shouldPoll)
        assertTrue(DraftState(draft = draft(DraftStatus.PRE_DRAFT)).shouldPoll)
        assertTrue(DraftState(draft = draft(DraftStatus.DRAFTING)).shouldPoll)
        assertFalse(DraftState(draft = draft(DraftStatus.COMPLETED)).shouldPoll)
    }

    private val players = listOf(
        player(1, "LeBron James"),
        player(2, "Stephen Curry", drafted = true),
        player(3, "Retired Legend", active = false),
        player(4, "Jaylen Brown")
    )

    @Test
    fun availableOnlyHidesDraftedAndInactivePlayers() {
        assertEquals(listOf(1L, 4L), filterDraftPlayers(players, "", availableOnly = true).map { it.id })
        assertEquals(listOf(1L, 2L, 3L, 4L), filterDraftPlayers(players, "", availableOnly = false).map { it.id })
    }

    @Test
    fun searchIsTrimmedAndCaseInsensitive() {
        assertEquals(listOf(1L), filterDraftPlayers(players, "  lebron ", availableOnly = true).map { it.id })
        assertEquals(listOf(4L), filterDraftPlayers(players, "BROWN", availableOnly = true).map { it.id })
        assertEquals(emptyList<Long>(), filterDraftPlayers(players, "curry", availableOnly = true).map { it.id })
        assertEquals(listOf(2L), filterDraftPlayers(players, "curry", availableOnly = false).map { it.id })
    }
}
