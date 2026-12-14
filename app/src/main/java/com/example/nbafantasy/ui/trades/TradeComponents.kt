package com.example.nbafantasy.ui.trades

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.nbafantasy.data.models.PowerUpType
import com.example.nbafantasy.data.models.TradeAsset
import com.example.nbafantasy.data.models.TradeAssetType
import com.example.nbafantasy.data.models.TradeStatus
import java.util.Locale

// Small building blocks shared by the trade-related screens.

internal fun formatScore(score: Double): String = String.format(Locale.US, "%.1f", score)

internal fun TradeAsset.label(): String = when (type) {
    TradeAssetType.PLAYER -> playerName ?: "Player"
    TradeAssetType.POWER_UP -> "${quantity.toInt()}× ${powerUpType?.displayName ?: "power-up"}"
    TradeAssetType.POINTS -> "${quantity.toInt()} pts"
}

/** Back/close row used at the top of the trade screens (they sit inside the league scaffold). */
@Composable
internal fun ScreenTopBar(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    useCloseIcon: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = if (useCloseIcon) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = if (useCloseIcon) "Cancel" else "Back"
            )
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun SectionTitle(title: String, count: Int? = null, modifier: Modifier = Modifier) {
    Row(modifier = modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        count?.let {
            Text(
                "  $it",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** A compact pill for one trade asset; color hints at the asset kind. */
@Composable
internal fun AssetChip(text: String, type: TradeAssetType? = null, onClick: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (type) {
        TradeAssetType.POWER_UP -> colors.tertiaryContainer to colors.onTertiaryContainer
        TradeAssetType.POINTS -> colors.primaryContainer to colors.onPrimaryContainer
        else -> colors.secondaryContainer to colors.onSecondaryContainer
    }
    val label: @Composable () -> Unit = {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
    if (onClick != null) {
        Surface(onClick = onClick, shape = MaterialTheme.shapes.small, color = container, contentColor = content) { label() }
    } else {
        Surface(shape = MaterialTheme.shapes.small, color = container, contentColor = content) { label() }
    }
}

@Composable
internal fun TradeStatusChip(status: TradeStatus) {
    val colors = MaterialTheme.colorScheme
    val (label, container, content) = when (status) {
        TradeStatus.PENDING -> Triple("Pending", colors.secondaryContainer, colors.onSecondaryContainer)
        TradeStatus.ACCEPTED -> Triple("Accepted", colors.primaryContainer, colors.onPrimaryContainer)
        TradeStatus.DECLINED -> Triple("Declined", colors.surfaceVariant, colors.onSurfaceVariant)
        TradeStatus.WITHDRAWN -> Triple("Withdrawn", colors.surfaceVariant, colors.onSurfaceVariant)
        TradeStatus.EXPIRED -> Triple("Expired", colors.surfaceVariant, colors.onSurfaceVariant)
    }
    Surface(shape = MaterialTheme.shapes.small, color = container, contentColor = content) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun MutedText(text: String, modifier: Modifier = Modifier) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

/** Parses the backend's UTC instants ("2026-12-13T22:43:43.104545Z"); java.time needs API 26. */
internal fun parseUtcMillis(isoInstant: String): Long? = runCatching {
    val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
        timeZone = java.util.TimeZone.getTimeZone("UTC")
    }
    format.parse(isoInstant.take(19))?.time
}.getOrNull()

/** "Expires in 6 days" / "Expires in 5 h" / "Expires in 12 min" / "Expiring now". */
internal fun expiryLabel(expiresAt: String, nowMillis: Long = System.currentTimeMillis()): String {
    val expiresMillis = parseUtcMillis(expiresAt) ?: return "Expires within 7 days"
    val minutes = (expiresMillis - nowMillis) / 60_000
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes <= 0 -> "Expiring now"
        days >= 1 -> "Expires in $days ${if (days == 1L) "day" else "days"}"
        hours >= 1 -> "Expires in $hours h"
        else -> "Expires in $minutes min"
    }
}
