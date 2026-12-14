package com.example.nbafantasy.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.nbafantasy.data.models.PowerUpType

/** "★ Shooting Boost" pill. Always one line; never wraps inside itself. */
@Composable
fun PowerUpBadge(type: PowerUpType, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier
    ) {
        Text(
            "★ ${type.displayName}",
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

/**
 * A player's lineup role followed by their active power-up. The badge sits beside the role when
 * there's room and moves to its own line when there isn't (e.g. next to action buttons).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleWithPowerUp(role: String, powerUp: PowerUpType?, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(role, maxLines = 1, modifier = Modifier.align(Alignment.CenterVertically))
        powerUp?.let { PowerUpBadge(it, Modifier.align(Alignment.CenterVertically)) }
    }
}
