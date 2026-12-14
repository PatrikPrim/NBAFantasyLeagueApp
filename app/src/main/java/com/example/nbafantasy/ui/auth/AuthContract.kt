package com.example.nbafantasy.ui.auth

import com.example.nbafantasy.ui.common.UiMessage

data class AuthState(
    val username: String = "",
    val password: String = "",
    val isLoginMode: Boolean = true,
    val isLoading: Boolean = false,
    val isCheckingSession: Boolean = true,
    val error: String? = null,
    val isAuthenticated: Boolean = false
)

sealed interface AuthIntent {
    data class UsernameChanged(val value: String) : AuthIntent
    data class PasswordChanged(val value: String) : AuthIntent
    data object ToggleAuthMode : AuthIntent
    data object SubmitAuth : AuthIntent
    data object Logout : AuthIntent
}

sealed interface AuthEffect {
    data class ShowMessage(val message: UiMessage) : AuthEffect
}
