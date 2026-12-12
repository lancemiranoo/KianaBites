package com.kianabites.app.ui.food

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kianabites.app.R
import com.kianabites.app.data.food.MealType
import com.kianabites.app.data.local.MealEntryEntity
import com.kianabites.app.ui.components.CardLabel
import com.kianabites.app.ui.components.MascotHero
import com.kianabites.app.ui.components.SectionCard
import com.kianabites.app.ui.components.TabPage
import com.kianabites.app.ui.mascot.Mascot
import com.kianabites.app.ui.mascot.MascotMood
import java.time.LocalDate
import kotlin.math.roundToInt

/** The food log: a day's meals, with search, quick add and the photo scan. */
@Composable
fun FoodScreen(
    onAdd: (LocalDate, MealType) -> Unit,
    onScan: (LocalDate, MealType) -> Unit,
    viewModel: FoodViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<MealEntryEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            when (msg) {
                is FoodMessage.Deleted -> {
                    val result = snackbar.showSnackbar(
                        "Removed ${msg.entry.foodName}", actionLabel = "Undo", duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(msg.entry)
                }
                is FoodMessage.Error -> snackbar.showSnackbar(msg.text, duration = SnackbarDuration.Long)
            }
        }
    }

    val chips = listOf("All") + MealType.entries.map { it.label }
    val over = state.eaten > state.targetCalories * 1.25
    Box(Modifier.fillMaxSize()) {
        TabPage(
            hero = {
                MascotHero(
                    title = "Food",
                    subtitle = if (state.isToday) "What you've eaten today" else "What you ate ${dayLabel(state.date).lowercase()}",
                    mood = when {
                        over -> MascotMood.Sad
                        state.eaten > 0 -> MascotMood.ThumbsUp
                        else -> MascotMood.Happy
                    },
                    label = "Eaten · ${dayLabel(state.date)}",
                    value = state.eaten.kcal(),
                    caption = "of %,d kcal · P %d · C %d · F %d".format(
                        state.targetCalories, state.proteinG.roundToInt(), state.carbsG.roundToInt(), state.fatG.roundToInt(),
                    ),
                    chips = chips,
                    selectedChip = filter,
                    onChipSelected = { filter = it },
                )
            },
        ) {
            DaySwitcher(state, viewModel::previousDay, viewModel::nextDay, viewModel::goToToday)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { onScan(state.date, viewModel.suggestedMeal()) },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_camera), contentDescription = null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scan a photo")
                }
                OutlinedButton(
                    onClick = { onAdd(state.date, viewModel.suggestedMeal()) },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_search), contentDescription = null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Search or add")
                }
            }
            if (state.syncProblem != null) {
                SyncCard(state, viewModel::retrySync)
            }
            val shown = if (filter == 0) state.sections else state.sections.filter { it.type == MealType.entries[filter - 1] }
            shown.forEach { section ->
                MealCard(section, onAdd = { onAdd(state.date, section.type) }, onOpen = { editing = it })
            }
            if (state.eaten == 0.0 && filter == 0) {
                Text(
                    Mascot.EMPTY_STATE,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    editing?.let { entry ->
        EditEntryDialog(
            entry = entry,
            onDismiss = { editing = null },
            onSave = { viewModel.save(it); editing = null },
            onDelete = { viewModel.delete(entry); editing = null },
        )
    }
}

@Composable
private fun DaySwitcher(state: FoodUiState, onPrev: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "Previous day") }
        Text(
            dayLabel(state.date),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (!state.isToday) TextButton(onClick = onToday) { Text("Today") }
        IconButton(onClick = onNext, enabled = !state.isToday) {
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = "Next day")
        }
    }
}

@Composable
private fun SyncCard(state: FoodUiState, onRetry: () -> Unit) {
    SectionCard(Modifier.fillMaxWidth()) {
        CardLabel("Waiting to sync")
        Spacer(Modifier.height(6.dp))
        Text(
            (if (state.pending == 1) "1 change is" else "${state.pending} changes are") +
                " saved on this phone. ${state.syncProblem}",
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = onRetry, enabled = !state.syncing) { Text(if (state.syncing) "Syncing…" else "Try again") }
    }
}

@Composable
private fun MealCard(section: MealSection, onAdd: () -> Unit, onOpen: (MealEntryEntity) -> Unit) {
    SectionCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                CardLabel(section.type.label)
                if (section.entries.isNotEmpty()) {
                    Text(section.calories.kcal(), style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(onClick = onAdd) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }
        if (section.entries.isEmpty()) {
            Text("Nothing yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        section.entries.forEachIndexed { i, entry ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(entry) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(entry.foodName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "P ${entry.proteinG.roundToInt()} · C ${entry.carbsG.roundToInt()} · F ${entry.fatG.roundToInt()}" +
                            if (entry.photoPath != null) " · from a photo" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(entry.calories.kcal(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Edit an entry's name, meal, portion and numbers, or delete it. Changing the portion scales every number. */
@Composable
private fun EditEntryDialog(
    entry: MealEntryEntity,
    onDismiss: () -> Unit,
    onSave: (MealEntryEntity) -> Unit,
    onDelete: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(entry.foodName) }
    var meal by rememberSaveable { mutableStateOf(MealType.fromDb(entry.mealType)) }
    var portion by rememberSaveable { mutableStateOf(entry.servings.plain()) }
    var kcal by rememberSaveable { mutableStateOf(entry.calories.plain()) }
    var protein by rememberSaveable { mutableStateOf(entry.proteinG.plain()) }
    var carbs by rememberSaveable { mutableStateOf(entry.carbsG.plain()) }
    var fat by rememberSaveable { mutableStateOf(entry.fatG.plain()) }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    fun rescale(newPortion: String) {
        portion = newPortion
        val old = entry.servings.takeIf { it > 0 } ?: return
        val new = newPortion.toAmount()?.takeIf { it > 0 } ?: return
        val f = new / old
        kcal = (entry.calories * f).plain()
        protein = (entry.proteinG * f).plain()
        carbs = (entry.carbsG * f).plain()
        fat = (entry.fatG * f).plain()
    }

    val nameError = if (name.isBlank()) "Give it a name" else null
    val kcalError = if (kcal.toAmount() == null) "Enter calories" else null
    val portionError = if ((portion.toAmount() ?: 0.0) <= 0) "Enter a portion above 0" else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit entry") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Food") },
                    singleLine = true,
                    isError = showErrors && nameError != null,
                    supportingText = if (showErrors && nameError != null) ({ Text(nameError) }) else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                MealTypePicker(meal, { meal = it })
                DecimalField("Portion", portion, ::rescale, Modifier.fillMaxWidth(), suffix = "×",
                    error = portionError.takeIf { showErrors })
                DecimalField("Calories", kcal, { kcal = it }, Modifier.fillMaxWidth(), suffix = "kcal",
                    error = kcalError.takeIf { showErrors })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecimalField("Protein", protein, { protein = it }, Modifier.weight(1f), suffix = "g")
                    DecimalField("Carbs", carbs, { carbs = it }, Modifier.weight(1f), suffix = "g")
                    DecimalField("Fat", fat, { fat = it }, Modifier.weight(1f), suffix = "g")
                }
                // Fiber, minerals and vitamins follow the portion; they aren't edited by hand here.
                val portionFactor = (portion.toAmount() ?: entry.servings) / entry.servings.takeIf { it > 0 }.let { it ?: 1.0 }
                entry.micros?.scaled(portionFactor)?.summary?.takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (nameError != null || kcalError != null || portionError != null) {
                    showErrors = true
                } else {
                    onSave(
                        entry.copy(
                            foodName = name.trim(),
                            mealType = meal.db,
                            servings = portion.toAmount() ?: entry.servings,
                            calories = kcal.toAmount() ?: 0.0,
                            proteinG = protein.toAmount() ?: 0.0,
                            carbsG = carbs.toAmount() ?: 0.0,
                            fatG = fat.toAmount() ?: 0.0,
                            micros = entry.micros?.scaled((portion.toAmount() ?: entry.servings) / (entry.servings.takeIf { it > 0 } ?: 1.0)),
                        ),
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
