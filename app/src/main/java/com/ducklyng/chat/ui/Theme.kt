package com.ducklyng.chat.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF7A5200),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDF9E),
    onPrimaryContainer = Color(0xFF261900),
    secondary = Color(0xFF6B5C3F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF4E0BB),
    onSecondaryContainer = Color(0xFF241A04),
    tertiary = Color(0xFF4B6546),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFFFBF4),
    onBackground = Color(0xFF1F1B13),
    surface = Color(0xFFFFFBF4),
    onSurface = Color(0xFF1F1B13),
    surfaceVariant = Color(0xFFF0E5D0),
    onSurfaceVariant = Color(0xFF4F4636),
    outline = Color(0xFF817563),
    outlineVariant = Color(0xFFD9CCB5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF3E4),
    surfaceContainer = Color(0xFFF6EEDF),
    surfaceContainerHigh = Color(0xFFF0E8D9),
    surfaceContainerHighest = Color(0xFFEAE2D3),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFC83D),
    onPrimary = Color(0xFF402D00),
    primaryContainer = Color(0xFF5C4300),
    onPrimaryContainer = Color(0xFFFFDF9E),
    secondary = Color(0xFFD7C4A0),
    onSecondary = Color(0xFF3B2F15),
    secondaryContainer = Color(0xFF53452A),
    onSecondaryContainer = Color(0xFFF4E0BB),
    tertiary = Color(0xFFB1CEA9),
    onTertiary = Color(0xFF1E3620),
    background = Color(0xFF14161D),
    onBackground = Color(0xFFE8E2D8),
    surface = Color(0xFF14161D),
    onSurface = Color(0xFFE8E2D8),
    surfaceVariant = Color(0xFF2A2D38),
    onSurfaceVariant = Color(0xFFC9C3B6),
    outline = Color(0xFF938F83),
    outlineVariant = Color(0xFF3A3D49),
    surfaceContainerLowest = Color(0xFF0F1117),
    surfaceContainerLow = Color(0xFF1A1C24),
    surfaceContainer = Color(0xFF1E2029),
    surfaceContainerHigh = Color(0xFF282B35),
    surfaceContainerHighest = Color(0xFF333640),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun DucklyngTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
