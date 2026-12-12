package com.kianabites.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kianabites.app.R
import com.kianabites.app.ui.mascot.MascotImage
import com.kianabites.app.ui.mascot.MascotMood

@Composable
fun AuthScreen(viewModel: AuthViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val password = rememberTextFieldState()
    val confirm = rememberTextFieldState()
    // Clear password errors as soon as the user edits either field.
    LaunchedEffect(password, confirm) {
        snapshotFlow { password.text.toString() to confirm.text.toString() }
            .drop(1)
            .collect { viewModel.clearPasswordErrors() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MascotImage(MascotMood.Happy, Modifier.size(180.dp))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
        Text(
            stringResource(R.string.tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))

        if (state.isSignUp) {
            OutlinedTextField(
                value = state.email,
                onValueChange = viewModel::onEmail,
                label = { Text("Email") },
                singleLine = true,
                isError = state.emailError != null,
                supportingText = (state.emailError ?: "For the confirmation link only").let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
        }
        OutlinedTextField(
            value = state.username,
            onValueChange = viewModel::onUsername,
            label = { Text("Username") },
            singleLine = true,
            isError = state.usernameError != null,
            supportingText = (state.usernameError ?: if (state.isSignUp) "3 to 20 letters, numbers, _ or ." else null)
                ?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        OutlinedSecureTextField(
            state = password,
            label = { Text("Password") },
            isError = state.passwordError != null,
            supportingText = (state.passwordError ?: if (state.isSignUp) "At least 8 characters, letters and numbers" else null)
                ?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.isSignUp) {
            Spacer(Modifier.height(4.dp))
            OutlinedSecureTextField(
                state = confirm,
                label = { Text("Confirm password") },
                isError = state.confirmError != null,
                supportingText = state.confirmError?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        state.error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        state.info?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { viewModel.submit(password.text.toString(), confirm.text.toString()) },
            enabled = !state.loading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (state.loading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(if (state.isSignUp) "Create account" else "Sign in")
            }
        }
        TextButton(onClick = viewModel::toggleMode) {
            Text(if (state.isSignUp) "Have an account? Sign in" else "New here? Create an account")
        }
        if (state.isSignUp && state.canResend) {
            TextButton(
                onClick = viewModel::resendConfirmation,
                enabled = !state.loading && state.resendIn == 0,
            ) {
                Text(
                    if (state.resendIn > 0) "Resend confirmation email in ${state.resendIn}s"
                    else "Resend confirmation email",
                )
            }
        }
    }
}
