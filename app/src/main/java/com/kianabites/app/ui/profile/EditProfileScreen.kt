package com.kianabites.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kianabites.app.ui.mascot.MascotImage
import com.kianabites.app.ui.mascot.MascotMood
import com.kianabites.app.ui.profile.ProfileForm.Field

/** All profile fields on one page. Saving recalculates targets from the new details. */
@Composable
fun EditProfileScreen(onDone: () -> Unit, viewModel: ProfileFormViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form = state.form
    val err = state.shownErrors

    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    Column(Modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MascotImage(MascotMood.Thinking, Modifier.size(96.dp))
                Column(Modifier.padding(start = 8.dp)) {
                    Text("Edit profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Your targets update when you save.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            UsernameField(form.username, err[Field.Username]) { v -> viewModel.edit { it.copy(username = v) } }
            BirthdayField(form.birthDate, err[Field.Birthday]) { v -> viewModel.edit { it.copy(birthDate = v) } }
            SexField(form.sex, err[Field.Sex]) { v -> viewModel.edit { it.copy(sex = v) } }
            NumberField("Height", "cm", form.heightCm, err[Field.Height]) { v -> viewModel.edit { it.copy(heightCm = v) } }
            NumberField("Weight", "kg", form.weightKg, err[Field.Weight]) { v -> viewModel.edit { it.copy(weightKg = v) } }
            ActivityField(form.activity, err[Field.Activity]) { v -> viewModel.edit { it.copy(activity = v) } }
            GoalField(form.goal, err[Field.Goal]) { v -> viewModel.edit { it.copy(goal = v) } }
            NumberField("Target weight (optional)", "kg", form.targetWeightKg, err[Field.TargetWeight]) { v ->
                viewModel.edit { it.copy(targetWeightKg = v) }
            }
            TargetsCard(state.preview)
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onDone, modifier = Modifier.weight(1f).height(52.dp)) { Text("Cancel") }
            Button(onClick = viewModel::save, enabled = !state.saving, modifier = Modifier.weight(1f).height(52.dp)) {
                if (state.saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Save")
            }
        }
    }
}
