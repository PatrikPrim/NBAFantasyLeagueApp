package com.example.nbafantasy.ui

import com.example.nbafantasy.ui.leagues.OtherLeagueTurnBanner
import com.example.nbafantasy.data.models.League
import androidx.compose.foundation.layout.Column
import com.example.nbafantasy.ui.theme.nbaTopAppBarColors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.ui.common.AppSnackbarHost
import com.example.nbafantasy.ui.common.LocalSnackbarController
import com.example.nbafantasy.ui.common.UiMessage
import com.example.nbafantasy.ui.draft.DraftScreen
import com.example.nbafantasy.ui.navigation.Screen
import com.example.nbafantasy.ui.player.PlayerStatsScreen
import com.example.nbafantasy.ui.standings.StandingsScreen
import com.example.nbafantasy.ui.team.TeamScreen
import com.example.nbafantasy.ui.trades.TeamDetailScreen
import com.example.nbafantasy.ui.trades.TradeComposeScreen
import com.example.nbafantasy.ui.trades.TradesScreen

/**
 * A league has two stages. Until the draft is complete only the draft screen is shown; once it is
 * complete the draft can't change anything, so the league switches to Standings / Team / Trades.
 *
 * [initialDraftStatus] comes from the leagues list and may be stale; the draft screen polls the
 * server and reports completion, so a stale "not complete" corrects itself within seconds.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContainer(
    leagueId: Long,
    leagueName: String,
    initialDraftStatus: DraftStatus?,
    onBackToLeagues: () -> Unit,
    onOpenLeague: (League) -> Unit
) {
    var draftComplete by rememberSaveable(leagueId) {
        mutableStateOf(initialDraftStatus == DraftStatus.COMPLETED)
    }
    // When the draft finishes while the user watches, land on their new roster.
    var tabsStartRoute by rememberSaveable(leagueId) { mutableStateOf(Screen.Standings.route) }
    val snackbar = LocalSnackbarController.current
    val navController = rememberNavController()

    Scaffold(
        snackbarHost = { AppSnackbarHost() },
        topBar = {
            TopAppBar(
                title = { Text(leagueName) },
                colors = nbaTopAppBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBackToLeagues) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to leagues"
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (draftComplete) LeagueBottomBar(navController)
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {
            // It's the user's pick in another league: don't let that clock run out unnoticed.
            OtherLeagueTurnBanner(currentLeagueId = leagueId, onOpenLeague = onOpenLeague)
            Box(modifier = Modifier.weight(1f)) {
                if (draftComplete) {
                    LeagueNavHost(navController = navController, leagueId = leagueId, startRoute = tabsStartRoute)
                } else {
                    DraftScreen(
                        leagueId = leagueId,
                        onDraftCompleted = {
                            if (!draftComplete) {
                                tabsStartRoute = Screen.Team.route
                                draftComplete = true
                                snackbar.show(UiMessage.Info("The draft is complete! Trades are now open."))
                            }
                        }
                    )
                }
            }
        }
    }
}

private val LEAGUE_TABS = listOf(Screen.Standings, Screen.Team, Screen.Trades)

@Composable
private fun LeagueBottomBar(navController: NavHostController) {
    NavigationBar {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        LEAGUE_TABS.forEach { screen ->
            NavigationBarItem(
                icon = { Icon(screen.icon, contentDescription = null) },
                label = { Text(screen.title) },
                selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                onClick = {
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}

/** Post-draft screens: the tabs plus the detail screens reached from them. */
@Composable
private fun LeagueNavHost(navController: NavHostController, leagueId: Long, startRoute: String) {
    NavHost(
        navController = navController,
        startDestination = startRoute
    ) {
        composable(Screen.Standings.route) {
            StandingsScreen(
                leagueId = leagueId,
                onTeamSelected = { teamId -> navController.navigate("team-detail/$teamId") }
            )
        }
        composable(Screen.Team.route) {
            TeamScreen(
                leagueId = leagueId,
                onPlayerSelected = { playerId -> navController.navigate("player/$playerId") }
            )
        }
        composable("player/{playerId}") { entry ->
            val playerId = entry.arguments?.getString("playerId")?.toLongOrNull() ?: return@composable
            PlayerStatsScreen(
                leagueId = leagueId,
                playerId = playerId,
                onBack = { navController.popBackStack() }
            )
        }
        composable("team-detail/{teamId}") { entry ->
            val teamId = entry.arguments?.getString("teamId")?.toLongOrNull() ?: return@composable
            TeamDetailScreen(
                leagueId = leagueId,
                teamId = teamId,
                onBack = { navController.popBackStack() },
                onOfferTrade = { navController.navigate("trade-compose/$teamId") },
                onPlayerSelected = { playerId -> navController.navigate("player/$playerId") }
            )
        }
        composable("trade-compose/{teamId}") { entry ->
            val teamId = entry.arguments?.getString("teamId")?.toLongOrNull() ?: return@composable
            TradeComposeScreen(
                leagueId = leagueId,
                receivingTeamId = teamId,
                onBack = { navController.popBackStack() },
                onTradeSent = { navController.popBackStack() }
            )
        }
        composable(Screen.Trades.route) {
            TradesScreen(
                leagueId = leagueId,
                onNewOffer = { teamId -> navController.navigate("trade-compose/$teamId") },
                onPlayerSelected = { playerId -> navController.navigate("player/$playerId") }
            )
        }
    }
}
