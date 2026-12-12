package com.kianabites.app.data

import java.io.IOException
import java.net.UnknownHostException

/**
 * Turns any failure into words fit for the screen. The raw exception text is never shown:
 * supabase-kt puts the request URL and headers in it, so callers log it instead.
 */
data class UserError(val message: String, val kind: Kind) {
    enum class Kind { TimedOut, Offline, SignedOut, RateLimited, Server, Missing, Other }

    /** True when trying the same thing again soon could work. */
    val retryable: Boolean get() = kind != Kind.SignedOut && kind != Kind.Missing

    companion object {
        /** [action] finishes "Couldn't ...", for example "save this meal". */
        fun from(e: Throwable, action: String): UserError {
            val text = generateSequence(e) { it.cause }.joinToString(" ") { "${it::class.java.simpleName} ${it.message.orEmpty()}" }
            val lower = text.lowercase()
            return when {
                // A slow answer is not the same as no connection, so say which it was.
                "timeout" in lower || "timed out" in lower ->
                    UserError("Couldn't $action because the server took too long to answer. Try again.", Kind.TimedOut)
                e.isOffline() || "unable to resolve host" in lower || "failed to connect" in lower ->
                    UserError("Couldn't $action. You seem to be offline, so check your connection and try again.", Kind.Offline)
                "jwt" in lower || "401" in lower || "not authenticated" in lower || "refresh token" in lower ->
                    UserError("Couldn't $action because your sign-in expired. Sign out and sign in again.", Kind.SignedOut)
                "429" in lower || "rate limit" in lower || "daily_limit" in lower ->
                    UserError("Couldn't $action. Too many tries for now, so wait a bit and try again.", Kind.RateLimited)
                "42703" in lower || "42p01" in lower || "pgrst204" in lower || "pgrst205" in lower || "does not exist" in lower ->
                    UserError("Couldn't $action. The database is missing an update, so run the newest file in supabase/migrations.", Kind.Missing)
                Regex("\\b5\\d\\d\\b").containsMatchIn(lower) || "internal server error" in lower ->
                    UserError("Couldn't $action. The server had a problem, so try again in a moment.", Kind.Server)
                else -> UserError("Couldn't $action. Try again in a moment.", Kind.Other)
            }
        }

        private fun Throwable.isOffline(): Boolean =
            generateSequence(this) { it.cause }.any {
                it is UnknownHostException ||
                    (it is IOException && it.message.orEmpty().contains("connect", ignoreCase = true))
            }
    }
}
