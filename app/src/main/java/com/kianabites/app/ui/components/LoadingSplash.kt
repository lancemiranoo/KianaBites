package com.kianabites.app.ui.components

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.kianabites.app.ui.theme.Night
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kianabites.app.R

/**
 * Decoded once per process and kept, so the loading screen never waits on a fresh decode
 * (that wait was the blank screen before Kiana showed up).
 */
private var cached: ImageBitmap? = null

private fun load(res: Resources): ImageBitmap =
    cached ?: BitmapFactory.decodeResource(res, R.drawable.mascot_eating).asImageBitmap().also { cached = it }

/** Call early (from MainActivity) so the art is ready before the first frame. */
fun preloadSplash(res: Resources) {
    load(res)
}

/**
 * Kiana eating fried chicken, drawn exactly like Android 12+'s launch splash (res/drawable/splash_icon.xml):
 * centred on the full screen, 240 dp with a 16% inset, inside a 160 dp circle. The system splash hands
 * over to this without any visible change.
 */
@Composable
fun LoadingSplash(modifier: Modifier = Modifier) {
    val bitmap = load(LocalContext.current.resources)
    val painter = remember(bitmap) { BitmapPainter(bitmap) }
    Box(
        modifier
            .fillMaxSize()
            // Night, not the theme background, so it matches the system splash in light mode too.
            .background(Night)
            .semantics { contentDescription = "Loading" },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(160.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
            // 240 dp minus a 16% inset on each side.
            Image(painter, contentDescription = null, modifier = Modifier.requiredSize(240.dp * 0.68f))
        }
    }
}
