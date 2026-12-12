package com.kianabites.app.data.auth

import com.kianabites.app.AuthLinks
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class SessionState { Loading, SignedOut, SignedIn }

@Singleton
class AuthRepository @Inject constructor(
    private val supabase: SupabaseClient,
) {
    val sessionState: Flow<SessionState> = supabase.auth.sessionStatus.map { status ->
        when (status) {
            is SessionStatus.Authenticated -> SessionState.SignedIn
            is SessionStatus.NotAuthenticated -> SessionState.SignedOut
            is SessionStatus.Initializing -> SessionState.Loading
            // A failed token refresh usually means no network; keep the user in the app (offline-first).
            else -> SessionState.SignedIn
        }
    }

    val currentEmail: String?
        get() = supabase.auth.currentUserOrNull()?.email

    suspend fun signIn(email: String, password: String) {
        supabase.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    /** Returns true if the user is signed in right away, false if they must confirm their email first. */
    suspend fun signUp(email: String, password: String): Boolean {
        supabase.auth.signUpWith(Email, redirectUrl = AuthLinks.REDIRECT_URL) {
            this.email = email
            this.password = password
        }
        return supabase.auth.currentSessionOrNull() != null
    }

    /** Sends the sign-up confirmation email again, for when the first link expired. */
    suspend fun resendConfirmation(email: String) {
        supabase.auth.resendEmail(OtpType.Email.SIGNUP, email, redirectUrl = AuthLinks.REDIRECT_URL)
    }

    suspend fun signOut() {
        supabase.auth.signOut()
    }
}
