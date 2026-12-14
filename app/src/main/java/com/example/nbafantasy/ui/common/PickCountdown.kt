package com.example.nbafantasy.ui.common

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * Converts the server's "time remaining" into a deadline on the [SystemClock.elapsedRealtime]
 * timeline, so countdowns don't depend on the phone's wall clock being right.
 */
fun pickDeadlineFrom(millisRemaining: Long?): Long? =
    millisRemaining?.let { SystemClock.elapsedRealtime() + it }

/** Milliseconds left until [deadlineElapsedMillis], re-read every quarter second. */
@Composable
fun rememberMillisLeft(deadlineElapsedMillis: Long): Long {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(deadlineElapsedMillis) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(250)
        }
    }
    return (deadlineElapsedMillis - now).coerceAtLeast(0)
}

/** "4:07"; rounds up so it only shows 0:00 once time has really run out. */
fun formatClock(millisLeft: Long): String {
    val seconds = ((millisLeft + 999) / 1000).toInt()
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
