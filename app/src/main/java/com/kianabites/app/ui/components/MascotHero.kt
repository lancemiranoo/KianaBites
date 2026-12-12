package com.kianabites.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kianabites.app.ui.mascot.MascotImage
import com.kianabites.app.ui.mascot.MascotMood
import com.kianabites.app.ui.theme.Lavender
import com.kianabites.app.ui.theme.MoonGold
import com.kianabites.app.ui.theme.NightSurface

/**
 * The header every tab opens with: a night-sky landscape, the mascot standing at the left,
 * and a card on the right holding the tab's key number. Optional chips sit under the card.
 */
@Composable
fun MascotHero(
    title: String,
    subtitle: String,
    mood: MascotMood,
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    chips: List<String> = emptyList(),
    selectedChip: Int = 0,
    onChipSelected: (Int) -> Unit = {},
) {
    Box(modifier.fillMaxWidth()) {
        NightLandscape(Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 12.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(Modifier.fillMaxWidth().height(176.dp)) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.64f),
                ) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                        Text(
                            label.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            value,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            caption,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // Drawn after the card so she stands slightly in front of its left edge.
                MascotImage(
                    mood,
                    Modifier.align(Alignment.BottomStart).offset(x = (-12).dp, y = 8.dp).size(176.dp),
                )
            }
            if (chips.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    chips.forEachIndexed { i, chip ->
                        FilterChip(
                            selected = i == selectedChip,
                            onClick = { onChipSelected(i) },
                            label = { Text(chip) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** Soft illustrated backdrop: night-sky gradient, stars, a faint moon, and rolling hills that fade into the page. */
@Composable
private fun NightLandscape(modifier: Modifier = Modifier) {
    val page = MaterialTheme.colorScheme.background
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF16224A), NightSurface, Color(0xFF2B2F5E))))

        // Stars at fixed spots so the sky doesn't flicker between frames.
        val stars = listOf(0.08f to 0.10f, 0.22f to 0.32f, 0.41f to 0.12f, 0.55f to 0.27f, 0.68f to 0.08f,
            0.83f to 0.20f, 0.93f to 0.38f, 0.33f to 0.46f, 0.76f to 0.44f, 0.14f to 0.55f)
        stars.forEachIndexed { i, (x, y) ->
            drawCircle(Color.White.copy(alpha = if (i % 3 == 0) 0.8f else 0.45f), radius = if (i % 3 == 0) 3f else 2f,
                center = Offset(x * w, y * h))
        }

        // Faint crescent moon, top right.
        val moonC = Offset(w * 0.86f, h * 0.16f)
        val r = h * 0.09f
        drawCircle(MoonGold.copy(alpha = 0.35f), radius = r, center = moonC)
        drawCircle(Color(0xFF1A2650), radius = r * 0.85f, center = moonC + Offset(r * 0.45f, -r * 0.2f))

        // Two rolling hills.
        fun hill(startY: Float, peakX: Float, peakY: Float, color: Color) {
            val p = Path().apply {
                moveTo(0f, h * startY)
                quadraticTo(w * peakX, h * peakY, w, h * (startY + 0.06f))
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(p, color)
        }
        hill(0.62f, 0.7f, 0.42f, Lavender.copy(alpha = 0.22f))
        hill(0.74f, 0.3f, 0.58f, Color(0xFF3A4B7E).copy(alpha = 0.7f))

        // Fade the bottom into the page so the header blends into the content below.
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, page), startY = h * 0.78f, endY = h),
        )
    }
}

