package com.example.nbafantasy.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Player IDs are the NBA's own person IDs, so headshots come straight from the NBA CDN.
 * Unknown IDs get the CDN's generic silhouette rather than an error.
 */
fun headshotUrl(playerId: Long, large: Boolean = false): String {
    val size = if (large) "1040x760" else "260x190"
    return "https://cdn.nba.com/headshots/nba/latest/$size/$playerId.png"
}

/**
 * Round player headshot. The player's initials sit underneath, so they show while the image
 * loads and stay visible if it can't load (e.g. offline).
 */
@Composable
fun PlayerAvatar(
    playerId: Long,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val context = LocalContext.current
    val large = size > 96.dp
    val request = remember(playerId, large) {
        ImageRequest.Builder(context)
            .data(headshotUrl(playerId, large))
            .crossfade(true)
            .build()
    }
    var imageLoaded by remember(playerId, large) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        // Headshots have transparent backgrounds, so the initials must go once the image is in.
        if (!imageLoaded) {
            Text(
                initials(name),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.36f).sp
            )
        }
        AsyncImage(
            model = request,
            contentDescription = name,
            // Headshots are landscape with the face near the top.
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            onLoading = { imageLoaded = false },
            onSuccess = { imageLoaded = true },
            onError = { imageLoaded = false },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private val NAME_SUFFIXES = setOf("JR.", "JR", "SR.", "SR", "II", "III", "IV", "V")

/** "LeBron James" -> "LJ"; suffixes are skipped, so "Tim Hardaway Jr." -> "TH". */
internal fun initials(name: String): String =
    name.split(" ")
        .filter { it.isNotEmpty() && it.uppercase() !in NAME_SUFFIXES }
        .let { words -> listOfNotNull(words.firstOrNull(), words.drop(1).lastOrNull()) }
        .joinToString("") { it.first().uppercase() }
