package com.example.nbafantasy.ui.auth

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.nbafantasy.ui.ComposeScreenTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LoginScreenTest : ComposeScreenTest() {

    private fun showLogin(state: AuthState) = show {
        LoginContent(state = state, onIntent = { intents += it })
    }

    @Test
    fun typingAndLoggingInSendIntents() {
        // Fields are controlled by state, so feed typing back in like the view model does.
        var state by mutableStateOf(AuthState(isCheckingSession = false))
        show {
            LoginContent(state = state, onIntent = { intent ->
                intents += intent
                when (intent) {
                    is AuthIntent.UsernameChanged -> state = state.copy(username = intent.value)
                    is AuthIntent.PasswordChanged -> state = state.copy(password = intent.value)
                    else -> {}
                }
            })
        }

        compose.onNodeWithText("Fantasy NBA Login").assertExists()
        compose.onNodeWithText("Username").performTextInput("patrik")
        compose.onNodeWithText("Password").performTextInput("secret")
        compose.onNodeWithText("Log In").performClick()

        assertEquals(
            listOf(AuthIntent.UsernameChanged("patrik"), AuthIntent.PasswordChanged("secret"), AuthIntent.SubmitAuth),
            intents
        )
    }

    @Test
    fun passwordIsMasked() {
        showLogin(AuthState(isCheckingSession = false, password = "secret"))

        compose.onNodeWithText("secret").assertDoesNotExist()
    }

    @Test
    fun registerModeChangesTheWording() {
        showLogin(AuthState(isCheckingSession = false, isLoginMode = false))

        compose.onNodeWithText("Create Account").assertExists()
        compose.onNodeWithText("Sign Up").assertExists()
        compose.onNodeWithText("Already have an account? Log In").performClick()

        assertEquals(listOf(AuthIntent.ToggleAuthMode), intents)
    }

    @Test
    fun whileLoadingTheSubmitButtonIsReplacedBySpinner() {
        showLogin(AuthState(isCheckingSession = false, isLoading = true))

        compose.onNodeWithText("Log In").assertDoesNotExist()
    }

    @Test
    fun errorsAreShownUnderTheForm() {
        showLogin(AuthState(isCheckingSession = false, error = "Invalid username or password"))

        compose.onNodeWithText("Invalid username or password").assertExists()
    }
}
