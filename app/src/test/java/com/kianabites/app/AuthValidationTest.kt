package com.kianabites.app

import com.kianabites.app.ui.auth.AuthUiState
import com.kianabites.app.ui.auth.AuthViewModel
import com.kianabites.app.ui.auth.AuthViewModel.Companion.validateEmail
import com.kianabites.app.ui.auth.AuthViewModel.Companion.validatePassword
import com.kianabites.app.ui.auth.AuthViewModel.Companion.withServerError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Test

class AuthValidationTest {
    @Test
    fun emailRules() {
        assertNotNull(validateEmail(""))
        assertNotNull(validateEmail("lance@"))
        assertNull(validateEmail("lance@example.com"))
    }

    @Test
    fun passwordRulesOnlyStrictForSignUp() {
        assertNotNull(validatePassword("", isSignUp = false))
        assertNull(validatePassword("short", isSignUp = false))
        assertNotNull(validatePassword("short1", isSignUp = true))
        assertNotNull(validatePassword("onlyletters", isSignUp = true))
        assertNull(validatePassword("moonbite42", isSignUp = true))
    }

    @Test
    fun serverErrorsLandOnTheRightField() {
        val base = AuthUiState(configured = true)
        assertEquals("Wrong username or password", base.withServerError(Exception("Invalid login credentials")).passwordError)
        val unconfirmed = base.withServerError(Exception("Email not confirmed"))
        assertNotNull(unconfirmed.usernameError)
        assertFalse(unconfirmed.canResend) // resend lives on the create-account page only
        assertNotNull(base.withServerError(Exception("User already registered")).emailError)
        assertNotNull(base.withServerError(Exception("email rate limit exceeded")).error)
    }

    @Test
    fun usernamesAndLogins() {
        assertNull(AuthViewModel.validateUsername("kiana_k"))
        assertNotNull(AuthViewModel.validateUsername("ki"))
        assertNotNull(AuthViewModel.validateUsername("has space"))
        assertNull(AuthViewModel.validateLogin("kiana.k"))
        assertNull(AuthViewModel.validateLogin("me@example.com"))
        assertNotNull(AuthViewModel.validateLogin(""))
        val wrong = AuthUiState(configured = true).withServerError(com.kianabites.app.data.auth.UsernameSignInException("invalid_credentials"))
        assertEquals("Wrong username or password", wrong.passwordError)
    }

    @Test
    fun unknownErrorsNeverShowRequestDetails() {
        val raw = "boom\nURL: https://x.supabase.co/auth/v1/token\nHeaders: {apikey=[sb...]}"
        val shown = AuthUiState(configured = true).withServerError(Exception(raw))
        listOf(shown.error, shown.emailError, shown.passwordError).forEach {
            assertFalse(it.orEmpty().contains("URL") || it.orEmpty().contains("apikey") || it.orEmpty().contains("boom"))
        }
        assertNotNull(shown.error)
    }
}
