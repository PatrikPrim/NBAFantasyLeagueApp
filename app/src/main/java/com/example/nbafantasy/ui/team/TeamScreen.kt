package com.example.nbafantasy.ui.team

import com.example.nbafantasy.ui.trades.ROSTER_SIZE
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.data.models.Player
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.ui.common.LocalSnackbarController
import com.example.nbafantasy.ui.common.PlayerAvatar
import com.example.nbafantasy.ui.common.RoleWithPowerUp

@Composable
fun TeamScreen(
    leagueId: Long,
    onPlayerSelected: (playerId: Long) -> Unit,
    viewModel: TeamViewModel = viewModel(
        key = "team_$leagueId",
        factory = TeamViewModelFactory(leagueId)
    )
) {
    val state by viewModel.state.collectAsState()
    val snackbar = LocalSnackbarController.current

    LaunchedEffect(leagueId) {
        viewModel.onIntent(TeamIntent.Refresh)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TeamEffect.ShowMessage -> snackbar.show(effect.message)
            }
        }
    }

    TeamContent(state = state, onIntent = viewModel::onIntent, onPlayerSelected = onPlayerSelected)

    state.powerUpTarget?.let { player ->
        PowerUpSheet(
            player = player,
            inventory = state.powerUpInventory,
            enabled = !state.isSubmitting,
            onApply = { type -> viewModel.onIntent(TeamIntent.ApplyPowerUp(player.id, type)) },
            onDismiss = { viewModel.onIntent(TeamIntent.DismissPowerUps) }
        )
    }
}

@Composable
internal fun TeamContent(
    state: TeamState,
    onIntent: (TeamIntent) -> Unit,
    onPlayerSelected: (Long) -> Unit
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
            val move = state.pendingMove
            val moving = state.movingPlayer
            if (move != null && moving != null) {
                item(key = "swap-banner") {
                    SwapBanner(
                        playerName = moving.fullName,
                        target = move.target,
                        onCancel = { onIntent(TeamIntent.CancelMove) }
                    )
                }
            }

            if (state.roster.isEmpty() && !state.isLoading) {
                item(key = "empty-roster") {
                    EmptyText("No players yet. Your roster fills up during the draft.")
                }
            }

            roleSection(
                role = LineupRole.STARTER,
                subtitle = "Score 2×. Lineup changes count from tomorrow's games. Tap a player for stats.",
                state = state,
                onIntent = onIntent,
                onPlayerSelected = onPlayerSelected
            )
            roleSection(
                role = LineupRole.BENCH,
                subtitle = "Score 1×. Tap ★ on a player to use a power-up (${state.powerUpsLeft} left).",
                state = state,
                onIntent = onIntent,
                onPlayerSelected = onPlayerSelected
            )
            roleSection(
                role = LineupRole.RESERVE,
                subtitle = "Don't score points." + openRosterSpotsNote(state.roster.size),
                state = state,
                onIntent = onIntent,
                onPlayerSelected = onPlayerSelected
            )
        }
    }
}

private fun LazyListScope.roleSection(
    role: LineupRole,
    subtitle: String,
    state: TeamState,
    onIntent: (TeamIntent) -> Unit,
    onPlayerSelected: (Long) -> Unit
) {
    if (state.roster.isEmpty()) return
    val players = state.playersIn(role)

    item(key = "header-${role.name}") {
        SectionHeader(
            title = role.groupName,
            count = role.limit?.let { "${players.size}/$it" } ?: "${players.size}",
            subtitle = subtitle
        )
    }
    items(players, key = { "player-${it.id}" }) { player ->
        RosterPlayerCard(
            player = player,
            state = state,
            onIntent = onIntent,
            onOpen = { onPlayerSelected(player.id) }
        )
    }
    role.limit?.let { limit ->
        items((players.size until limit).toList(), key = { "open-${role.name}-$it" }) {
            OpenSlot(role)
        }
    }
    if (role.limit == null && players.isEmpty()) {
        item(key = "empty-${role.name}") { EmptyText("No ${role.groupName.lowercase()}.") }
    }
}

/** " 1 open roster spot (15 max) for uneven trades." when the roster isn't full. */
internal fun openRosterSpotsNote(rosterSize: Int): String {
    val open = ROSTER_SIZE - rosterSize
    return when {
        rosterSize == 0 || open <= 0 -> ""
        open == 1 -> " 1 open roster spot ($ROSTER_SIZE max) for uneven trades."
        else -> " $open open roster spots ($ROSTER_SIZE max) for uneven trades."
    }
}

@Composable
private fun SectionHeader(title: String, count: String, subtitle: String) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "  $count",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RosterPlayerCard(
    player: Player,
    state: TeamState,
    onIntent: (TeamIntent) -> Unit,
    onOpen: () -> Unit
) {
    val move = state.pendingMove
    val isMoving = player.id == move?.playerId
    val enabled = !state.isSubmitting

    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isMoving) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = { PlayerAvatar(player.id, player.fullName) },
            headlineContent = { Text(player.fullName, fontWeight = FontWeight.SemiBold) },
            supportingContent = {
                RoleWithPowerUp(
                    role = player.lineupRole.roleLine,
                    powerUp = player.activePowerUps.firstOrNull()
                )
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onIntent(TeamIntent.OpenPowerUps(player.id)) }, enabled = enabled) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = "Power-ups for ${player.fullName}",
                            tint = if (player.activePowerUps.isNotEmpty()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    when {
                        move == null -> MoveMenu(player = player, state = state, enabled = enabled, onIntent = onIntent)
                        isMoving -> OutlinedButton(onClick = { onIntent(TeamIntent.CancelMove) }, enabled = enabled) {
                            Text("Cancel")
                        }
                        player.lineupRole == move.target -> Button(
                            onClick = { onIntent(TeamIntent.SwapWith(player.id)) },
                            enabled = enabled
                        ) {
                            Text("Swap")
                        }
                    }
                }
            }
        )
    }
}

/** "Move" button listing the two other groups; a full group starts a swap instead. */
@Composable
private fun MoveMenu(
    player: Player,
    state: TeamState,
    enabled: Boolean,
    onIntent: (TeamIntent) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton(onClick = { expanded = true }, enabled = enabled) { Text("Move") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            LineupRole.entries.filter { it != player.lineupRole }.forEach { target ->
                val full = state.isFull(target)
                DropdownMenuItem(
                    text = {
                        Column {
                            Text("To ${target.groupName}")
                            if (full) {
                                Text(
                                    "Full, pick someone to swap with",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onIntent(TeamIntent.MovePlayer(player.id, target))
                    }
                )
            }
        }
    }
}

@Composable
private fun OpenSlot(role: LineupRole) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                "Open ${role.displayName.lowercase()} spot",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Use Move on another player to fill it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SwapBanner(playerName: String, target: LineupRole, onCancel: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "The ${target.groupName.lowercase()} ${if (target == LineupRole.BENCH) "is" else "are"} full. " +
                    "Tap Swap on the player $playerName should replace.",
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PowerUpSheet(
    player: Player,
    inventory: Map<PowerUpType, Int>,
    enabled: Boolean,
    onApply: (PowerUpType) -> Unit,
    onDismiss: () -> Unit
) {
    val active = player.activePowerUps.firstOrNull()
    val role = player.lineupRole
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text("Power-ups for ${player.fullName}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Boosts the next 7 days of games, starting tomorrow." +
                        (active?.let { " Using one replaces ${it.displayName}." } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (role == LineupRole.RESERVE) {
                    Text(
                        "Reserves don't score, so a power-up only helps once this player is moved up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            PowerUpType.entries.forEach { type ->
                val left = inventory[type] ?: 0
                val isActive = type == active
                val warning = when {
                    type == PowerUpType.MVP && role != LineupRole.STARTER -> "Only boosts starters."
                    type == PowerUpType.SIXTH_MAN && role != LineupRole.BENCH -> "Only boosts bench players."
                    else -> null
                }
                val selectable = enabled && left > 0 && !isActive
                ListItem(
                    modifier = Modifier.clickable(enabled = selectable) { onApply(type) },
                    headlineContent = {
                        Text(
                            type.displayName,
                            color = if (selectable || isActive) Color.Unspecified
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    supportingContent = {
                        Column {
                            Text(type.description)
                            warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    },
                    trailingContent = {
                        Text(
                            if (isActive) "Active" else "$left left",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isActive) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }
    }
}
