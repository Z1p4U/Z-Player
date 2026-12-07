package com.zplayer.offline.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.zplayer.offline.media.LocalOptions
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PlayerBlue = Color(0xFF1685FF)
private val PlayerDeepBlue = Color(0xFF0965D9)

private val LightColors = lightColorScheme(
    primary = PlayerBlue,
    onPrimary = Color.White,
    secondary = PlayerDeepBlue,
    onSecondary = Color.White,
    background = Color(0xFFFBFCFD),
    onBackground = Color(0xFF152033),
    surface = Color.White,
    onSurface = Color(0xFF152033),
    surfaceVariant = Color(0xFFEDF1F6),
    onSurfaceVariant = Color(0xFF607086),
    outline = Color(0xFFDDE4ED),
)

private val DarkColors = darkColorScheme(
    primary = PlayerBlue,
    onPrimary = Color.White,
    secondary = Color(0xFF68ACFF),
    onSecondary = Color(0xFF071A31),
    background = Color(0xFF121212),
    onBackground = Color(0xFFF3F5F8),
    surface = Color(0xFF1C1D20),
    onSurface = Color(0xFFF3F5F8),
    surfaceVariant = Color(0xFF22252B),
    onSurfaceVariant = Color(0xFFA5B0BF),
    outline = Color(0xFF343941),
)

@Composable
fun ZPlayerTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val options = LocalOptions.current
    val palette = if (darkTheme) DarkColors else LightColors
    val primary = when (options.accent) {
        "Indigo" -> Color(0xFF6667CA)
        "Teal" -> Color(0xFF008678)
        "Coral" -> Color(0xFFB74E36)
        "Violet" -> Color(0xFF9250BD)
        else -> palette.primary
    }
    val density = LocalDensity.current
    val scale = when (options.fontSize) { "Small" -> 0.9f; "Large" -> 1.15f; else -> 1f }
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * scale)) {
    MaterialTheme(
        colorScheme = palette.copy(primary = primary, secondaryContainer = primary.copy(alpha = 0.16f), onSecondaryContainer = primary),
        content = content,
    )
    }
}
