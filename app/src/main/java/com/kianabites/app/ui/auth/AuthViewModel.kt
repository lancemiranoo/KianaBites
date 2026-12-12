package com.kianabites.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.auth.AuthRepository
import com.kianabites.app.di.SupabaseConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val email: String = "",
    val isSignUp: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val configured: Boolean = SupabaseConfig.isConfigured,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun onEmail(value: String) = _state.update { it.copy(email = value.trim(), error = null) }
    fun toggleMode() = _state.update { it.copy(isSignUp = !it.isSignUp, error = null, info = null) }

    fun resendConfirmation() {
        val email = _state.value.email
        if (!EMAIL.matches(email)) {
            _state.update { it.copy(error = "Enter your email address first.") }
            return
        }
        _state.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            runCatching { auth.resendConfirmation(email) }
                .onSuccess { _state.update { it.copy(loading = false, info = "Sent! Open the new link on this phone.") } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message ?: "Couldn't send the email.") } }
        }
    }

    fun submit(password: String) {
        val s = _state.value
        val problem = when {
            !s.configured -> "Supabase is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties."
            !EMAIL.matches(s.email) -> "Enter a valid email address."
            password.length < 8 -> "Password must be at least 8 characters."
            else -> null
        }
        if (problem != null) {
            _state.update { it.copy(error = problem) }
            return
        }
        _state.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            runCatching {
                if (s.isSignUp) auth.signUp(s.email, password) else { auth.signIn(s.email, password); true }
            }.onSuccess { signedIn ->
                _state.update {
                    it.copy(
                        loading = false,
                        info = if (signedIn) null else "Check your inbox to confirm your email, then sign in.",
                        isSignUp = if (signedIn) it.isSignUp else false,
                    )
                }
            }.onFailure { e ->
                _state.update { it.copy(loading = false, error = e.message ?: "Something went wrong.") }
            }
        }
    }

    private companion object {
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
