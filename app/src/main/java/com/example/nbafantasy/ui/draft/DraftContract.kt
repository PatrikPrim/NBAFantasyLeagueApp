package com.example.nbafantasy.ui.draft

import com.example.nbafantasy.data.models.DraftOverview
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.data.models.Player
import com.example.nbafantasy.ui.common.UiMessage

data class DraftState(
    val draft: DraftOverview? = null,
    val players: List<Player> = emptyList(),
    val filteredPlayers: List<Player> = emptyList(),
    val searchQuery: String = "",
    val showAvailableOnly: Boolean = true,
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    /**
     * When the current pick's clock runs out, on the [android.os.SystemClock.elapsedRealtime]
     * timeline. Derived from the server's "time remaining" on every refresh, so it doesn't depend
     * on the phone's wall clock being right.
     */
    val pickDeadlineElapsedMillis: Long? = null,
    /**
     * Failure to load the draft/players; shown inline (not as a snackbar, since polling would
     * repeat it every few seconds) and cleared by the next successful refresh.
     */
    val loadError: String? = null
) {
    val status: DraftStatus?
        get() = draft?.status

    val canPick: Boolean
        get() = draft?.status == DraftStatus.DRAFTING && draft.myTurn && !isSubmitting

    /** Once the draft is complete nothing can change, so the screen stops polling. */
    val shouldPoll: Boolean
        get() = draft?.status != DraftStatus.COMPLETED
}

/**
 * The Draft screen's player list: matches [query] (trimmed, case-insensitive) and, when
 * [availableOnly] is set, hides drafted and inactive players.
 */
internal fun filterDraftPlayers(players: List<Player>, query: String, availableOnly: Boolean): List<Player> {
    val trimmed = query.trim()
    return players.filter { player ->
        (!availableOnly || (player.isActive && !player.drafted)) &&
            (trimmed.isEmpty() || player.fullName.contains(trimmed, ignoreCase = true))
    }
}

sealed interface DraftIntent {
    data object Refresh : DraftIntent
    data class SearchQueryChanged(val query: String) : DraftIntent
    data class ShowAvailableOnlyChanged(val value: Boolean) : DraftIntent
    data object StartDraft : DraftIntent
    data class DraftPlayer(val playerId: Long) : DraftIntent
}

sealed interface DraftEffect {
    data class ShowMessage(val message: UiMessage) : DraftEffect
}
