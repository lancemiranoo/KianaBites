package com.kianabites.app.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.kianabites.app.data.local.Micros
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
        MicrosSection(state.micros)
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

/** Fiber, sugar, minerals and vitamins against general daily values, folded away until tapped. */
@Composable
private fun MicrosSection(micros: Micros) {
    var open by rememberSaveable { mutableStateOf(false) }
    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
    Row(
        Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Fiber, minerals & vitamins", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Text(if (open) "Hide" else "Show", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    AnimatedVisibility(open) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
            Micros.Nutrient.entries.forEach { n ->
                val value = n.of(micros)
                val fraction = ((value ?: 0.0) / n.daily).toFloat()
                // For sodium and sugar the daily value is a ceiling, so going over is the warning.
                val warn = n.limit && fraction > 1f
                Column {
                    Row(Modifier.fillMaxWidth()) {
                        Text(n.label, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.weight(1f))
                        Text(
                            (value?.let(n::format) ?: "No data yet") + " · ${if (n.limit) "under" else "of"} ${n.format(n.daily)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { fraction.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                        color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
            Text(
                "Daily values are general adult guides. Foods without this data (most quick adds) aren't counted.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
