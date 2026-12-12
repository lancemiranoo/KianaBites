package com.kianabites.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Night = Color(0xFF0F1730)
val NightSurface = Color(0xFF1B2A4A)
val MoonGold = Color(0xFFF2C14E)
val Lavender = Color(0xFF9C8CD9)
val Starlight = Color(0xFFEDEFF7)

private val DarkColors = darkColorScheme(
    primary = MoonGold,
    onPrimary = Night,
    secondary = Lavender,
    onSecondary = Night,
    background = Night,
    onBackground = Starlight,
    surface = NightSurface,
    onSurface = Starlight,
    surfaceVariant = Color(0xFF26365A),
    onSurfaceVariant = Color(0xFFC3C8DA),
)

private val LightColors = lightColorScheme(
    primary = NightSurface,
    onPrimary = Starlight,
    secondary = Lavender,
    tertiary = MoonGold,
    background = Color(0xFFF7F6FB),
    surface = Color.White,
)

/** Brand colors on purpose: no dynamic color, dark by default. */
@Composable
fun KianaBitesTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
