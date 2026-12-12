package com.kianabites.app.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kianabites.app.ui.mascot.Mascot
import com.kianabites.app.ui.mascot.MascotImage
import com.kianabites.app.ui.mascot.MascotMood
import com.kianabites.app.ui.profile.ProfileForm.Field

private data class Step(val mood: MascotMood, val title: String, val line: String, val fields: Set<Field>)

private val STEPS = listOf(
    Step(MascotMood.Happy, "Nice to meet you!", "I'm ${Mascot.NAME}. Tell me a bit about yourself.", setOf(Field.Username, Field.Birthday, Field.Sex)),
    Step(MascotMood.Thinking, "Your body", "This is how I work out your energy needs.", setOf(Field.Height, Field.Weight, Field.Activity)),
    Step(MascotMood.FiredUp, "Your goal", "Pick where we're headed and I'll set your targets.", setOf(Field.Goal, Field.TargetWeight)),
)

/** First-run setup in three steps. Saving marks the profile onboarded, which moves the app on to Today. */
@Composable
fun OnboardingScreen(viewModel: ProfileFormViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val step = STEPS[state.step.coerceIn(STEPS.indices)]
    val form = state.form
    val err = state.shownErrors
    val last = state.step == STEPS.lastIndex

    BackHandler(enabled = state.step > 0) { viewModel.back() }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        LinearProgressIndicator(
            progress = { (state.step + 1) / STEPS.size.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MascotImage(step.mood, Modifier.size(112.dp))
                Column(Modifier.padding(start = 8.dp)) {
                    Text(step.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(step.line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            when (state.step) {
                0 -> {
                    if (state.hasUsername) {
                        Text("Signed in as @${form.username}", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        UsernameField(form.username, err[Field.Username]) { v -> viewModel.edit { it.copy(username = v) } }
                    }
                    BirthdayField(form.birthDate, err[Field.Birthday]) { v -> viewModel.edit { it.copy(birthDate = v) } }
                    SexField(form.sex, err[Field.Sex]) { v -> viewModel.edit { it.copy(sex = v) } }
                }
                1 -> {
                    NumberField("Height", "cm", form.heightCm, err[Field.Height]) { v -> viewModel.edit { it.copy(heightCm = v) } }
                    NumberField("Weight", "kg", form.weightKg, err[Field.Weight]) { v -> viewModel.edit { it.copy(weightKg = v) } }
                    ActivityField(form.activity, err[Field.Activity]) { v -> viewModel.edit { it.copy(activity = v) } }
                }
                else -> {
                    GoalField(form.goal, err[Field.Goal]) { v -> viewModel.edit { it.copy(goal = v) } }
                    NumberField("Target weight (optional)", "kg", form.targetWeightKg, err[Field.TargetWeight]) { v ->
                        viewModel.edit { it.copy(targetWeightKg = v) }
                    }
                    TargetsCard(state.preview)
                }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(8.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.step > 0) {
                OutlinedButton(onClick = viewModel::back, modifier = Modifier.weight(1f).height(52.dp)) { Text("Back") }
            }
            Button(
                onClick = { if (last) viewModel.save() else viewModel.next(step.fields) },
                enabled = !state.saving,
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                if (state.saving) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (last) "Let's go!" else "Next")
                }
            }
        }
    }
}
