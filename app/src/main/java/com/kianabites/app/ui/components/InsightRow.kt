package com.kianabites.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** One bar of the weekly chart. [fraction] is the value against its target (1.0 = on target). */
data class DayBar(val dayLetter: String, val fraction: Float, val isToday: Boolean)

/** A friendly tip from the mascot on the left, a small 7-day bar chart on the right. */
@Composable
fun InsightRow(
    insight: String,
    chartLabel: String,
    bars: List<DayBar>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard(Modifier.weight(1.5f).fillMaxHeight()) {
            CardLabel("Insight")
            Spacer(Modifier.height(6.dp))
            Text(insight, style = MaterialTheme.typography.bodyMedium)
        }
        SectionCard(Modifier.weight(1f).fillMaxHeight()) {
            CardLabel(chartLabel)
            Spacer(Modifier.height(8.dp))
            WeeklyBars(bars, Modifier.fillMaxWidth().height(72.dp))
            Row(Modifier.fillMaxWidth()) {
                bars.forEach {
                    Text(
                        it.dayLetter,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (it.isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (it.isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun CardLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun WeeklyBars(bars: List<DayBar>, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val fill = MaterialTheme.colorScheme.secondary
    val today = MaterialTheme.colorScheme.primary
    val description = bars.joinToString { "${it.dayLetter} ${(it.fraction * 100).toInt()}%" }
    Canvas(modifier.semantics { contentDescription = "Last 7 days against target: $description" }) {
        if (bars.isEmpty()) return@Canvas
        val slot = size.width / bars.size
        val barW = slot * 0.45f
        val radius = CornerRadius(barW / 2, barW / 2)
        bars.forEachIndexed { i, bar ->
            val x = i * slot + (slot - barW) / 2
            drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), radius)
            val h = size.height * bar.fraction.coerceIn(0f, 1f)
            if (h > 0f) {
                drawRoundRect(
                    if (bar.isToday) today else fill,
                    Offset(x, size.height - h),
                    Size(barW, h),
                    radius,
                )
            }
        }
    }
}
