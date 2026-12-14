package com.example.nbafantasy.ui.player

import com.example.nbafantasy.data.models.PlayerStats

data class PlayerStatsState(
    val stats: PlayerStats? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

sealed interface PlayerStatsIntent {
    data object Load : PlayerStatsIntent
}

sealed interface PlayerStatsEffect
