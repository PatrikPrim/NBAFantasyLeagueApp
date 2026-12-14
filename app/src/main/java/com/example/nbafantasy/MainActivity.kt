package com.example.nbafantasy

import com.example.nbafantasy.data.models.League
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.nbafantasy.data.models.DraftStatus
import com.example.nbafantasy.ui.MainAppContainer
import com.example.nbafantasy.ui.auth.AuthIntent
import com.example.nbafantasy.ui.auth.AuthViewModel
import com.example.nbafantasy.ui.auth.AuthViewModelFactory
import com.example.nbafantasy.ui.auth.LoginScreen
import com.example.nbafantasy.ui.common.LocalSnackbarController
import com.example.nbafantasy.ui.common.rememberSnackbarController
import com.example.nbafantasy.ui.leagues.LeaguesScreen
import com.example.nbafantasy.ui.theme.NBAFantasyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val viewModel: AuthViewModel by viewModels { AuthViewModelFactory(applicationContext) }

        setContent {
            val state by viewModel.state.collectAsState()

            NBAFantasyTheme {
              val snackbarController = rememberSnackbarController()
              CompositionLocalProvider(LocalSnackbarController provides snackbarController) {
                when {
                    state.isCheckingSession -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    !state.isAuthenticated -> {
                        LoginScreen(viewModel = viewModel)
                    }

                    else -> {
                        AuthenticatedAppNavigation(
                            onLogout = { viewModel.onIntent(AuthIntent.Logout) }
                        )
                    }
                }
              }
            }
        }
    }
}

@Composable
private fun AuthenticatedAppNavigation(
    onLogout: () -> Unit
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "leagues"
    ) {
        composable("leagues") {
            LeaguesScreen(
                onLeagueSelected = { league -> navController.navigate(leagueRoute(league)) },
                onLogout = onLogout
            )
        }

        composable(
            route = "league/{leagueId}/{leagueName}?draftStatus={draftStatus}",
            arguments = listOf(
                navArgument("leagueId") { type = NavType.LongType },
                navArgument("leagueName") { type = NavType.StringType },
                navArgument("draftStatus") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val leagueId = backStackEntry.arguments?.getLong("leagueId") ?: 1L
            val leagueName = backStackEntry.arguments?.getString("leagueName") ?: "League"
            val draftStatus = backStackEntry.arguments?.getString("draftStatus")
                ?.let { name -> DraftStatus.entries.find { it.name == name } }

            MainAppContainer(
                leagueId = leagueId,
                leagueName = leagueName,
                initialDraftStatus = draftStatus,
                onBackToLeagues = { navController.popBackStack() },
                // Switch straight to another league; Back still returns to the league list.
                onOpenLeague = { league ->
                    navController.navigate(leagueRoute(league)) { popUpTo("leagues") }
                }
            )
        }
    }
}

private fun leagueRoute(league: League): String {
    val encodedName = Uri.encode(league.name)
    val status = league.draftStatus?.name.orEmpty()
    return "league/${league.id}/$encodedName?draftStatus=$status"
}
