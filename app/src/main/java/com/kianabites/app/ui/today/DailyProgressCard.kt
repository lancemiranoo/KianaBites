package com.kianabites.app.ui.today

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kianabites.app.ui.components.CardLabel
import com.kianabites.app.ui.components.SectionCard
import kotlin.math.roundToInt

/** Bar colours: one per nutrient, picked to read on the dark navy cards. */
private val CaloriesColor = Color(0xFFF2C14E)
private val ProteinColor = Color(0xFFFF8A65)
private val CarbsColor = Color(0xFF81C784)
private val FatColor = Color(0xFFBA68C8)
private val WaterColor = Color(0xFF4FC3F7)

/** Today's calories, macros and water against their targets, with quick buttons to log water. */
@Composable
fun DailyProgressCard(
    state: TodayUiState,
    onAddWater: (Int) -> Unit,
    onUndoWater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = state.totals
    val targets = state.targets
    SectionCard(modifier.fillMaxWidth()) {
        CardLabel("Today's progress")
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ProgressLine("Calories", t?.calories ?: 0.0, targets.calories, "kcal", CaloriesColor)
            ProgressLine("Protein", t?.proteinG ?: 0.0, targets.proteinG, "g", ProteinColor)
            ProgressLine("Carbs", t?.carbsG ?: 0.0, targets.carbsG, "g", CarbsColor)
            ProgressLine("Fat", t?.fatG ?: 0.0, targets.fatG, "g", FatColor)
            ProgressLine("Water", state.waterMl.toDouble(), targets.waterMl, "ml", WaterColor)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistChip(onClick = { onAddWater(250) }, label = { Text("+250 ml") })
            AssistChip(onClick = { onAddWater(500) }, label = { Text("+500 ml") })
            Spacer(Modifier.weight(1f))
            if (state.waterMl > 0) TextButton(onClick = onUndoWater) { Text("Undo") }
        }
    }
}

@Composable
private fun ProgressLine(label: String, value: Double, target: Int, unit: String, color: Color) {
    val fraction = if (target > 0) (value / target).toFloat() else 0f
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), label = "progress-$label")
    val over = fraction > 1f
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(
                "%,d / %,d %s".format(value.roundToInt(), target, unit),
                style = MaterialTheme.typography.bodySmall,
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { shown },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = if (over) MaterialTheme.colorScheme.error else color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}
