package com.example.nbafantasy.ui.trades

import com.example.nbafantasy.data.models.LineupRole
import com.example.nbafantasy.ui.common.RoleWithPowerUp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nbafantasy.data.models.TradeAsset
import com.example.nbafantasy.data.models.TradeTeam
import com.example.nbafantasy.ui.common.PlayerAvatar

@Composable
fun TeamDetailScreen(
    leagueId: Long,
    teamId: Long,
    onBack: () -> Unit,
    onOfferTrade: () -> Unit,
    onPlayerSelected: (playerId: Long) -> Unit,
    viewModel: TeamDetailViewModel = viewModel(
        key = "team_detail_${leagueId}_$teamId",
        factory = TeamDetailViewModelFactory(leagueId, teamId)
    )
) {
    val state by viewModel.state.collectAsState()

    TeamDetailContent(
        state = state,
        onBack = onBack,
        onOfferTrade = onOfferTrade,
        onPlayerSelected = onPlayerSelected
    )
}

@Composable
private fun TeamDetailContent(
    state: TeamDetailState,
    onBack: () -> Unit,
    onOfferTrade: () -> Unit,
    onPlayerSelected: (Long) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(title = state.team?.name ?: "Team", subtitle = null, onBack = onBack)
        if (state.isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.error?.let { item(key = "error") { Text(it, color = MaterialTheme.colorScheme.error) } }

            state.team?.let { team ->
                item(key = "header") { TeamHeaderCard(team = team, state = state, onOfferTrade = onOfferTrade) }
            }

            if (state.roster.isEmpty()) {
                if (!state.isLoading) item(key = "empty") { MutedText("No drafted players yet.") }
            } else {
                LineupRole.entries.forEach { role ->
                    val players = state.roster.filter { (it.role ?: LineupRole.BENCH) == role }
                    item(key = "title-${role.name}") { SectionTitle(role.groupName, players.size) }
                    if (players.isEmpty()) {
                        item(key = "none-${role.name}") { MutedText("No ${role.groupName.lowercase()}.") }
                    }
                    items(players, key = { "player-${it.playerId}" }) { RosterRow(it, onPlayerSelected) }
                }
            }
        }
    }
}

@Composable
private fun TeamHeaderCard(team: TradeTeam, state: TeamDetailState, onOfferTrade: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Manager", style = MaterialTheme.typography.labelMedium)
                    Text(team.ownerName, style = MaterialTheme.typography.titleMedium)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Score", style = MaterialTheme.typography.labelMedium)
                    Text(
                        formatScore(team.score),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            when {
                state.canOfferTrade -> Button(onClick = onOfferTrade, modifier = Modifier.fillMaxWidth()) {
                    Text("Offer a trade")
                }
                state.isOtherTeam && !state.tradesOpen -> Text(
                    "Trades open once the draft is complete.",
                    style = MaterialTheme.typography.bodySmall
                )
                !state.isOtherTeam && state.ownTeamId == team.id -> Text(
                    "This is your team.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun RosterRow(player: TradeAsset, onPlayerSelected: (Long) -> Unit) {
    Card(
        onClick = { player.playerId?.let(onPlayerSelected) },
        enabled = player.playerId != null,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = player.playerId?.let { id -> { PlayerAvatar(id, player.playerName.orEmpty()) } },
            headlineContent = { Text(player.playerName ?: "Player", fontWeight = FontWeight.SemiBold) },
            supportingContent = {
                RoleWithPowerUp(
                    role = (player.role ?: LineupRole.BENCH).roleLine,
                    powerUp = player.activePowerUps.firstOrNull()
                )
            }
        )
    }
}
