package com.kianabites.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.auth.AuthRepository
import com.kianabites.app.data.profile.Profile
import com.kianabites.app.data.profile.ProfileRepository
import com.kianabites.app.ui.components.CardLabel
import com.kianabites.app.ui.components.MascotHero
import com.kianabites.app.ui.components.SectionCard
import com.kianabites.app.ui.components.TabPage
import com.kianabites.app.ui.mascot.MascotMood
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
    profiles: ProfileRepository,
) : ViewModel() {
    val email: String? get() = auth.currentEmail

    val profile: StateFlow<Profile?> = profiles.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun signOut() {
        viewModelScope.launch { runCatching { auth.signOut() } }
    }
}

@Composable
fun ProfileScreen(onEdit: () -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val p = profile
    val t = p?.targets

    TabPage(
        hero = {
            MascotHero(
                title = "Profile",
                subtitle = p?.username?.let { "@$it" } ?: viewModel.email.orEmpty(),
                mood = MascotMood.Happy,
                label = "Daily target",
                value = t?.let { "%,d kcal".format(it.calories) } ?: "–",
                caption = t?.let { "P ${it.proteinG} g · C ${it.carbsG} g · F ${it.fatG} g" } ?: "",
            )
        },
    ) {
        SectionCard(Modifier.fillMaxWidth()) {
            CardLabel("About you")
            Spacer(Modifier.height(8.dp))
            Row("Username", p?.username?.let { "@$it" })
            Row("Birthday", p?.birthDate?.format(DateTimeFormatter.ofPattern("MMMM d, yyyy")))
            Row("Age", p?.age?.toString())
            Row("Sex", p?.sex?.label)
            Row("Height", p?.heightCm?.let { "${it.clean()} cm" })
            Row("Weight", p?.weightKg?.let { "${it.clean()} kg" })
            Row("Activity", p?.activity?.label)
            Row("Goal", p?.goal?.label)
            Row("Target weight", p?.targetWeightKg?.let { "${it.clean()} kg" })
            Row("Water", t?.let { "%,d ml".format(it.waterMl) })
            Row("Email", viewModel.email)
        }
        Button(onClick = onEdit, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Edit profile") }
        OutlinedButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
    }
}

@Composable
private fun Row(label: String, value: String?) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value ?: "Not set", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

private fun Double.clean() = if (this % 1.0 == 0.0) toInt().toString() else toString()
