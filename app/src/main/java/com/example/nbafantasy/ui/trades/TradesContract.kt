package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.data.models.TradeOffer
import com.example.nbafantasy.data.models.TradeStatus
import com.example.nbafantasy.data.models.TradeTeam
import com.example.nbafantasy.ui.common.UiMessage

data class TradesState(
    val trades: List<TradeOffer> = emptyList(),
    val myTeamId: Long? = null,
    val draftStatus: DraftStatus? = null,
    val isLoading: Boolean = true,
    val pendingTradeId: Long? = null,
    val loadError: String? = null,
    /** "New offer" sheet listing teams to trade with; teams are loaded when it first opens. */
    val showTeamPicker: Boolean = false,
    val teams: List<TradeTeam> = emptyList(),
    val isLoadingTeams: Boolean = false,
    /** Offer the user tapped Withdraw on; a confirmation dialog is showing. */
    val confirmWithdrawTradeId: Long? = null
) {
    fun canRespondTo(trade: TradeOffer): Boolean =
        trade.status == TradeStatus.PENDING && trade.receivingTeamId == myTeamId

    fun canWithdraw(trade: TradeOffer): Boolean =
        trade.status == TradeStatus.PENDING && trade.offeringTeamId == myTeamId

    val confirmWithdrawTrade: TradeOffer?
        get() = confirmWithdrawTradeId?.let { id -> trades.find { it.id == id } }

    /** Trades are only allowed once the league's draft has finished. */
    val tradesOpen: Boolean
        get() = (draftStatus ?: DraftStatus.COMPLETED) == DraftStatus.COMPLETED

    /** Pending offers waiting for this user's answer. */
    val incoming: List<TradeOffer>
        get() = trades.filter { it.status == TradeStatus.PENDING && it.receivingTeamId == myTeamId }

    /** Pending offers this user sent. */
    val outgoing: List<TradeOffer>
        get() = trades.filter { it.status == TradeStatus.PENDING && it.offeringTeamId == myTeamId }

    val history: List<TradeOffer>
        get() = trades.filter { it.status != TradeStatus.PENDING }

    val tradePartners: List<TradeTeam>
        get() = teams.filter { it.id != myTeamId }
}

sealed interface TradesIntent {
    data object LoadTrades : TradesIntent
    data class AcceptTrade(val tradeId: Long) : TradesIntent
    data class DeclineTrade(val tradeId: Long) : TradesIntent
    data class RequestWithdraw(val tradeId: Long) : TradesIntent
    data object DismissWithdraw : TradesIntent
    data object ConfirmWithdraw : TradesIntent
    data object OpenTeamPicker : TradesIntent
    data object DismissTeamPicker : TradesIntent
}

sealed interface TradesEffect {
    data class ShowMessage(val message: UiMessage) : TradesEffect
}
