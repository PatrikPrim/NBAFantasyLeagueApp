package com.example.nbafantasy.ui.leagues

import com.example.nbafantasy.ui.common.rememberMillisLeft
import com.example.nbafantasy.ui.common.formatClock
import kotlinx.coroutines.delay
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import com.example.nbafantasy.ui.theme.nbaTopAppBarColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.data.models.League
import com.example.nbafantasy.ui.common.AppSnackbarHost
import com.example.nbafantasy.ui.common.LocalSnackbarController

@Composable
fun LeaguesScreen(
    onLeagueSelected: (League) -> Unit,
    onLogout: () -> Unit,
    viewModel: LeaguesViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbar = LocalSnackbarController.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LeaguesEffect.ShowMessage -> snackbar.show(effect.message)
                is LeaguesEffect.NavigateToLeague -> onLeagueSelected(effect.league)
                LeaguesEffect.NavigateToLogin -> onLogout()
            }
        }
    }

    // Keep draft status and "your pick" current while the list is on screen (also refreshes it
    // when coming back from a league).
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.onIntent(LeaguesIntent.PollLeagues)
                delay(TURN_POLL_INTERVAL_MS)
            }
        }
    }

    LeaguesContent(
        state = state,
        onIntent = viewModel::onIntent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LeaguesContent(
    state: LeaguesState,
    onIntent: (LeaguesIntent) -> Unit
) {
    Scaffold(
        snackbarHost = { AppSnackbarHost() },
        topBar = {
            TopAppBar(
                title = { Text("NBA Fantasy Leagues") },
                colors = nbaTopAppBarColors(),
                actions = {
                    IconButton(onClick = { onIntent(LeaguesIntent.LoadLeagues) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh leagues")
                    }
                    IconButton(onClick = { onIntent(LeaguesIntent.LogoutClicked) }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Log out")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onIntent(LeaguesIntent.OpenCreateDialog) },
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create League")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "My Leagues",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (state.myLeagues.isEmpty() && !state.isLoading) {
                    item {
                        Text(
                            text = "You haven't joined any leagues yet. Create one with + or join an available league below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(state.myLeagues, key = { "my_${it.id}" }) { league ->
                        val myTurn = league.myTurnToPick
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onIntent(LeaguesIntent.SelectLeague(league)) },
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = if (myTurn) {
                                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                            } else {
                                CardDefaults.cardColors()
                            }
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                overlineContent = if (myTurn) {
                                    { YourPickLabel(state.pickDeadlines[league.id]) }
                                } else null,
                                headlineContent = {
                                    Text(league.name, fontWeight = FontWeight.SemiBold)
                                },
                                supportingContent = {
                                    Text(
                                        "Team: ${league.myTeamName ?: "-"} • ${league.currentTeams}/${league.maxTeams} teams" +
                                            (league.draftStatus?.let { " • ${it.displayName}" } ?: "")
                                    )
                                },
                                trailingContent = {
                                    FilledTonalButton(
                                        onClick = { onIntent(LeaguesIntent.SelectLeague(league)) }
                                    ) {
                                        Text("Open")
                                    }
                                }
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Available Leagues",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (state.availableLeagues.isEmpty() && !state.isLoading) {
                    item {
                        Text(
                            text = "No other leagues available to join right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(state.availableLeagues, key = { "avail_${it.id}" }) { league ->
                        val draftStarted = league.draftStatus != null && league.draftStatus != DraftStatus.PRE_DRAFT
                        val isFull = league.currentTeams >= league.maxTeams
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            ListItem(
                                headlineContent = {
                                    Text(league.name, fontWeight = FontWeight.SemiBold)
                                },
                                supportingContent = {
                                    Text(
                                        "${league.currentTeams}/${league.maxTeams} teams" +
                                            (league.draftStatus?.let { " • ${it.displayName}" } ?: "")
                                    )
                                },
                                trailingContent = {
                                    Button(
                                        onClick = { onIntent(LeaguesIntent.OpenJoinDialog(league)) },
                                        enabled = league.isOpenToJoin && !state.isSubmitting
                                    ) {
                                        Text(
                                            when {
                                                draftStarted -> "Closed"
                                                isFull -> "Full"
                                                else -> "Join"
                                            }
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.showCreateDialog) {
        CreateLeagueDialog(
            state = state,
            onIntent = onIntent
        )
    }

    state.leagueToJoin?.let { targetLeague ->
        JoinLeagueDialog(
            league = targetLeague,
            teamName = state.joinTeamName,
            isSubmitting = state.isSubmitting,
            error = state.dialogError,
            onIntent = onIntent
        )
    }
}

/** "YOUR PICK • 3:12 LEFT" on a league card. */
@Composable
private fun YourPickLabel(deadlineElapsedMillis: Long?) {
    val timeLeft = deadlineElapsedMillis?.let { " • ${formatClock(rememberMillisLeft(it))} left" } ?: ""
    Text(
        "Your pick$timeLeft",
        color = MaterialTheme.colorScheme.tertiary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun CreateLeagueDialog(
    state: LeaguesState,
    onIntent: (LeaguesIntent) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onIntent(LeaguesIntent.DismissCreateDialog) },
        title = { Text("Create League") },
        text = { CreateLeagueForm(state = state, onIntent = onIntent) },
        confirmButton = {
            Button(
                onClick = { onIntent(LeaguesIntent.SubmitCreateLeague) },
                enabled = state.isCreateFormValid && !state.isSubmitting
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onIntent(LeaguesIntent.DismissCreateDialog) },
                enabled = !state.isSubmitting
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun JoinLeagueDialog(
    league: League,
    teamName: String,
    isSubmitting: Boolean,
    error: String?,
    onIntent: (LeaguesIntent) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onIntent(LeaguesIntent.DismissJoinDialog) },
        title = { Text("Join ${league.name}") },
        text = { JoinLeagueForm(league = league, teamName = teamName, error = error, onIntent = onIntent) },
        confirmButton = {
            Button(
                onClick = { onIntent(LeaguesIntent.SubmitJoinLeague) },
                enabled = teamName.isNotBlank() && !isSubmitting
            ) {
                Text("Join")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onIntent(LeaguesIntent.DismissJoinDialog) },
                enabled = !isSubmitting
            ) {
                Text("Cancel")
            }
        }
    )
}

/** The Create League dialog's fields; separate so tests can render them outside a dialog window. */
@Composable
internal fun CreateLeagueForm(state: LeaguesState, onIntent: (LeaguesIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = state.createLeagueName,
            onValueChange = { onIntent(LeaguesIntent.CreateLeagueNameChanged(it)) },
            label = { Text("League Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = state.createMaxTeams,
            onValueChange = { onIntent(LeaguesIntent.CreateMaxTeamsChanged(it)) },
            label = { Text("Max Teams (2-30)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = state.createTeamName,
            onValueChange = { onIntent(LeaguesIntent.CreateTeamNameChanged(it)) },
            label = { Text("Your Team Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        state.dialogError?.let { DialogError(it) }
    }
}

/** The Join League dialog's fields; separate so tests can render them outside a dialog window. */
@Composable
internal fun JoinLeagueForm(league: League, teamName: String, error: String?, onIntent: (LeaguesIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Create your team to join this league (${league.currentTeams}/${league.maxTeams} teams).")
        OutlinedTextField(
            value = teamName,
            onValueChange = { onIntent(LeaguesIntent.JoinTeamNameChanged(it)) },
            label = { Text("Your Team Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        error?.let { DialogError(it) }
    }
}

@Composable
private fun DialogError(message: String) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall
    )
}
