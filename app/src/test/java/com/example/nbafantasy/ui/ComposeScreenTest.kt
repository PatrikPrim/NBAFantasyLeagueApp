package com.example.nbafantasy.ui

import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.test.FakeImageLoaderEngine
import com.example.nbafantasy.ui.common.LocalSnackbarController
import com.example.nbafantasy.ui.common.rememberSnackbarController
import com.example.nbafantasy.ui.theme.NBAFantasyTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Base for Compose UI tests that run on the JVM through Robolectric.
 *
 * Screens are rendered from their stateless `...Content(state, onIntent)` composables, so each
 * test sets up a state, checks what is shown, and checks which intents taps and typing send.
 */
@RunWith(RobolectricTestRunner::class)
abstract class ComposeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    /** Every intent the screen sent, in order. */
    protected val intents = mutableListOf<Any>()

    @OptIn(ExperimentalCoilApi::class)
    @Before
    fun useFakeHeadshots() {
        // Headshots "load" instantly from memory instead of the NBA CDN.
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val engine = FakeImageLoaderEngine.Builder().default(ColorDrawable(0xFF1D428A.toInt())).build()
        Coil.setImageLoader(ImageLoader.Builder(context).components { add(engine) }.build())
    }

    @After
    fun resetHeadshots() {
        Coil.reset()
    }

    /** Renders [content] the way the app does: NBA theme plus a snackbar controller. */
    protected fun show(content: @Composable () -> Unit) {
        compose.setContent {
            NBAFantasyTheme(darkTheme = false) {
                CompositionLocalProvider(LocalSnackbarController provides rememberSnackbarController()) {
                    content()
                }
            }
        }
    }
}
