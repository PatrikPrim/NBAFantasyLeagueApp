package com.example.nbafantasy.ui.player

import com.example.nbafantasy.data.models.LineupRole
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nbafantasy.data.models.ActivePowerUp
import com.example.nbafantasy.data.models.PlayerStats
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.ui.common.PlayerAvatar
import com.example.nbafantasy.ui.trades.ScreenTopBar
import java.util.Locale

@Composable
fun PlayerStatsScreen(
    leagueId: Long,
    playerId: Long,
    onBack: () -> Unit,
    viewModel: PlayerStatsViewModel = viewModel(
        key = "player_stats_${leagueId}_$playerId",
        factory = PlayerStatsViewModelFactory(leagueId, playerId)
    )
) {
    val state by viewModel.state.collectAsState()
    PlayerStatsContent(state = state, onIntent = viewModel::onIntent, onBack = onBack)
}

@Composable
internal fun PlayerStatsContent(
    state: PlayerStatsState,
    onIntent: (PlayerStatsIntent) -> Unit,
    onBack: () -> Unit
) {
    val stats = state.stats

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = stats?.fullName ?: "Player",
            subtitle = stats?.let(::rosterLine),
            onBack = onBack
        )
        if (state.isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.error?.let { message ->
                item(key = "error") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onIntent(PlayerStatsIntent.Load) }) { Text("Retry") }
                    }
                }
            }
            if (stats != null) {
                item(key = "headshot") {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PlayerAvatar(stats.playerId, stats.fullName, size = 128.dp)
                    }
                }
                item(key = "fantasy") { FantasyPointsCard(stats) }
                item(key = "averages") { AveragesCard(stats) }
                item(key = "power-ups") { PowerUpsCard(stats) }
            }
        }
    }
}

internal fun rosterLine(stats: PlayerStats): String {
    val team = stats.fantasyTeamName ?: return "Undrafted in this league"
    val role = (stats.role ?: LineupRole.BENCH).displayName
    return "${if (stats.myPlayer) "Your team" else team} • $role"
}

@Composable
private fun FantasyPointsCard(stats: PlayerStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Fantasy points earned", style = MaterialTheme.typography.labelLarge)
            Text(
                stats.fantasyPointsEarned?.let(::oneDecimal) ?: "—",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )
            val caption = when {
                stats.fantasyTeamName == null -> "Not on a team in this league."
                stats.scoringStartDate == null -> "Scoring starts once the draft is complete."
                else -> "Scored for ${stats.fantasyTeamName}. League scoring began ${shortDate(stats.scoringStartDate)}."
            }
            Text(caption, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AveragesCard(stats: PlayerStats) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Season averages",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${stats.gamesPlayed} ${if (stats.gamesPlayed == 1) "game" else "games"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (stats.gamesPlayed == 0) {
                Text("No games played yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(modifier = Modifier.fillMaxWidth()) {
                    StatTile("PTS", stats.pointsPerGame, Modifier.weight(1f))
                    StatTile("REB", stats.reboundsPerGame, Modifier.weight(1f))
                    StatTile("AST", stats.assistsPerGame, Modifier.weight(1f))
                    StatTile("STL", stats.stealsPerGame, Modifier.weight(1f))
                    StatTile("BLK", stats.blocksPerGame, Modifier.weight(1f))
                }
                Text(
                    "${oneDecimal(stats.fantasyPointsPerGame)} fantasy points per game before starter and power-up bonuses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: Double, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(oneDecimal(value), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PowerUpsCard(stats: PlayerStats) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Active power-ups", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (stats.activePowerUps.isEmpty()) {
                Text("No active power-ups.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            stats.activePowerUps.forEach { PowerUpRow(it, stats.role ?: LineupRole.BENCH) }
        }
    }
}

@Composable
private fun PowerUpRow(powerUp: ActivePowerUp, role: LineupRole) {
    val warning = when {
        role == LineupRole.RESERVE -> "Reserves don't score, so this has no effect until they move up."
        powerUp.type == PowerUpType.MVP && role != LineupRole.STARTER -> "Only boosts while in the starters."
        powerUp.type == PowerUpType.SIXTH_MAN && role != LineupRole.BENCH -> "Only boosts while on the bench."
        else -> null
    }
    Column {
        Text("★ ${powerUp.type.displayName}", fontWeight = FontWeight.SemiBold)
        Text(powerUp.type.description, style = MaterialTheme.typography.bodySmall)
        Text(
            "Boosts games ${shortDate(powerUp.firstGameDate)} – ${shortDate(powerUp.lastGameDate)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        warning?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

private fun oneDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "2026-12-13" -> "Dec 13" (java.time isn't available on minSdk 25). */
internal fun shortDate(isoDate: String): String {
    val parts = isoDate.split("-")
    val month = parts.getOrNull(1)?.toIntOrNull()?.let { MONTHS.getOrNull(it - 1) }
    val day = parts.getOrNull(2)?.toIntOrNull()
    return if (month != null && day != null) "$month $day" else isoDate
}
