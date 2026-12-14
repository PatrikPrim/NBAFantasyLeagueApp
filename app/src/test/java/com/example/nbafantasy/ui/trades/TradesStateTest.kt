package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.Fixtures.team
import com.example.nbafantasy.Fixtures.trade
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.data.models.TradeStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TradesStateTest {

    private val me = 1L

    private val incoming = trade(id = 1, from = 2, to = me)
    private val outgoing = trade(id = 2, from = me, to = 3)
    private val accepted = trade(id = 3, from = me, to = 2, status = TradeStatus.ACCEPTED)
    private val withdrawn = trade(id = 4, from = 2, to = me, status = TradeStatus.WITHDRAWN)
    private val expired = trade(id = 5, from = me, to = 3, status = TradeStatus.EXPIRED)

    private val state = TradesState(
        trades = listOf(incoming, outgoing, accepted, withdrawn, expired),
        myTeamId = me,
        draftStatus = DraftStatus.COMPLETED,
        isLoading = false
    )

    @Test
    fun offersAreSplitIntoNeedsResponseSentAndHistory() {
        assertEquals(listOf(incoming), state.incoming)
        assertEquals(listOf(outgoing), state.outgoing)
        assertEquals(listOf(accepted, withdrawn, expired), state.history)
    }

    @Test
    fun onlyTheReceiverRespondsAndOnlyTheSenderWithdrawsWhilePending() {
        assertTrue(state.canRespondTo(incoming))
        assertFalse(state.canRespondTo(outgoing))
        assertFalse("Answered offers can't be answered again", state.canRespondTo(withdrawn))

        assertTrue(state.canWithdraw(outgoing))
        assertFalse(state.canWithdraw(incoming))
        assertFalse("Finished offers can't be withdrawn", state.canWithdraw(accepted))
    }

    @Test
    fun tradesOpenOnlyAfterTheDraft() {
        assertTrue(state.tradesOpen)
        assertFalse(state.copy(draftStatus = DraftStatus.PRE_DRAFT).tradesOpen)
        assertFalse(state.copy(draftStatus = DraftStatus.DRAFTING).tradesOpen)
        // Older backends didn't send a status; don't lock the screen in that case.
        assertTrue(state.copy(draftStatus = null).tradesOpen)
    }

    @Test
    fun tradePartnersExcludeMyOwnTeam() {
        val withTeams = state.copy(teams = listOf(team(me), team(2), team(3)))

        assertEquals(listOf(2L, 3L), withTeams.tradePartners.map { it.id })
    }

    @Test
    fun withdrawConfirmationFindsTheOffer() {
        assertNull(state.confirmWithdrawTrade)
        assertEquals(outgoing, state.copy(confirmWithdrawTradeId = 2).confirmWithdrawTrade)
        assertNull("An offer that disappeared closes the dialog", state.copy(confirmWithdrawTradeId = 99).confirmWithdrawTrade)
    }

    @Test
    fun teamDetailOffersATradeOnlyForOtherTeamsAfterTheDraft() {
        val other = TeamDetailState(team = team(2), ownTeamId = me, draftStatus = DraftStatus.COMPLETED, isLoading = false)
        assertTrue(other.isOtherTeam)
        assertTrue(other.canOfferTrade)

        assertFalse(other.copy(draftStatus = DraftStatus.DRAFTING).canOfferTrade)
        val mine = other.copy(team = team(me))
        assertFalse(mine.isOtherTeam)
        assertFalse(mine.canOfferTrade)
    }
}
