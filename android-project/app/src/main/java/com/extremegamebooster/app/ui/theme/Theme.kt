package com.extremegamebooster.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val OledBlack = Color(0xFF000000)
val SurfaceObsidian = Color(0xFF0C0E12)
val SurfaceElevated = Color(0xFF14181F)
val BorderHairline = Color(0xFF232833)
val AccentLime = Color(0xFFB6FF2E)
val TextPrimary = Color(0xFFF1F3F5)
val TextSecondary = Color(0xFF94A0B0)
val SignalAmber = Color(0xFFF59E0B)
val SignalRed = Color(0xFFEF4444)

private val ExtremeColorScheme = darkColorScheme(
    primary = AccentLime,
    onPrimary = OledBlack,
    secondary = TextSecondary,
    onSecondary = OledBlack,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = SurfaceObsidian,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderHairline,
    error = SignalRed,
    onError = Color.White
)

@Composable
fun ExtremeGameBoosterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ExtremeColorScheme,
        typography = BoosterTypography,
        content = content
    )
}
