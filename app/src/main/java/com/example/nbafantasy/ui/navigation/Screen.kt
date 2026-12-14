package com.example.nbafantasy.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Standings : Screen("standings", "Standings", AppIcons.Leaderboard)
    object Draft : Screen("draft", "Draft", Icons.Default.Star)
    object Team : Screen("team", "Team", AppIcons.People)
    object Trades : Screen("trades", "Trades", AppIcons.SwapHoriz)
}