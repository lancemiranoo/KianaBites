package com.kianabites.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kianabites.app.data.local.DailyTotals
import com.kianabites.app.data.local.MealEntryDao
import com.kianabites.app.ui.components.DayBar
import com.kianabites.app.ui.mascot.Mascot
import com.kianabites.app.ui.mascot.MascotMood
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

/** What the Today hero can show. Targets are placeholders until onboarding (Phase 2) calculates real ones. */
enum class Metric(val label: String, val unit: String, val target: Double, val pick: (DailyTotals) -> Double) {
    Calories("Calories", "kcal", 2000.0, DailyTotals::calories),
    Protein("Protein", "g", 150.0, DailyTotals::proteinG),
    Carbs("Carbs", "g", 200.0, DailyTotals::carbsG),
    Fat("Fat", "g", 65.0, DailyTotals::fatG),
}

data class TodayUiState(
    val metric: Metric = Metric.Calories,
    val eaten: Double = 0.0,
    val mood: MascotMood = MascotMood.ThumbsUp,
    val insight: String = "",
    val week: List<DayBar> = emptyList(),
) {
    val left: Int get() = (metric.target - eaten).roundToInt()
}

@HiltViewModel
class TodayViewModel @Inject constructor(mealDao: MealEntryDao) : ViewModel() {

    private val selected = MutableStateFlow(Metric.Calories)
    private val today = LocalDate.now()

    val state: StateFlow<TodayUiState> = combine(
        mealDao.observeDailyTotals(today.minusDays(6).toString(), today.toString()),
        selected,
    ) { totals, metric -> build(totals, metric, today, LocalTime.now().hour) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun select(metric: Metric) {
        selected.value = metric
    }

    companion object {
        fun build(totals: List<DailyTotals>, metric: Metric, today: LocalDate, hour: Int): TodayUiState {
            val byDate = totals.associateBy { it.date }
            val todays = byDate[today.toString()]
            val eaten = todays?.let(metric.pick) ?: 0.0
            val calories = todays?.calories ?: 0.0

            val daytime = if (calories > 0) Mascot.moodForCalories(calories, Metric.Calories.target) else MascotMood.ThumbsUp
            val week = (6 downTo 0).map { back ->
                val day = today.minusDays(back.toLong())
                val value = byDate[day.toString()]?.let(metric.pick) ?: 0.0
                DayBar(
                    dayLetter = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    fraction = (value / metric.target).toFloat(),
                    isToday = back == 0,
                )
            }
            return TodayUiState(
                metric = metric,
                eaten = eaten,
                mood = Mascot.moodForHour(hour, daytime),
                insight = Mascot.insight(calories, Metric.Calories.target, hour),
                week = week,
            )
        }
    }
}
