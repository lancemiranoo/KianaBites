package com.kianabites.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.local.DailyTotals
import com.kianabites.app.data.local.MealEntryDao
import com.kianabites.app.data.local.Micros
import com.kianabites.app.data.food.WaterRepository
import com.kianabites.app.data.profile.ProfileRepository
import com.kianabites.app.data.profile.Targets
import com.kianabites.app.ui.components.DayBar
import com.kianabites.app.ui.mascot.Mascot
import com.kianabites.app.ui.mascot.MascotMood
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

/** What the Today hero can show, and which daily target each one is measured against. */
enum class Metric(
    val label: String,
    val unit: String,
    val pick: (DailyTotals) -> Double,
    val targetOf: (Targets) -> Int,
) {
    Calories("Calories", "kcal", DailyTotals::calories, Targets::calories),
    Protein("Protein", "g", DailyTotals::proteinG, Targets::proteinG),
    Carbs("Carbs", "g", DailyTotals::carbsG, Targets::carbsG),
    Fat("Fat", "g", DailyTotals::fatG, Targets::fatG),
}

data class TodayUiState(
    val metric: Metric = Metric.Calories,
    val eaten: Double = 0.0,
    val target: Int = Targets.Default.calories,
    val mood: MascotMood = MascotMood.ThumbsUp,
    val insight: String = "",
    val week: List<DayBar> = emptyList(),
    /** Today's totals for the progress bars, whatever the hero shows. */
    val totals: DailyTotals? = null,
    val targets: Targets = Targets.Default,
    val waterMl: Int = 0,
    val micros: Micros = Micros(),
) {
    val left: Int get() = (target - eaten).roundToInt()
}

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val mealDao: MealEntryDao,
    profiles: ProfileRepository,
    private val water: WaterRepository,
) : ViewModel() {

    private val selected = MutableStateFlow(Metric.Calories)
    private val today = LocalDate.now()

    val state: StateFlow<TodayUiState> = combine(
        mealDao.observeDailyTotals(today.minusDays(6).toString(), today.toString()),
        profiles.targets,
        selected,
        combine(water.observeTotal(today), mealDao.observeMicros(today.toString())) { ml, micros -> ml to micros },
    ) { totals, targets, metric, (ml, micros) ->
        build(totals, targets, metric, today, LocalTime.now().hour).copy(waterMl = ml, micros = micros)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    init {
        viewModelScope.launch { water.pull(today) }
    }

    fun select(metric: Metric) {
        selected.value = metric
    }

    fun addWater(ml: Int) {
        viewModelScope.launch { water.add(ml, today) }
    }

    fun undoWater() {
        viewModelScope.launch { water.undoLast(today) }
    }

    companion object {
        fun build(
            totals: List<DailyTotals>,
            targets: Targets,
            metric: Metric,
            today: LocalDate,
            hour: Int,
        ): TodayUiState {
            val byDate = totals.associateBy { it.date }
            val todays = byDate[today.toString()]
            val eaten = todays?.let(metric.pick) ?: 0.0
            val calories = todays?.calories ?: 0.0
            val target = metric.targetOf(targets)
            val calorieTarget = targets.calories.toDouble()

            val daytime = if (calories > 0) Mascot.moodForCalories(calories, calorieTarget) else MascotMood.ThumbsUp
            val week = (6 downTo 0).map { back ->
                val day = today.minusDays(back.toLong())
                val value = byDate[day.toString()]?.let(metric.pick) ?: 0.0
                DayBar(
                    dayLetter = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    fraction = if (target > 0) (value / target).toFloat() else 0f,
                    isToday = back == 0,
                )
            }
            return TodayUiState(
                metric = metric,
                eaten = eaten,
                target = target,
                mood = Mascot.moodForHour(hour, daytime),
                insight = Mascot.insight(calories, calorieTarget, hour),
                week = week,
                totals = todays,
                targets = targets,
            )
        }
    }
}
