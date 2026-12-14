package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.data.models.TradeStatus
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nbafantasy.data.models.TradeAsset
import com.example.nbafantasy.data.models.TradeAssetSide
import com.example.nbafantasy.data.models.TradeAssetType
import com.example.nbafantasy.data.models.TradeOffer
import com.example.nbafantasy.ui.common.LocalSnackbarController

@Composable
fun TradesScreen(
    leagueId: Long,
    onNewOffer: (teamId: Long) -> Unit,
    onPlayerSelected: (playerId: Long) -> Unit,
    viewModel: TradesViewModel = viewModel(
        key = "trades_$leagueId",
        factory = TradesViewModelFactory(leagueId)
    )
) {
    val state by viewModel.state.collectAsState()
    val snackbar = LocalSnackbarController.current

    LaunchedEffect(leagueId) {
        viewModel.onIntent(TradesIntent.LoadTrades)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TradesEffect.ShowMessage -> snackbar.show(effect.message)
            }
        }
    }

    TradesContent(state = state, onIntent = viewModel::onIntent, onPlayerSelected = onPlayerSelected)

    state.confirmWithdrawTrade?.let { trade ->
        WithdrawOfferDialog(trade = trade, onIntent = viewModel::onIntent)
    }

    if (state.showTeamPicker) {
        TeamPickerSheet(
            state = state,
            onPick = { teamId ->
                viewModel.onIntent(TradesIntent.DismissTeamPicker)
                onNewOffer(teamId)
            },
            onDismiss = { viewModel.onIntent(TradesIntent.DismissTeamPicker) }
        )
    }
}

@Composable
internal fun WithdrawOfferDialog(trade: TradeOffer, onIntent: (TradesIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onIntent(TradesIntent.DismissWithdraw) },
        title = { Text("Withdraw offer?") },
        text = { Text("Your offer to ${trade.receivingTeamName} will be cancelled. You can always send a new one.") },
        confirmButton = {
            TextButton(onClick = { onIntent(TradesIntent.ConfirmWithdraw) }) { Text("Withdraw") }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(TradesIntent.DismissWithdraw) }) { Text("Keep") }
        }
    )
}

@Composable
internal fun TradesContent(
    state: TradesState,
    onIntent: (TradesIntent) -> Unit,
    onPlayerSelected: (Long) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (state.isLoading || state.pendingTradeId != null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // Bottom padding keeps the last card clear of the floating button.
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.loadError?.let { item(key = "error") { Text(it, color = MaterialTheme.colorScheme.error) } }

                if (!state.isLoading && !state.tradesOpen) {
                    item(key = "closed") { InfoCard("Trades open once the draft is complete.") }
                } else if (!state.isLoading && state.trades.isEmpty()) {
                    item(key = "empty") { InfoCard("No trade offers yet. Tap New offer to propose a trade.") }
                }

                tradeSection("Needs your response", state.incoming, state, onIntent, onPlayerSelected)
                tradeSection("Sent", state.outgoing, state, onIntent, onPlayerSelected)
                tradeSection("History", state.history, state, onIntent, onPlayerSelected)
            }
        }

        if (state.tradesOpen && !state.isLoading) {
            ExtendedFloatingActionButton(
                onClick = { onIntent(TradesIntent.OpenTeamPicker) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("New offer") },
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            )
        }
    }
}

private fun LazyListScope.tradeSection(
    title: String,
    trades: List<TradeOffer>,
    state: TradesState,
    onIntent: (TradesIntent) -> Unit,
    onPlayerSelected: (Long) -> Unit
) {
    if (trades.isEmpty()) return
    item(key = "section-$title") { SectionTitle(title, trades.size) }
    items(trades, key = { "trade-${it.id}" }) { trade ->
        TradeOfferCard(
            trade = trade,
            myTeamId = state.myTeamId,
            canRespond = state.canRespondTo(trade),
            canWithdraw = state.canWithdraw(trade),
            busy = state.pendingTradeId != null,
            onAccept = { onIntent(TradesIntent.AcceptTrade(trade.id)) },
            onDecline = { onIntent(TradesIntent.DeclineTrade(trade.id)) },
            onWithdraw = { onIntent(TradesIntent.RequestWithdraw(trade.id)) },
            onPlayerSelected = onPlayerSelected
        )
    }
}

/** One offer, shown from the user's point of view: what they give and what they get. */
@Composable
private fun TradeOfferCard(
    trade: TradeOffer,
    myTeamId: Long?,
    canRespond: Boolean,
    canWithdraw: Boolean,
    busy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onWithdraw: () -> Unit,
    onPlayerSelected: (Long) -> Unit
) {
    val iOffered = trade.offeringTeamId == myTeamId
    val partnerTeam = if (iOffered) trade.receivingTeamName else trade.offeringTeamName
    val partnerOwner = if (iOffered) trade.receivingOwnerName else trade.offeringOwnerName
    val giveSide = if (iOffered) TradeAssetSide.OFFERED else TradeAssetSide.REQUESTED

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (iOffered) "To $partnerTeam" else "From $partnerTeam",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Manager: $partnerOwner",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TradeStatusChip(trade.status)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AssetColumn("You give", trade.assets.filter { it.side == giveSide }, onPlayerSelected, Modifier.weight(1f))
                AssetColumn("You get", trade.assets.filter { it.side != giveSide }, onPlayerSelected, Modifier.weight(1f))
            }

            if (trade.status == TradeStatus.PENDING) {
                trade.expiresAt?.let { expiresAt ->
                    Text(
                        expiryLabel(expiresAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (canWithdraw) {
                OutlinedButton(onClick = onWithdraw, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Withdraw offer")
                }
            }

            if (canRespond) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDecline, enabled = !busy, modifier = Modifier.weight(1f)) {
                        Text("Decline")
                    }
                    Button(onClick = onAccept, enabled = !busy, modifier = Modifier.weight(1f)) {
                        Text("Accept")
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetColumn(
    label: String,
    assets: List<TradeAsset>,
    onPlayerSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (assets.isEmpty()) {
            MutedText("Nothing")
        } else {
            assets.forEach { asset ->
                val playerId = asset.playerId.takeIf { asset.type == TradeAssetType.PLAYER }
                AssetChip(asset.label(), asset.type, onClick = playerId?.let { id -> { onPlayerSelected(id) } })
            }
        }
    }
}

@Composable
private fun InfoCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Text(text, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeamPickerSheet(
    state: TradesState,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Text(
                "Trade with…",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            when {
                state.isLoadingTeams -> LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
                state.tradePartners.isEmpty() -> MutedText(
                    "No other teams in this league yet.",
                    modifier = Modifier.padding(16.dp)
                )
                else -> state.tradePartners.forEach { team ->
                    ListItem(
                        modifier = Modifier.clickable { onPick(team.id) },
                        headlineContent = { Text(team.name, fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("Manager: ${team.ownerName} • ${formatScore(team.score)} pts") }
                    )
                }
            }
        }
    }
}
