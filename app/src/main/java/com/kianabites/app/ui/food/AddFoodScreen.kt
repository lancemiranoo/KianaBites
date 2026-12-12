package com.kianabites.app.ui.food

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.kianabites.app.data.food.FoodResult
import com.kianabites.app.data.local.MealEntryEntity
import com.kianabites.app.data.local.Micros
import com.kianabites.app.ui.mascot.MascotImage
import com.kianabites.app.ui.mascot.MascotMood
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodScreen(
    onBack: () -> Unit,
    onScan: () -> Unit,
    viewModel: AddFoodViewModel = hiltViewModel(),
) {
    val meal by viewModel.meal.collectAsStateWithLifecycle()
    val search by viewModel.searchState.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val done by viewModel.done.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<FoodResult?>(null) }

    LaunchedEffect(done) { if (done) onBack() }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            // The app's Scaffold already pads for the status bar.
            windowInsets = WindowInsets(0, 0, 0, 0),
            title = { Text("Add to ${meal.label.lowercase()} · ${dayLabel(viewModel.date)}") },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
            },
            actions = {
                IconButton(onClick = onScan) { Icon(painterResource(R.drawable.ic_camera), contentDescription = "Scan a photo") }
            },
        )
        MealTypePicker(meal, viewModel::setMeal, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(8.dp))
        PrimaryTabRow(selectedTabIndex = tab) {
            listOf("Search", "Recent", "Quick add").forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
        }
        when (tab) {
            0 -> SearchTab(search, viewModel::onQuery, viewModel::retrySearch, onPick = { picked = it })
            1 -> RecentTab(recent, viewModel::logAgain)
            else -> QuickAddTab(viewModel::quickAdd)
        }
    }

    picked?.let { food ->
        PortionDialog(food, onDismiss = { picked = null }, onAdd = { grams -> viewModel.logFood(food, grams); picked = null })
    }
}

@Composable
private fun SearchTab(state: SearchState, onQuery: (String) -> Unit, onRetry: () -> Unit, onPick: (FoodResult) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQuery,
            placeholder = { Text("Search packaged foods, e.g. greek yogurt") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            trailingIcon = if (state.loading) ({ CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }) else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
        when {
            state.error != null -> Column(Modifier.padding(horizontal = 16.dp)) {
                Text(state.error, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text("Try again") }
            }
            state.empty -> Hint(MascotMood.Thinking, "I couldn't find that one. Try other words, or use Quick add.")
            state.results.isEmpty() && !state.loading ->
                Hint(MascotMood.Happy, "Type at least 2 letters to search Open Food Facts.")
            else -> LazyColumn {
                items(state.results, key = { it.id + it.name }) { food ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(food) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(food.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                listOfNotNull(food.brand, "per 100 g").joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("${food.kcalPer100g.roundToInt()} kcal", fontWeight = FontWeight.SemiBold)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun RecentTab(recent: List<MealEntryEntity>, onLog: (MealEntryEntity) -> Unit) {
    if (recent.isEmpty()) {
        Hint(MascotMood.Happy, "Foods you log show up here, so you can add them again with one tap.")
        return
    }
    LazyColumn {
        items(recent, key = { it.id }) { entry ->
            Row(
                Modifier.fillMaxWidth().clickable { onLog(entry) }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(entry.foodName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "P ${entry.proteinG.roundToInt()} · C ${entry.carbsG.roundToInt()} · F ${entry.fatG.roundToInt()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(entry.calories.kcal(), fontWeight = FontWeight.SemiBold)
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Add again", Modifier.padding(start = 8.dp))
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun QuickAddTab(onAdd: (String, Double, Double, Double, Double, Micros?) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var showMore by rememberSaveable { mutableStateOf(false) }
    val micro = Micros.Nutrient.entries.map { rememberSaveable(it.name) { mutableStateOf("") } }

    val nameError = if (name.isBlank()) "Give it a name" else null
    val kcalError = when {
        kcal.isBlank() -> "Enter calories"
        kcal.toAmount() == null -> "Enter a number"
        (kcal.toAmount() ?: 0.0) > 10_000 -> "That's more than 10,000 kcal. Check the number."
        else -> null
    }
    fun macroError(v: String) = if (v.isNotBlank() && v.toAmount() == null) "Enter a number" else null

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Food") },
            placeholder = { Text("e.g. Chicken adobo with rice") },
            singleLine = true,
            isError = showErrors && nameError != null,
            supportingText = if (showErrors && nameError != null) ({ Text(nameError) }) else null,
            modifier = Modifier.fillMaxWidth(),
        )
        DecimalField("Calories", kcal, { kcal = it }, Modifier.fillMaxWidth(), suffix = "kcal", error = kcalError.takeIf { showErrors })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DecimalField("Protein", protein, { protein = it }, Modifier.weight(1f), "g", macroError(protein).takeIf { showErrors })
            DecimalField("Carbs", carbs, { carbs = it }, Modifier.weight(1f), "g", macroError(carbs).takeIf { showErrors })
            DecimalField("Fat", fat, { fat = it }, Modifier.weight(1f), "g", macroError(fat).takeIf { showErrors })
        }
        Text(
            "Macros are optional. Leave them empty if you only know the calories.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { showMore = !showMore }) {
            Text(if (showMore) "Hide fiber, sugar, minerals and vitamins" else "Add fiber, sugar, minerals and vitamins (optional)")
        }
        if (showMore) {
            Micros.Nutrient.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { n ->
                        val s = micro[n.ordinal]
                        DecimalField(n.label, s.value, { s.value = it }, Modifier.weight(1f), n.unit, macroError(s.value).takeIf { showErrors })
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Button(
            onClick = {
                val ok = nameError == null && kcalError == null &&
                    (listOf(protein, carbs, fat) + micro.map { it.value }).all { macroError(it) == null }
                if (!ok) {
                    showErrors = true
                } else {
                    val v = micro.map { it.value.toAmount() }
                    val micros = Micros(v[0], v[1], v[2], v[3], v[4], v[5], v[6]).takeUnless { it.isEmpty }
                    onAdd(name, kcal.toAmount()!!, protein.toAmount() ?: 0.0, carbs.toAmount() ?: 0.0, fat.toAmount() ?: 0.0, micros)
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Add") }
    }
}

/** Pick how much was eaten: grams, or the label's serving. */
@Composable
private fun PortionDialog(food: FoodResult, onDismiss: () -> Unit, onAdd: (Double) -> Unit) {
    var grams by rememberSaveable { mutableStateOf((food.servingGrams ?: 100.0).plain()) }
    val amount = grams.toAmount()?.takeIf { it > 0 }
    val error = when {
        amount == null -> "Enter how many grams"
        amount > 5_000 -> "That's over 5 kg. Check the amount."
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(food.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DecimalField("Amount", grams, { grams = it }, Modifier.fillMaxWidth(), suffix = "g", error = error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = grams == "100", onClick = { grams = "100" }, label = { Text("100 g") })
                    food.servingGrams?.let { s ->
                        FilterChip(
                            selected = grams == s.plain(),
                            onClick = { grams = s.plain() },
                            label = { Text(food.servingLabel ?: "1 serving (${s.plain()} g)", maxLines = 1) },
                        )
                    }
                }
                amount?.let {
                    val n = food.forGrams(it)
                    Text(n.summary, fontWeight = FontWeight.SemiBold)
                    n.micros?.summary?.takeIf { s -> s.isNotEmpty() }?.let { s ->
                        Text(s, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { amount?.let(onAdd) }, enabled = error == null) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Hint(mood: MascotMood, text: String) {
    Column(
        // Scrolls rather than clips when the keyboard leaves little room.
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MascotImage(mood, Modifier.size(120.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}
