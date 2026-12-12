package com.kianabites.app.ui.workouts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kianabites.app.R
import com.kianabites.app.data.workout.CardioActivity
import com.kianabites.app.data.workout.Split
import com.kianabites.app.data.workout.WorkoutType
import com.kianabites.app.ui.components.CardLabel
import com.kianabites.app.ui.components.SectionCard
import com.kianabites.app.ui.food.DecimalField
import com.kianabites.app.ui.food.dayLabel

/** Log or edit one workout: a strength split with exercises and sets, or a cardio session. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkoutEditScreen(onBack: () -> Unit, viewModel: WorkoutEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val past by viewModel.pastExercises.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onBack() }

    val f = state.form
    val err = if (state.showErrors) f.errors() else emptyMap()
    val strength = f.type == WorkoutType.Strength

    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            // The app's Scaffold already pads for the status bar.
            windowInsets = WindowInsets(0, 0, 0, 0),
            title = { Text("${if (state.isEdit) "Edit" else "Log"} ${f.type.label.lowercase()} · ${dayLabel(viewModel.date)}") },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
            },
            actions = {
                if (state.isEdit) TextButton(onClick = viewModel::delete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
        )
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (strength) {
                CardLabel("Split")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Split.entries.forEach { s ->
                        FilterChip(selected = f.split == s, onClick = { viewModel.pickSplit(s) }, label = { Text(s.label) })
                    }
                }
            } else {
                CardLabel("Activity")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardioActivity.entries.forEach { a ->
                        FilterChip(selected = f.activity == a, onClick = { viewModel.pickActivity(a) }, label = { Text(a.label) })
                    }
                }
            }
            OutlinedTextField(
                value = f.name,
                onValueChange = { v -> viewModel.edit { it.copy(name = v) } },
                label = { Text(if (strength) "Workout name" else "Name") },
                singleLine = true,
                isError = err["name"] != null,
                supportingText = err["name"]?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DecimalField(
                    "Duration", f.duration, { v -> viewModel.edit { it.copy(duration = v.filter(Char::isDigit)) } },
                    Modifier.weight(1f), "min", err["duration"],
                )
                if (!strength) {
                    DecimalField("Distance", f.distance, { v -> viewModel.edit { it.copy(distance = v) } }, Modifier.weight(1f), "km", err["distance"])
                }
                DecimalField("Burned", f.calories, viewModel::setCalories, Modifier.weight(1f), "kcal", err["calories"])
            }
            Text(
                if (f.caloriesByHand) "Calories are what you entered." else "Calories are estimated from the time and your weight. Type your own to override.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (strength) {
                Spacer(Modifier.height(4.dp))
                CardLabel("Exercises")
                err["exercises"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                f.exercises.forEach { e -> ExerciseCard(e, err, viewModel) }
                OutlinedButton(onClick = { viewModel.addExercise() }, modifier = Modifier.fillMaxWidth()) { Text("Add exercise") }
                val used = f.exercises.map { it.name.lowercase() }.toSet()
                val ideas = ((f.split?.exercises ?: emptyList()) + past).distinct().filter { it.lowercase() !in used }.take(10)
                if (ideas.isNotEmpty()) {
                    Text(
                        if (f.split != null) "Ideas for ${f.split!!.label.lowercase()} day" else "Recent exercises",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ideas.forEach { name -> AssistChip(onClick = { viewModel.addExercise(name) }, label = { Text(name) }) }
                    }
                }
            }

            OutlinedTextField(
                value = f.notes,
                onValueChange = { v -> viewModel.edit { it.copy(notes = v) } },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        Button(
            onClick = viewModel::save,
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
        ) { Text(if (state.saving) "Saving…" else if (state.isEdit) "Save changes" else "Log workout") }
    }
}

@Composable
private fun ExerciseCard(e: ExerciseDraft, err: Map<String, String>, viewModel: WorkoutEditViewModel) {
    SectionCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = e.name,
                onValueChange = { v -> viewModel.updateExercise(e.key) { it.copy(name = v) } },
                label = { Text("Exercise") },
                singleLine = true,
                isError = err["ex:${e.key}"] != null,
                supportingText = err["ex:${e.key}"]?.let { { Text(it) } },
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { viewModel.removeExercise(e.key) }) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = "Remove exercise")
            }
        }
        e.sets.forEachIndexed { i, s ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${i + 1}", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(20.dp))
                DecimalField(
                    "Reps", s.reps,
                    { v -> viewModel.updateExercise(e.key) { ex -> ex.copy(sets = ex.sets.map { if (it.key == s.key) it.copy(reps = v.filter(Char::isDigit)) else it }) } },
                    Modifier.weight(1f), null, err["reps:${s.key}"],
                )
                DecimalField(
                    "Weight", s.weight,
                    { v -> viewModel.updateExercise(e.key) { ex -> ex.copy(sets = ex.sets.map { if (it.key == s.key) it.copy(weight = v) else it }) } },
                    Modifier.weight(1f), "kg", err["kg:${s.key}"],
                )
                IconButton(onClick = { viewModel.removeSet(e.key, s.key) }) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = "Remove set ${i + 1}")
                }
            }
        }
        TextButton(onClick = { viewModel.addSet(e.key) }) { Text("Add set") }
    }
}
