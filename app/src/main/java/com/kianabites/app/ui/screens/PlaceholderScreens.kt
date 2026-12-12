package com.kianabites.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.local.WorkoutDao
import com.kianabites.app.ui.components.InfoCard
import com.kianabites.app.ui.components.MascotHero
import com.kianabites.app.ui.components.TabPage
import com.kianabites.app.ui.mascot.Mascot
import com.kianabites.app.ui.mascot.MascotMood
import com.kianabites.app.ui.today.TodayViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.math.roundToInt

/** Food, Workouts and Coach tabs: the hero header is live, the content below arrives in Phase 2 and 3. */
@Composable
fun FoodScreen(today: TodayViewModel = hiltViewModel()) {
    val state by today.state.collectAsStateWithLifecycle()
    var meal by rememberSaveable { mutableIntStateOf(0) }
    val meals = listOf("Breakfast", "Lunch", "Dinner", "Snacks")
    TabPage(
        hero = {
            MascotHero(
                title = "Food",
                subtitle = "Everything you've eaten today",
                mood = MascotMood.ThumbsUp,
                label = "Eaten today",
                value = "%,d kcal".format(state.eaten.roundToInt()),
                caption = "Across all meals",
                chips = meals,
                selectedChip = meal,
                onChipSelected = { meal = it },
            )
        },
    ) {
        InfoCard(meals[meal], Mascot.EMPTY_STATE)
    }
}

@HiltViewModel
class WorkoutsViewModel @Inject constructor(dao: WorkoutDao) : ViewModel() {
    private val weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val thisWeek: StateFlow<Int> = dao.observeCount(weekStart.toString(), weekStart.plusDays(6).toString())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}

@Composable
fun WorkoutsScreen(viewModel: WorkoutsViewModel = hiltViewModel()) {
    val count by viewModel.thisWeek.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableIntStateOf(0) }
    TabPage(
        hero = {
            MascotHero(
                title = "Workouts",
                subtitle = "Strength sets and cardio sessions",
                mood = MascotMood.FiredUp,
                label = "This week",
                value = if (count == 1) "1 workout" else "$count workouts",
                caption = "Monday to Sunday",
                chips = listOf("All", "Strength", "Cardio"),
                selectedChip = filter,
                onChipSelected = { filter = it },
            )
        },
    ) {
        InfoCard("Let's go", "No workouts logged yet. Add one and I'll cheer you on!")
    }
}

@Composable
fun CoachScreen() {
    TabPage(
        hero = {
            MascotHero(
                title = "Coach",
                subtitle = "Chat with ${Mascot.NAME} about your meals and training",
                mood = MascotMood.Thinking,
                label = "AI requests left",
                value = "20",
                caption = "Resets at midnight",
            )
        },
    ) {
        InfoCard("Coming soon", "Ask me anything about your meals and training once the coach is switched on.")
    }
}
