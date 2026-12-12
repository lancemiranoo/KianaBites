package com.kianabites.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A shimmering outline of the Today tab, shown while the app works out where to go after sign-in,
 * so no other page flashes up first.
 */
@Composable
fun TodaySkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -600f,
        targetValue = 1600f,
        animationSpec = infiniteRepeatable(tween(1_200, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX",
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val shine = MaterialTheme.colorScheme.surface
    val brush = Brush.linearGradient(
        colors = listOf(base, shine.copy(alpha = 0.9f), base),
        start = Offset(x, 0f),
        end = Offset(x + 500f, 250f),
    )

    @Composable
    fun Bone(width: Dp?, height: Dp, shape: Shape = RoundedCornerShape(8.dp), m: Modifier = Modifier) {
        Box(
            m.then(if (width == null) Modifier.fillMaxWidth() else Modifier.width(width))
                .height(height)
                .clip(shape)
                .background(brush),
        )
    }

    Column(
        modifier
            .fillMaxSize()
            .statusBarsPadding()
            .semantics { contentDescription = "Loading" },
    ) {
        // Hero: title, date, mascot spot and the number card.
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 12.dp)) {
            Bone(120.dp, 30.dp)
            Spacer(Modifier.height(8.dp))
            Bone(170.dp, 16.dp)
            Box(Modifier.fillMaxWidth().height(176.dp)) {
                Bone(110.dp, 130.dp, RoundedCornerShape(55.dp), Modifier.align(Alignment.CenterStart))
                Box(Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.64f)) {
                    Bone(null, 132.dp, RoundedCornerShape(24.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(4) { Bone(68.dp, 32.dp, RoundedCornerShape(16.dp)) }
            }
        }
        // Insight and chart cards.
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) { Bone(null, 150.dp, RoundedCornerShape(20.dp)) }
                Box(Modifier.weight(1f)) { Bone(null, 150.dp, RoundedCornerShape(20.dp)) }
            }
            Bone(null, 72.dp, RoundedCornerShape(20.dp))
        }
        Spacer(Modifier.weight(1f))
        // Bottom bar.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            repeat(5) { Bone(28.dp, 28.dp, RoundedCornerShape(14.dp)) }
        }
    }
}
