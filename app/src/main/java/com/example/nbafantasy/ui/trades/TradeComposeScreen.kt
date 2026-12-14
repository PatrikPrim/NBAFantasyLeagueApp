package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.ui.common.RoleWithPowerUp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nbafantasy.data.models.PowerUpInventory
import com.example.nbafantasy.data.models.TradeAssetSide
import com.example.nbafantasy.ui.common.LocalSnackbarController
import com.example.nbafantasy.ui.common.PlayerAvatar

@Composable
fun TradeComposeScreen(
    leagueId: Long,
    receivingTeamId: Long,
    onBack: () -> Unit,
    onTradeSent: () -> Unit,
    viewModel: TradeComposeViewModel = viewModel(
        key = "trade_compose_${leagueId}_$receivingTeamId",
        factory = TradeComposeViewModelFactory(leagueId, receivingTeamId)
    )
) {
    val state by viewModel.state.collectAsState()
    val currentOnTradeSent by rememberUpdatedState(onTradeSent)
    val snackbar = LocalSnackbarController.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TradeComposeEffect.ShowMessage -> snackbar.show(effect.message)
                TradeComposeEffect.TradeSent -> currentOnTradeSent()
            }
        }
    }

    TradeComposeContent(
        state = state,
        onIntent = viewModel::onIntent,
        onBack = onBack
    )
}

@Composable
private fun TradeComposeContent(
    state: TradeComposeState,
    onIntent: (TradeComposeIntent) -> Unit,
    onBack: () -> Unit
) {
    val side = state.selectedSide

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = "Trade with ${state.receivingTeam?.name ?: "…"}",
            subtitle = state.receivingTeam?.let { "Manager: ${it.ownerName}" },
            onBack = onBack,
            useCloseIcon = true
        )
        if (state.isLoading || state.isSubmitting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        state.loadError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
        }

        TabRow(selectedTabIndex = if (side == TradeAssetSide.OFFERED) 0 else 1) {
            SideTab(state, TradeAssetSide.OFFERED, "You give", onIntent)
            SideTab(state, TradeAssetSide.REQUESTED, "You get", onIntent)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item(key = "intro") {
                MutedText(
                    if (side == TradeAssetSide.OFFERED) "Pick what ${state.ownTeam?.name ?: "your team"} sends."
                    else "Pick what you want from ${state.receivingTeam?.name ?: "them"}."
                )
            }

            item(key = "players-title") { SectionTitle("Players") }
            val options = state.playerOptionsFor(side)
            if (options.isEmpty() && !state.isLoading) {
                item(key = "no-players") { MutedText("No players on this roster.") }
            }
            items(options, key = { "$side-player-${it.id}" }) { option ->
                PlayerPickRow(
                    option = option,
                    selected = option.id in state.playerIdsFor(side),
                    onToggle = { selected -> onIntent(TradeComposeIntent.PlayerToggled(side, option.id, selected)) }
                )
            }

            item(key = "power-ups-title") { SectionTitle("Power-ups") }
            items(state.teamFor(side)?.powerUps.orEmpty(), key = { "$side-power-${it.type.name}" }) { inventory ->
                PowerUpStepper(
                    inventory = inventory,
                    selected = state.powerUpsFor(side)[inventory.type] ?: 0,
                    onDelta = { delta -> onIntent(TradeComposeIntent.PowerUpQuantityChanged(side, inventory.type, delta)) }
                )
            }

            item(key = "points") {
                Column {
                    SectionTitle("Points")
                    OutlinedTextField(
                        value = state.pointsFor(side),
                        onValueChange = { onIntent(TradeComposeIntent.PointsChanged(side, it)) },
                        label = { Text(if (side == TradeAssetSide.OFFERED) "Points you give" else "Points you get") },
                        supportingText = { Text("Available: ${state.teamFor(side)?.score?.toInt() ?: 0}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "note") {
                Text(
                    "Traded players score for their new team from the day after the trade is accepted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        TradeSummaryBar(state = state, onSubmit = { onIntent(TradeComposeIntent.Submit) })
    }
}

@Composable
private fun SideTab(
    state: TradeComposeState,
    side: TradeAssetSide,
    label: String,
    onIntent: (TradeComposeIntent) -> Unit
) {
    val count = state.summaryFor(side).size
    Tab(
        selected = state.selectedSide == side,
        onClick = { onIntent(TradeComposeIntent.SideSelected(side)) },
        text = { Text(if (count > 0) "$label ($count)" else label) }
    )
}

@Composable
private fun PlayerPickRow(
    option: TradePlayerOption,
    selected: Boolean,
    onToggle: (Boolean) -> Unit
) {
    ListItem(
        modifier = Modifier.clickable { onToggle(!selected) },
        leadingContent = { PlayerAvatar(option.id, option.name) },
        headlineContent = { Text(option.name) },
        trailingContent = { Checkbox(checked = selected, onCheckedChange = onToggle) },
        supportingContent = {
            RoleWithPowerUp(
                role = (option.role ?: LineupRole.BENCH).displayName,
                powerUp = option.activePowerUp
            )
        }
    )
}

@Composable
private fun PowerUpStepper(
    inventory: PowerUpInventory,
    selected: Int,
    onDelta: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(inventory.type.displayName)
            Text(
                "${inventory.remaining} available",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalIconButton(onClick = { onDelta(-1) }, enabled = selected > 0) { Text("−") }
        Text("$selected", textAlign = TextAlign.Center, modifier = Modifier.width(32.dp))
        FilledTonalIconButton(onClick = { onDelta(1) }, enabled = selected < inventory.remaining) { Text("+") }
    }
}

/** Always-visible recap of both sides with the send button and the reason it's disabled. */
@Composable
private fun TradeSummaryBar(state: TradeComposeState, onSubmit: () -> Unit) {
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 140.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SummaryLine("You give", state.summaryFor(TradeAssetSide.OFFERED))
                SummaryLine("You get", state.summaryFor(TradeAssetSide.REQUESTED))
            }

            val issue = state.blockingIssue
            val hint = issue ?: if (!state.hasBothSides && !state.isLoading) "Add at least one item to each side." else null
            hint?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (issue != null) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(onClick = onSubmit, enabled = state.canSubmit, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.isSubmitting) "Sending…" else "Send offer")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryLine(label: String, items: List<String>) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .width(72.dp)
                .padding(top = 4.dp)
        )
        if (items.isEmpty()) {
            MutedText("Nothing yet", modifier = Modifier.padding(top = 4.dp))
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items.forEach { AssetChip(it) }
            }
        }
    }
}
