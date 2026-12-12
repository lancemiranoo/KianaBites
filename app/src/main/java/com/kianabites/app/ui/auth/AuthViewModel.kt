package com.kianabites.app.ui.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.auth.AuthRepository
import com.kianabites.app.data.auth.UsernameSignInException
import com.kianabites.app.di.SupabaseConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    /** Sign-up only: where the confirmation link goes. */
    val email: String = "",
    /** Sign-in: the username (an email also works). Sign-up: the username to claim. */
    val username: String = "",
    val isSignUp: Boolean = false,
    val loading: Boolean = false,
    val emailError: String? = null,
    val usernameError: String? = null,
    val passwordError: String? = null,
    val confirmError: String? = null,
    /** A problem that isn't about one field, such as no connection. */
    val error: String? = null,
    val info: String? = null,
    /** Set on the create-account page once sign-up has sent a confirmation email. */
    val canResend: Boolean = false,
    /** Seconds until the resend button works again; 0 means ready. */
    val resendIn: Int = 0,
    val configured: Boolean = SupabaseConfig.isConfigured,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun onEmail(value: String) = _state.update {
        val email = value.trim()
        // A new address hasn't been sent a link, so the resend button no longer applies.
        if (email == it.email) it else it.copy(email = email, emailError = null, error = null, canResend = false)
    }

    fun onUsername(value: String) = _state.update {
        val name = value.trim()
        if (name == it.username) it else it.copy(username = name, usernameError = null, error = null)
    }

    fun clearPasswordErrors() = _state.update { it.copy(passwordError = null, confirmError = null, error = null) }

    fun toggleMode() {
        cooldown?.cancel()
        _state.update { AuthUiState(email = it.email, username = it.username, isSignUp = !it.isSignUp) }
    }

    private var cooldown: Job? = null

    /** Locks the resend button for [RESEND_COOLDOWN_S] seconds, counting down so the button can show it. */
    private fun startCooldown() {
        cooldown?.cancel()
        cooldown = viewModelScope.launch {
            for (s in RESEND_COOLDOWN_S downTo 1) {
                _state.update { it.copy(resendIn = s) }
                delay(1_000)
            }
            _state.update { it.copy(resendIn = 0) }
        }
    }

    fun resendConfirmation() {
        val s = _state.value
        if (!s.isSignUp || !s.canResend || s.resendIn > 0 || s.loading) return
        validateEmail(s.email)?.let { msg ->
            _state.update { it.copy(emailError = msg) }
            return
        }
        _state.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            runCatching { auth.resendConfirmation(s.email) }
                .onSuccess {
                    _state.update { it.copy(loading = false, info = "Sent again! Open the newest link on this phone.") }
                    startCooldown()
                }
                .onFailure { e ->
                    Log.w(TAG, "Auth request failed", e)
                    _state.update { it.copy(loading = false).withServerError(e) }
                }
        }
    }

    fun submit(password: String, confirm: String) {
        val s = _state.value
        if (!s.configured) {
            _state.update { it.copy(error = "Supabase isn't set up. Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties.") }
            return
        }
        val emailError = if (s.isSignUp) validateEmail(s.email) else null
        val usernameError = if (s.isSignUp) validateUsername(s.username) else validateLogin(s.username)
        val passwordError = validatePassword(password, s.isSignUp)
        val confirmError = if (s.isSignUp && passwordError == null && confirm != password) "Passwords don't match" else null
        if (emailError != null || usernameError != null || passwordError != null || confirmError != null) {
            _state.update {
                it.copy(emailError = emailError, usernameError = usernameError, passwordError = passwordError, confirmError = confirmError)
            }
            return
        }
        _state.update { it.copy(loading = true, error = null, info = null, canResend = false) }
        viewModelScope.launch {
            runCatching {
                if (s.isSignUp) {
                    if (!usernameFree(s.username)) throw UsernameTakenError()
                    auth.signUp(s.email, s.username, password)
                } else {
                    auth.signIn(s.username, password)
                    true
                }
            }.onSuccess { signedIn ->
                _state.update {
                    if (signedIn) {
                        it.copy(loading = false)
                    } else {
                        it.copy(
                            loading = false,
                            canResend = true,
                            info = "Almost there! Open the confirmation link we emailed to ${s.email}. It signs you in.",
                        )
                    }
                }
                if (!signedIn) startCooldown()
            }.onFailure { e ->
                Log.w(TAG, "Auth request failed", e)
                _state.update { it.copy(loading = false).withServerError(e) }
            }
        }
    }

    /**
     * Checks the name before the account is made. If the check itself fails (for example the
     * migration isn't run yet), carry on: the sign-up trigger skips a taken name and onboarding asks again.
     */
    private suspend fun usernameFree(name: String): Boolean =
        runCatching { auth.usernameAvailable(name) }
            .onFailure { Log.w(TAG, "Username check failed", it) }
            .getOrDefault(true)

    class UsernameTakenError : Exception("username_taken")

    companion object {
        private const val TAG = "KianaBites"
        const val RESEND_COOLDOWN_S = 60
        private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        private val USERNAME = Regex("^[A-Za-z0-9_.]{3,20}$")

        fun validateEmail(email: String): String? = when {
            email.isBlank() -> "Enter your email"
            !EMAIL.matches(email) -> "That doesn't look like an email address"
            else -> null
        }

        fun validateUsername(name: String): String? = when {
            name.isBlank() -> "Pick a username"
            !USERNAME.matches(name) -> "Use 3 to 20 letters, numbers, _ or ."
            else -> null
        }

        /** Sign-in takes a username, or an email for accounts made before usernames. */
        fun validateLogin(login: String): String? = when {
            login.isBlank() -> "Enter your username"
            "@" in login -> validateEmail(login)
            !USERNAME.matches(login) -> "Usernames are 3 to 20 letters, numbers, _ or ."
            else -> null
        }

        fun validatePassword(password: String, isSignUp: Boolean): String? = when {
            password.isEmpty() -> "Enter your password"
            isSignUp && password.length < 8 -> "Use at least 8 characters"
            isSignUp && (password.none { it.isLetter() } || password.none { it.isDigit() }) ->
                "Mix letters and numbers"
            else -> null
        }

        /** Maps Supabase auth errors to the field they belong to, in plain words. */
        fun AuthUiState.withServerError(e: Throwable): AuthUiState {
            if (e is UsernameTakenError) return copy(usernameError = "That username is taken. Try another one.")
            if (e is UsernameSignInException) {
                return when (e.code) {
                    "invalid_credentials" -> copy(passwordError = "Wrong username or password")
                    "email_not_confirmed" -> copy(usernameError = "Confirm your email first. Open the link we emailed you.")
                    "rate_limited" -> copy(error = "Too many tries. Wait a minute, then try again.")
                    "NOT_FOUND" -> copy(
                        error = "Username sign-in isn't set up on Supabase yet. Deploy the username-sign-in " +
                            "function, or sign in with your email for now.",
                    )
                    "jwt_required" -> copy(
                        error = "Username sign-in needs \"Enforce JWT verification\" turned off for the " +
                            "username-sign-in function in Supabase.",
                    )
                    else -> copy(error = "Something went wrong. Try again in a moment.")
                }
            }
            val msg = e.message.orEmpty().lowercase()
            return when {
                "invalid login credentials" in msg || "invalid_credentials" in msg ->
                    copy(passwordError = if (isSignUp) "Wrong email or password" else "Wrong username or password")
                "email not confirmed" in msg || "email_not_confirmed" in msg ->
                    copy(usernameError = "Confirm your email first. Open the link we emailed you.")
                "already registered" in msg || "user_already_exists" in msg || "already been registered" in msg ->
                    copy(emailError = "There's already an account with this email. Sign in with your username instead.")
                "password should" in msg || "weak_password" in msg ->
                    copy(passwordError = "That password is too weak. Try a longer one with letters and numbers.")
                "invalid" in msg && "email" in msg ->
                    copy(emailError = "Supabase didn't accept this email address")
                "rate limit" in msg || "over_email_send_rate_limit" in msg || "429" in msg ->
                    copy(error = "Too many tries. Wait a minute, then try again.")
                "unable to resolve host" in msg || "timeout" in msg || "failed to connect" in msg ->
                    copy(error = "Couldn't reach the server. Check your connection.")
                // Never show the raw text: supabase-kt puts the request URL and headers in it.
                else -> copy(error = "Something went wrong. Try again in a moment.")
            }
        }
    }
}
