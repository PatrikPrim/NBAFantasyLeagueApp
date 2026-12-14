package com.example.nbafantasy.ui.draft

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nbafantasy.data.models.DraftOverview
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.data.models.Player
import com.example.nbafantasy.ui.common.LocalSnackbarController
import com.example.nbafantasy.ui.common.PlayerAvatar
import kotlinx.coroutines.delay

private const val POLL_INTERVAL_MS = 3_000L
private const val RECENT_PICKS_SHOWN = 5

@Composable
fun DraftScreen(
    leagueId: Long,
    onDraftCompleted: () -> Unit = {},
    viewModel: DraftViewModel = viewModel(
        key = "draft_$leagueId",
        factory = DraftViewModelFactory(leagueId)
    )
) {
    val state by viewModel.state.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbar = LocalSnackbarController.current
    val currentOnDraftCompleted by rememberUpdatedState(onDraftCompleted)

    LaunchedEffect(state.status) {
        if (state.status == DraftStatus.COMPLETED) currentOnDraftCompleted()
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is DraftEffect.ShowMessage -> snackbar.show(effect.message)
            }
        }
    }

    // Poll while the screen is visible so other managers' picks (and the draft starting) show up.
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.onIntent(DraftIntent.Refresh)
                delay(POLL_INTERVAL_MS)
                if (!viewModel.state.value.shouldPoll) break
            }
        }
    }

    DraftContent(
        state = state,
        onIntent = viewModel::onIntent
    )
}

@Composable
internal fun DraftContent(
    state: DraftState,
    onIntent: (DraftIntent) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (state.isLoading || state.isSubmitting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Everything above the search bar lives in ONE item that is always first, even while
            // empty. LazyColumn keeps the first visible item anchored, so if these sections were
            // separate items appearing later (draft state loading, draft starting, first pick),
            // they'd be inserted above the viewport and the screen would open at the search bar.
            item(key = "overview") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.loadError?.let { ErrorText(it) }
                    state.draft?.let { draft ->
                        DraftHeaderCard(
                            draft = draft,
                            pickDeadlineElapsedMillis = state.pickDeadlineElapsedMillis,
                            isSubmitting = state.isSubmitting,
                            onIntent = onIntent
                        )
                        if (draft.order.isNotEmpty() && draft.status != DraftStatus.PRE_DRAFT) {
                            DraftOrderRow(draft)
                        }
                        if (draft.picks.isNotEmpty()) {
                            RecentPicks(draft)
                        }
                    }
                }
            }

            item(key = "search") {
                Column {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = { onIntent(DraftIntent.SearchQueryChanged(it)) },
                        label = { Text("Search players") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            onIntent(DraftIntent.ShowAvailableOnlyChanged(!state.showAvailableOnly))
                        }
                    ) {
                        Checkbox(
                            checked = state.showAvailableOnly,
                            onCheckedChange = { onIntent(DraftIntent.ShowAvailableOnlyChanged(it)) }
                        )
                        Text("Available players only")
                    }
                }
            }

            items(state.filteredPlayers, key = { it.id }) { player ->
                PlayerRow(
                    player = player,
                    showDraftButton = state.status == DraftStatus.DRAFTING,
                    canPick = state.canPick,
                    onDraft = { onIntent(DraftIntent.DraftPlayer(player.id)) }
                )
            }
        }
    }
}

@Composable
private fun DraftHeaderCard(
    draft: DraftOverview,
    pickDeadlineElapsedMillis: Long?,
    isSubmitting: Boolean,
    onIntent: (DraftIntent) -> Unit
) {
    val highlight = draft.status == DraftStatus.DRAFTING && draft.myTurn
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (draft.status) {
                DraftStatus.PRE_DRAFT -> {
                    Text("Draft not started", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "The draft is a ${draft.rounds}-round snake draft; " +
                            "the order is randomized when it starts and reverses every round."
                    )
                    Text(
                        "Each pick has a ${draft.pickTimeLimitSeconds / 60}-minute limit. " +
                            "If time runs out, a random available player is drafted for that team.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (draft.creator) {
                        Button(
                            onClick = { onIntent(DraftIntent.StartDraft) },
                            enabled = draft.canStart && !isSubmitting,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Start Draft")
                        }
                        Text(
                            if (draft.canStart) "Once started, no more teams can join this league."
                            else "At least 2 teams must join before you can start the draft.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text(
                            "Waiting for the league creator to start the draft.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                DraftStatus.DRAFTING -> {
                    Text(
                        "Round ${draft.currentRound} of ${draft.rounds} • Pick ${draft.currentPickNumber} of ${draft.totalPicks}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (draft.myTurn) {
                        Text(
                            "You're on the clock! Pick a player below.",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text("On the clock: ${draft.onTheClockTeamName ?: "-"}")
                    }
                    pickDeadlineElapsedMillis?.let { deadline ->
                        PickClock(
                            deadlineElapsedMillis = deadline,
                            limitSeconds = draft.pickTimeLimitSeconds,
                            myTurn = draft.myTurn
                        )
                    }
                }

                DraftStatus.COMPLETED -> {
                    Text("Draft complete", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Rosters are final. Use trades to change your team.")
                    draft.scoringStartDate?.let {
                        Text(
                            "Players score for games from $it onward.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

/** Live countdown for the current pick, ticking every second between server refreshes. */
@Composable
private fun PickClock(deadlineElapsedMillis: Long, limitSeconds: Int, myTurn: Boolean) {
    var nowMillis by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(deadlineElapsedMillis) {
        while (true) {
            nowMillis = SystemClock.elapsedRealtime()
            delay(250)
        }
    }

    val remainingMillis = (deadlineElapsedMillis - nowMillis).coerceAtLeast(0)
    // Round up, so the display shows 0:00 only once time has really run out.
    val remainingSeconds = ((remainingMillis + 999) / 1000).toInt()
    val urgent = remainingSeconds <= 30
    val color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    remainingSeconds == 0 -> "Time's up! Drafting a random player…"
                    myTurn -> "Time left to pick"
                    else -> "Time left"
                },
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                "%d:%02d".format(remainingSeconds / 60, remainingSeconds % 60),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { (remainingMillis / (limitSeconds * 1000f)).coerceIn(0f, 1f) },
            color = color,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Shows the order for the current round (reversed on even rounds) with the team on the clock highlighted. */
@Composable
private fun DraftOrderRow(draft: DraftOverview) {
    val reversed = draft.status == DraftStatus.DRAFTING && (draft.currentRound ?: 1) % 2 == 0
    val roundOrder = if (reversed) draft.order.reversed() else draft.order
    Column {
        Text(
            if (draft.status == DraftStatus.DRAFTING) "Order this round" else "Draft order",
            style = MaterialTheme.typography.labelLarge
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            roundOrder.forEach { entry ->
                val onClock = entry.teamId == draft.onTheClockTeamId
                val mine = entry.teamId == draft.myTeamId
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (onClock) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (onClock) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Text(
                        "${entry.position ?: "-"}. ${entry.teamName}${if (mine) " (you)" else ""}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        fontWeight = if (onClock) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentPicks(draft: DraftOverview) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Recent picks", style = MaterialTheme.typography.labelLarge)
        draft.picks.takeLast(RECENT_PICKS_SHOWN).reversed().forEach { pick ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerAvatar(pick.playerId, pick.playerName, size = 24.dp)
                Text(
                    "#${pick.pickNumber} (R${pick.round}) ${pick.teamName}: ${pick.playerName}" +
                        if (pick.autoPicked) " (auto)" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (pick.teamId == draft.myTeamId) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun PlayerRow(
    player: Player,
    showDraftButton: Boolean,
    canPick: Boolean,
    onDraft: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        ListItem(
            leadingContent = { PlayerAvatar(player.id, player.fullName) },
            headlineContent = { Text(player.fullName) },
            supportingContent = {
                Text(
                    when {
                        player.drafted -> "Drafted by ${player.draftedByTeamName ?: "a team"}"
                        player.isActive -> "Available"
                        else -> "Inactive"
                    }
                )
            },
            trailingContent = if (showDraftButton) {
                {
                    Button(
                        onClick = onDraft,
                        enabled = canPick && player.isActive && !player.drafted
                    ) {
                        Text(if (player.drafted) "Drafted" else "Draft")
                    }
                }
            } else null
        )
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(message, color = MaterialTheme.colorScheme.error)
}
