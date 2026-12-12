package com.kianabites.app.ui.components

import android.content.Context
import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kianabites.app.R
import com.kianabites.app.ui.theme.Night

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

private const val PREFS = "splash"
private const val KEY_ICON_PX = "icon_px"

/**
 * How wide the art is drawn, as a share of the splash icon view. Android draws the icon drawable at
 * 1.5x the view (only the middle two thirds show) and splash_icon.xml insets the art 16% per side.
 */
private const val ART_SHARE = 1.5f * 0.68f

/** Saves the width the system drew its splash icon at, so the in-app screen can match it. */
fun rememberSplashIconSize(context: Context, px: Int) {
    if (px > 0) context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_ICON_PX, px).apply()
}

/**
 * Kiana eating fried chicken, drawn to match Android 12+'s launch splash pixel for pixel: same art,
 * same size (measured from the system splash on this phone), centred on the same night background.
 * Before a measurement exists it falls back to the documented 160 dp icon view.
 */
@Composable
fun LoadingSplash(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = load(context.resources)
    val painter = remember(bitmap) { BitmapPainter(bitmap) }
    val iconPx = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_ICON_PX, 0) }
    val artSize = with(LocalDensity.current) { if (iconPx > 0) (iconPx * ART_SHARE).toDp() else 160.dp * ART_SHARE }
    Box(
        modifier
            .fillMaxSize()
            .background(Night)
            .semantics { contentDescription = "Loading" },
        contentAlignment = Alignment.Center,
    ) {
        Image(painter, contentDescription = null, modifier = Modifier.requiredSize(artSize))
    }
}
