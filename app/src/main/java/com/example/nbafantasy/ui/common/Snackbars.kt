package com.example.nbafantasy.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A one-off message for the user, delivered by ViewModels as an effect and shown as a snackbar. */
sealed interface UiMessage {
    val text: String

    data class Info(override val text: String) : UiMessage
    data class Error(override val text: String) : UiMessage
}

private class AppSnackbarVisuals(val uiMessage: UiMessage) : SnackbarVisuals {
    override val message: String get() = uiMessage.text
    override val actionLabel: String? get() = null
    override val withDismissAction: Boolean get() = uiMessage is UiMessage.Error
    override val duration: SnackbarDuration
        get() = if (uiMessage is UiMessage.Error) SnackbarDuration.Long else SnackbarDuration.Short
}

/**
 * App-wide snackbar entry point. Messages are launched in an activity-level scope, so they
 * survive the screen that sent them navigating away (e.g. "Trade offer sent" + back).
 */
@Stable
class SnackbarController internal constructor(
    val hostState: SnackbarHostState,
    private val scope: CoroutineScope
) {
    fun show(message: UiMessage) {
        scope.launch {
            // The newest message wins instead of queuing behind an older one.
            hostState.currentSnackbarData?.dismiss()
            hostState.showSnackbar(AppSnackbarVisuals(message))
        }
    }
}

val LocalSnackbarController = staticCompositionLocalOf<SnackbarController> {
    error("No SnackbarController provided; wrap the UI in CompositionLocalProvider(LocalSnackbarController ...)")
}

@Composable
fun rememberSnackbarController(): SnackbarController {
    val hostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    return remember(hostState, scope) { SnackbarController(hostState, scope) }
}

/** Snackbar host for a top-level Scaffold; errors get the error color scheme. */
@Composable
fun AppSnackbarHost(modifier: Modifier = Modifier) {
    SnackbarHost(hostState = LocalSnackbarController.current.hostState, modifier = modifier) { data ->
        val isError = (data.visuals as? AppSnackbarVisuals)?.uiMessage is UiMessage.Error
        Snackbar(
            snackbarData = data,
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else SnackbarDefaults.color,
            contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else SnackbarDefaults.contentColor,
            dismissActionContentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer
            else SnackbarDefaults.dismissActionContentColor
        )
    }
}
