package com.kianabites.app.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kianabites.app.ui.components.InsightRow
import com.kianabites.app.ui.components.MascotHero
import com.kianabites.app.ui.components.TabPage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TodayScreen(viewModel: TodayViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val m = state.metric
    val over = state.left < 0

    TabPage(
        hero = {
            MascotHero(
                title = "Today",
                subtitle = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),
                mood = state.mood,
                label = if (over) "${m.label} over" else "${m.label} left",
                value = "%,d %s".format(abs(state.left), m.unit),
                caption = "%,d of %,d %s eaten".format(state.eaten.roundToInt(), state.target, m.unit),
                chips = Metric.entries.map { it.label },
                selectedChip = m.ordinal,
                onChipSelected = { viewModel.select(Metric.entries[it]) },
            )
        },
    ) {
        InsightRow(
            insight = state.insight,
            chartLabel = "${m.label} · 7 days",
            bars = state.week,
        )
        DailyProgressCard(state, onAddWater = viewModel::addWater, onUndoWater = viewModel::undoWater)
    }
}
