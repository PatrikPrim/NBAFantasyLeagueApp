package com.example.nbafantasy.ui.trades

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.nbafantasy.Fixtures.playerAsset
import com.example.nbafantasy.Fixtures.trade
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.data.models.TradeAssetSide
import com.example.nbafantasy.data.models.TradeStatus
import com.example.nbafantasy.ui.ComposeScreenTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TradesScreenTest : ComposeScreenTest() {

    private val myTeam = 10L

    /** Team 2 offers its Player 200 for my Player 100. */
    private val incoming = trade(1, from = 2, to = myTeam).copy(
        assets = listOf(
            playerAsset(200, "Their Guard").copy(side = TradeAssetSide.OFFERED),
            playerAsset(100, "My Center").copy(side = TradeAssetSide.REQUESTED)
        )
    )
    private val outgoing = trade(2, from = myTeam, to = 3)
    private val finished = trade(3, from = myTeam, to = 4, status = TradeStatus.DECLINED)

    private val openedPlayers = mutableListOf<Long>()

    private fun showTrades(state: TradesState) = show {
        TradesContent(state = state, onIntent = { intents += it }, onPlayerSelected = { openedPlayers += it })
    }

    private val loaded = TradesState(
        trades = listOf(incoming, outgoing, finished),
        myTeamId = myTeam,
        draftStatus = DraftStatus.COMPLETED,
        isLoading = false
    )

    @Test
    fun offersAreSplitIntoSectionsFromMyPointOfView() {
        showTrades(loaded)

        compose.onNodeWithText("Needs your response").assertExists()
        compose.onNodeWithText("Sent").assertExists()
        compose.onNodeWithText("History").assertExists()
        compose.onNodeWithText("From Team 2").assertExists()
        compose.onNodeWithText("To Team 3").assertExists()
        compose.onNodeWithText("Declined").assertExists()
    }

    @Test
    fun receiverCanAcceptOrDeclineAndSenderCanWithdraw() {
        showTrades(loaded)

        // Only the incoming offer has Accept/Decline, only the pending sent one has Withdraw.
        compose.onAllNodesWithText("Accept").assertCountEquals(1)
        compose.onAllNodesWithText("Withdraw offer").assertCountEquals(1)

        compose.onNodeWithText("Accept").performClick()
        compose.onNodeWithText("Decline").performClick()
        compose.onNodeWithText("Withdraw offer").performClick()

        assertEquals(
            listOf(TradesIntent.AcceptTrade(1), TradesIntent.DeclineTrade(1), TradesIntent.RequestWithdraw(2)),
            intents
        )
    }

    @Test
    fun whatIGiveAndGetAreShownAndPlayersOpenTheirStats() {
        showTrades(loaded)

        // On an incoming offer I give what they requested and get what they offered.
        compose.onNodeWithText("My Center").assertExists()
        compose.onNodeWithText("Their Guard").performClick()

        assertEquals(listOf(200L), openedPlayers)
    }

    @Test
    fun buttonsAreDisabledWhileATradeActionIsInFlight() {
        showTrades(loaded.copy(pendingTradeId = 1))

        compose.onNodeWithText("Accept").assertIsNotEnabled()
        compose.onNodeWithText("Decline").assertIsNotEnabled()
        compose.onNodeWithText("Withdraw offer").assertIsNotEnabled()
    }

    @Test
    fun beforeTheDraftEndsTradesAreClosedAndThereIsNoNewOfferButton() {
        showTrades(TradesState(myTeamId = myTeam, draftStatus = DraftStatus.DRAFTING, isLoading = false))

        compose.onNodeWithText("Trades open once the draft is complete.").assertExists()
        compose.onNodeWithText("New offer", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun withNoOffersTheNewOfferButtonStartsOne() {
        showTrades(TradesState(myTeamId = myTeam, draftStatus = DraftStatus.COMPLETED, isLoading = false))

        compose.onNodeWithText("No trade offers yet. Tap New offer to propose a trade.").assertExists()
        compose.onNodeWithText("New offer", useUnmergedTree = true).performClick()

        assertEquals(listOf(TradesIntent.OpenTeamPicker), intents)
    }

    @Test
    fun withdrawDialogNamesTheTeamAndConfirmsOrKeepsTheOffer() {
        show { WithdrawOfferDialog(trade = outgoing, onIntent = { intents += it }) }

        compose.onNodeWithText("Your offer to Team 3 will be cancelled. You can always send a new one.").assertExists()
        compose.onNodeWithText("Keep").performClick()
        compose.onNodeWithText("Withdraw").performClick()

        assertEquals(listOf(TradesIntent.DismissWithdraw, TradesIntent.ConfirmWithdraw), intents)
    }
}
