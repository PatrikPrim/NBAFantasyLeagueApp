package com.example.nbafantasy.ui.auth

import androidx.lifecycle.viewModelScope
import com.example.nbafantasy.data.DataStoreManager
import com.example.nbafantasy.data.repository.LeaguePlayersRepository
import com.example.nbafantasy.network.RetrofitClient
import com.example.nbafantasy.ui.common.UiMessage
import com.example.nbafantasy.network.requests.AuthRequest
import com.example.nbafantasy.ui.mvi.MviViewModel
import kotlinx.coroutines.launch

class AuthViewModel(
    private val dataStoreManager: DataStoreManager
) : MviViewModel<AuthState, AuthIntent, AuthEffect>(AuthState()) {

    init {
        restoreSession()
    }

    override fun onIntent(intent: AuthIntent) {
        when (intent) {
            is AuthIntent.UsernameChanged -> reduce {
                copy(username = intent.value, error = null)
            }

            is AuthIntent.PasswordChanged -> reduce {
                copy(password = intent.value, error = null)
            }

            AuthIntent.ToggleAuthMode -> reduce {
                copy(isLoginMode = !isLoginMode, error = null)
            }

            AuthIntent.SubmitAuth -> {
                if (currentState.isLoginMode) login() else register()
            }

            AuthIntent.Logout -> logout()
        }
    }

    private fun restoreSession() {
        viewModelScope.launch {
            val token = dataStoreManager.getJwtToken()
            if (token.isNullOrBlank()) {
                reduce { copy(isCheckingSession = false, isAuthenticated = false) }
                return@launch
            }
            try {
                RetrofitClient.nbaApiService.getLeagues()
                reduce { copy(isCheckingSession = false, isAuthenticated = true) }
            } catch (_: Exception) {
                dataStoreManager.clearJwtToken()
                LeaguePlayersRepository.clear()
                reduce { copy(isCheckingSession = false, isAuthenticated = false) }
            }
        }
    }

    private fun login() {
        val username = currentState.username
        val password = currentState.password
        reduce { copy(isLoading = true, error = null) }

        viewModelScope.launch {
            try {
                val response = RetrofitClient.nbaApiService.login(
                    AuthRequest(username = username, password = password)
                )
                LeaguePlayersRepository.clear()
                dataStoreManager.saveJwtToken(response.jwt)
                reduce { copy(isAuthenticated = true, isLoading = false) }
            } catch (e: Exception) {
                reduce {
                    copy(
                        error = "Login failed: ${e.message}",
                        isLoading = false
                    )
                }
            }
        }
    }

    private fun register() {
        val username = currentState.username
        val password = currentState.password
        reduce { copy(isLoading = true, error = null) }

        viewModelScope.launch {
            try {
                RetrofitClient.nbaApiService.register(
                    AuthRequest(username = username, password = password)
                )
                reduce { copy(isLoading = false, isLoginMode = true) }
                sendEffect(AuthEffect.ShowMessage(UiMessage.Info("Account created! Please log in.")))
            } catch (e: Exception) {
                e.printStackTrace()
                reduce { copy(isLoading = false, error = "Failed: ${e.message}") }
            }
        }
    }

    private fun logout() {
        viewModelScope.launch {
            dataStoreManager.clearJwtToken()
            LeaguePlayersRepository.clear()
            reduce {
                AuthState(isCheckingSession = false, isAuthenticated = false)
            }
        }
    }
}