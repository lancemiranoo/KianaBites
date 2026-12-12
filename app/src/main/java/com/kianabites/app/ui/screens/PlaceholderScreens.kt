package com.kianabites.app.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kianabites.app.ui.mascot.Mascot

/** Empty screens for the Phase 1 shell. Each is filled in during Phase 2 and 3. */
@Composable
fun TodayScreen() = EmptyScreen("Today", "Calories left, macro rings, water and steps will live here.")

@Composable
fun FoodScreen() = EmptyScreen("Food", "Log breakfast, lunch, dinner and snacks.")

@Composable
fun WorkoutsScreen() = EmptyScreen("Workouts", "Strength sets and cardio sessions.")

@Composable
fun CoachScreen() = EmptyScreen("Coach", "Chat with ${Mascot.NAME} about your meals and training.")

@Composable
internal fun EmptyScreen(
    title: String,
    subtitle: String,
    footer: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(Mascot.avatar),
            contentDescription = null,
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
            modifier = Modifier.size(56.dp),
        )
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
