package com.example.nbafantasy.ui.standings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

@Composable
fun StandingsScreen(
    leagueId: Long,
    onTeamSelected: (Long) -> Unit,
    viewModel: StandingsViewModel = viewModel(
        key = "standings_$leagueId",
        factory = StandingsViewModelFactory(leagueId)
    )
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(leagueId) {
        viewModel.onIntent(StandingsIntent.LoadStandings)
    }

    StandingsContent(
        state = state,
        onIntent = viewModel::onIntent,
        onTeamSelected = onTeamSelected
    )
}

@Composable
private fun StandingsContent(
    state: StandingsState,
    onIntent: (StandingsIntent) -> Unit,
    onTeamSelected: (Long) -> Unit
) {
    if (state.isLoading && state.standings.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (state.error != null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "Error: ${state.error}", color = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = { onIntent(StandingsIntent.Retry) }) {
                    Text("Retry")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Text("Rank", fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.5f))
                Text("Team Name", fontWeight = FontWeight.Bold, modifier = Modifier.weight(2f))
                Text(
                    "Score",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            HorizontalDivider()
        }

        itemsIndexed(state.standings) { index, entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTeamSelected(entry.teamId) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "${index + 1}.", modifier = Modifier.weight(0.5f))

                Column(modifier = Modifier.weight(2f)) {
                    Text(text = entry.teamName, fontWeight = FontWeight.SemiBold)
                    Text(text = "Owner: ${entry.ownerName}", style = MaterialTheme.typography.labelSmall)
                }

                Text(
                    text = String.format(Locale.US, "%.1f", entry.totalScore),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            HorizontalDivider()
        }
    }
}