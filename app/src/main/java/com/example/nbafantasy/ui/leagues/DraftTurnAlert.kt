package com.example.nbafantasy.ui.leagues

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nbafantasy.data.models.League
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.ui.common.formatClock
import com.example.nbafantasy.ui.common.pickDeadlineFrom
import com.example.nbafantasy.ui.common.rememberMillisLeft
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How often leagues are re-checked for "your pick" while a screen showing it is visible. */
internal const val TURN_POLL_INTERVAL_MS = 10_000L

// ---------------------------------------------------------------- MVI: other leagues' draft turns

data class DraftTurnState(
    /** Other leagues where the user's team is on the clock, most urgent first. */
    val turns: List<League> = emptyList(),
    /** League id -> pick deadline on the elapsedRealtime timeline. */
    val deadlines: Map<Long, Long> = emptyMap()
)

sealed interface DraftTurnIntent {
    data object Refresh : DraftTurnIntent
}

sealed interface DraftTurnEffect

/** Watches the user's other leagues so a pick there isn't missed while this league is open. */
class DraftTurnViewModel(
    private val currentLeagueId: Long
) : MviViewModel<DraftTurnState, DraftTurnIntent, DraftTurnEffect>(DraftTurnState()) {

    override fun onIntent(intent: DraftTurnIntent) {
        when (intent) {
            DraftTurnIntent.Refresh -> refresh()
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            // Best-effort background check: a failed poll keeps the last result.
            val leagues = runCatching { RetrofitClient.nbaApiService.getLeagues() }.getOrNull() ?: return@launch
            val turns = leagues
                .filter { it.id != currentLeagueId && it.myTurnToPick }
                .sortedBy { it.pickMillisRemaining ?: Long.MAX_VALUE }
            reduce {
                copy(
                    turns = turns,
                    deadlines = turns.mapNotNull { league ->
                        pickDeadlineFrom(league.pickMillisRemaining)?.let { league.id to it }
                    }.toMap()
                )
            }
        }
    }
}

class DraftTurnViewModelFactory(private val currentLeagueId: Long) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DraftTurnViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DraftTurnViewModel(currentLeagueId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

// ---------------------------------------------------------------- UI

/**
 * Banner shown inside a league when it's the user's pick in a different league. Polls while
 * visible; renders nothing when there's no such pick.
 */
@Composable
fun OtherLeagueTurnBanner(
    currentLeagueId: Long,
    onOpenLeague: (League) -> Unit,
    viewModel: DraftTurnViewModel = viewModel(
        key = "draft_turns_$currentLeagueId",
        factory = DraftTurnViewModelFactory(currentLeagueId)
    )
) {
    val state by viewModel.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.onIntent(DraftTurnIntent.Refresh)
                delay(TURN_POLL_INTERVAL_MS)
            }
        }
    }

    val league = state.turns.firstOrNull() ?: return
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                buildString {
                    append("Your pick in ${league.name}")
                    state.deadlines[league.id]?.let { deadline ->
                        append(" • ${formatClock(rememberMillisLeft(deadline))} left")
                    }
                    if (state.turns.size > 1) append(" (+${state.turns.size - 1} more)")
                },
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(onClick = { onOpenLeague(league) }) { Text("Go") }
        }
    }
}
