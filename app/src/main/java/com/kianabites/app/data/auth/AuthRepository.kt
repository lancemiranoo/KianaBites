package com.kianabites.app.data.auth

import com.kianabites.app.AuthLinks
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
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

    /** Signs in with an email, or with a username through the username-sign-in Edge Function. */
    suspend fun signIn(login: String, password: String) {
        if ("@" in login) signInWithEmail(login, password) else signInWithUsername(login, password)
    }

    private suspend fun signInWithUsername(username: String, password: String) {
        val response = try {
            supabase.functions.invoke(function = "username-sign-in", body = UsernameLogin(username, password))
        } catch (e: RestException) {
            throw UsernameSignInException(codeIn(e.message.orEmpty(), e.statusCode))
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) throw UsernameSignInException(codeIn(body, response.status.value))
        val tokens = json.decodeFromString<Tokens>(body)
        supabase.auth.importAuthToken(tokens.accessToken, tokens.refreshToken, true, true)
    }

    private suspend fun signInWithEmail(email: String, password: String) {
        supabase.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    /** Returns true if the user is signed in right away, false if they must confirm their email first. */
    suspend fun signUp(email: String, username: String, password: String): Boolean {
        supabase.auth.signUpWith(Email, redirectUrl = AuthLinks.REDIRECT_URL) {
            this.email = email
            this.password = password
            // The sign-up trigger copies this into profiles.username.
            data = buildJsonObject { put("username", username) }
        }
        return supabase.auth.currentSessionOrNull() != null
    }

    /** Sends the sign-up confirmation email again, for when the first link expired. */
    suspend fun resendConfirmation(email: String) {
        supabase.auth.resendEmail(OtpType.Email.SIGNUP, email, redirectUrl = AuthLinks.REDIRECT_URL)
    }

    /** Asks Supabase whether nobody has this username yet. */
    suspend fun usernameAvailable(username: String): Boolean =
        supabase.postgrest.rpc("username_available", buildJsonObject { put("name", username) }).decodeAs<Boolean>()

    suspend fun signOut() {
        supabase.auth.signOut()
    }
}

/** The username sign-in function said no. [code] is its error code, e.g. invalid_credentials or NOT_FOUND. */
class UsernameSignInException(val code: String) : Exception(code)

private val json = Json { ignoreUnknownKeys = true }

@Serializable
private data class UsernameLogin(val username: String, val password: String)

@Serializable
private data class Tokens(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
)

private fun codeIn(text: String, status: Int): String =
    listOf("invalid_credentials", "email_not_confirmed", "rate_limited", "NOT_FOUND", "bad_request")
        .firstOrNull { it in text }
        ?: if (status == 404) "NOT_FOUND" else if (status == 401) "jwt_required" else "http_$status"
