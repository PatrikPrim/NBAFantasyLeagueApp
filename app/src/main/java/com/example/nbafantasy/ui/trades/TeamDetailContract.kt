package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.data.models.TradeAsset
import com.example.nbafantasy.data.models.TradeTeam

data class TeamDetailState(
    val team: TradeTeam? = null,
    val ownTeamId: Long? = null,
    val draftStatus: DraftStatus? = null,
    val roster: List<TradeAsset> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
) {
    val isOtherTeam: Boolean
        get() = team != null && ownTeamId != null && ownTeamId != team.id

    /** Trades are only allowed once the league's draft has finished. */
    val tradesOpen: Boolean
        get() = (draftStatus ?: DraftStatus.COMPLETED) == DraftStatus.COMPLETED

    val canOfferTrade: Boolean
        get() = isOtherTeam && tradesOpen
}

sealed interface TeamDetailIntent {
    data object Load : TeamDetailIntent
}

sealed interface TeamDetailEffect
