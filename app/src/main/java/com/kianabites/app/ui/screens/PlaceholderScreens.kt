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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.math.roundToInt

/** The Coach tab: the hero header is live, the chat arrives in a later phase. */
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
