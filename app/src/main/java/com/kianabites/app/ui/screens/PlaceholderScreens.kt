package com.kianabites.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kianabites.app.ui.mascot.Mascot
import com.kianabites.app.ui.mascot.MascotImage
import com.kianabites.app.ui.mascot.MascotMood
import java.time.LocalTime

/** Empty screens for the Phase 1 shell. Each is filled in during Phase 2 and 3. */
@Composable
fun TodayScreen() = EmptyScreen(
    "Today",
    "Calories left, macro rings, water and steps will live here.",
    Mascot.moodForHour(LocalTime.now().hour),
)

@Composable
fun FoodScreen() = EmptyScreen("Food", "Log breakfast, lunch, dinner and snacks.")

@Composable
fun WorkoutsScreen() = EmptyScreen("Workouts", "Strength sets and cardio sessions.", MascotMood.FiredUp)

@Composable
fun CoachScreen() = EmptyScreen("Coach", "Chat with ${Mascot.NAME} about your meals and training.", MascotMood.Happy)

@Composable
internal fun EmptyScreen(
    title: String,
    subtitle: String,
    mood: MascotMood = MascotMood.ThumbsUp,
    footer: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MascotImage(mood, Modifier.size(160.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            Mascot.EMPTY_STATE,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        footer()
    }
}
