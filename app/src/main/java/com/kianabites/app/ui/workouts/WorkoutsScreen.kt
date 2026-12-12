package com.kianabites.app.ui.workouts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kianabites.app.R
import com.kianabites.app.data.workout.WorkoutType
import com.kianabites.app.ui.components.CardLabel
import com.kianabites.app.ui.components.MascotHero
import com.kianabites.app.ui.components.SectionCard
import com.kianabites.app.ui.components.TabPage
import com.kianabites.app.ui.food.dayLabel
import com.kianabites.app.ui.mascot.MascotMood
import java.time.LocalDate

/** The Workouts tab: a day's workouts, with buttons to log strength or cardio. */
@Composable
fun WorkoutsScreen(
    onAdd: (LocalDate, WorkoutType) -> Unit,
    onOpen: (LocalDate, String) -> Unit,
    viewModel: WorkoutsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var filter by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            when (msg) {
                is WorkoutMessage.Deleted -> {
                    val r = snackbar.showSnackbar("Removed ${msg.workout.name}", actionLabel = "Undo", duration = SnackbarDuration.Short)
                    if (r == SnackbarResult.ActionPerformed) viewModel.undoDelete(msg.workout)
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        TabPage(
            hero = {
                MascotHero(
                    title = "Workouts",
                    subtitle = if (state.workouts.isEmpty()) "Strength sets and cardio sessions" else "Look at you go!",
                    mood = MascotMood.FiredUp,
                    label = "Burned · ${dayLabel(state.date)}",
                    value = "%,d kcal".format(state.burned),
                    caption = (if (state.thisWeek == 1) "1 workout" else "${state.thisWeek} workouts") + " this week",
                    chips = listOf("All", "Strength", "Cardio"),
                    selectedChip = filter,
                    onChipSelected = { filter = it },
                )
            },
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = viewModel::previousDay) {
                    Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "Previous day")
                }
                Text(
                    dayLabel(state.date),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                if (!state.isToday) TextButton(onClick = viewModel::goToToday) { Text("Today") }
                IconButton(onClick = viewModel::nextDay, enabled = !state.isToday) {
                    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = "Next day")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { onAdd(state.date, WorkoutType.Strength) }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(painterResource(R.drawable.ic_workouts), contentDescription = null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Strength")
                }
                OutlinedButton(onClick = { onAdd(state.date, WorkoutType.Cardio) }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Cardio")
                }
            }
            state.syncProblem?.takeIf { state.pending > 0 }?.let { problem ->
                SectionCard(Modifier.fillMaxWidth()) {
                    CardLabel("Waiting to sync")
                    Spacer(Modifier.height(6.dp))
                    Text("Your workouts are saved on this phone. $problem", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = viewModel::retrySync) { Text("Try again") }
                }
            }
            val shown = when (filter) {
                1 -> state.workouts.filter { it.type == WorkoutType.Strength }
                2 -> state.workouts.filter { it.type == WorkoutType.Cardio }
                else -> state.workouts
            }
            shown.forEach { item -> WorkoutCard(item, onOpen = { onOpen(state.date, item.workout.id) }, onDelete = { viewModel.delete(item.workout) }) }
            if (shown.isEmpty()) {
                Text(
                    if (state.isToday) "No workouts yet today. Log one and I'll cheer you on!" else "No workouts on this day.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun WorkoutCard(item: WorkoutItem, onOpen: () -> Unit, onDelete: () -> Unit) {
    val w = item.workout
    SectionCard(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                CardLabel(item.type.label)
                Text(w.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val facts = listOfNotNull(
                    w.durationMin?.let { "$it min" },
                    w.distanceKm?.let { "%.1f km".format(it) },
                    w.caloriesBurned?.let { "%,d kcal".format(it) },
                    if (item.type == WorkoutType.Strength && item.exercises.isNotEmpty()) {
                        val sets = item.exercises.sumOf { it.sets }
                        "${item.exercises.size} exercises · $sets sets"
                    } else null,
                )
                if (facts.isNotEmpty()) {
                    Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onDelete) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Delete ${w.name}") }
        }
        if (item.exercises.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item.exercises.forEach { e ->
                    Row {
                        Text(e.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(e.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        w.notes?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
