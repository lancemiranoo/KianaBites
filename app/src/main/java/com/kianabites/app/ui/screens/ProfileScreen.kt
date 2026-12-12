package com.kianabites.app.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.auth.AuthRepository
import com.kianabites.app.ui.components.InfoCard
import com.kianabites.app.ui.components.MascotHero
import com.kianabites.app.ui.components.TabPage
import com.kianabites.app.ui.mascot.Mascot
import com.kianabites.app.ui.mascot.MascotMood
import com.kianabites.app.ui.today.Metric
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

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
    TabPage(
        hero = {
            MascotHero(
                title = "Profile",
                subtitle = Mascot.greeting(viewModel.email),
                mood = MascotMood.Happy,
                label = "Daily target",
                value = "%,d kcal".format(Metric.Calories.target.roundToInt()),
                caption = "Set properly during onboarding",
            )
        },
    ) {
        InfoCard("Account", viewModel.email ?: "Signed in")
        OutlinedButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
    }
}
