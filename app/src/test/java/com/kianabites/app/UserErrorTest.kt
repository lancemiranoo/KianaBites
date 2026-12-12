package com.kianabites.app

import com.kianabites.app.data.UserError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class UserErrorTest {
    @Test
    fun offlineIsRecognisedThroughCauses() {
        val e = RuntimeException("wrapped", UnknownHostException("x.supabase.co"))
        val err = UserError.from(e, "save this meal")
        assertEquals(UserError.Kind.Offline, err.kind)
        assertTrue(err.retryable)
        assertTrue(err.message.startsWith("Couldn't save this meal"))
    }

    @Test
    fun expiredSignInIsNotRetryable() {
        val err = UserError.from(Exception("JWT expired"), "sync")
        assertEquals(UserError.Kind.SignedOut, err.kind)
        assertFalse(err.retryable)
    }

    @Test
    fun rawRequestDetailsNeverShow() {
        val raw = "weird\nURL: https://x.supabase.co/rest/v1/meal_entries\nHeaders: {apikey=[sb...]}"
        val err = UserError.from(Exception(raw), "load your meals")
        assertFalse("supabase.co" in err.message || "apikey" in err.message || "weird" in err.message)
        assertEquals(UserError.Kind.Other, err.kind)
    }

    @Test
    fun timeoutIsNotCalledOffline() {
        val err = UserError.from(java.net.SocketTimeoutException("timeout"), "scan this photo")
        assertEquals(UserError.Kind.TimedOut, err.kind)
        assertTrue("took too long" in err.message)
    }

    @Test
    fun serverAndLimitErrors() {
        assertEquals(UserError.Kind.Server, UserError.from(Exception("HTTP 503 Service Unavailable"), "scan").kind)
        assertEquals(UserError.Kind.RateLimited, UserError.from(Exception("429 daily_limit"), "scan").kind)
    }
}
