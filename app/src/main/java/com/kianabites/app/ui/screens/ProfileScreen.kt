package com.kianabites.app.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.auth.AuthRepository
import com.kianabites.app.ui.mascot.Mascot
import com.kianabites.app.ui.mascot.MascotMood
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {
    val email: String? get() = auth.currentEmail
    fun signOut() {
        viewModelScope.launch { runCatching { auth.signOut() } }
    }
}

@Composable
fun ProfileScreen(viewModel: ProfileViewModel = hiltViewModel()) {
    EmptyScreen(
        title = "Profile",
        subtitle = Mascot.greeting(viewModel.email),
        mood = MascotMood.Happy,
    ) {
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = viewModel::signOut) { Text("Sign out") }
    }
}
