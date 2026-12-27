package com.alexandrsukh.soundlab.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8B6CFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF38276E),
    onPrimaryContainer = Color(0xFFE9E2FF),
    secondary = Color(0xFF00E5C0),
    onSecondary = Color(0xFF00382D),
    secondaryContainer = Color(0xFF0C4A3E),
    onSecondaryContainer = Color(0xFFC9FFF2),
    tertiary = Color(0xFFFFC857),
    background = Color(0xFF0E0F14),
    onBackground = Color(0xFFE8E9F0),
    surface = Color(0xFF14151C),
    onSurface = Color(0xFFE8E9F0),
    surfaceVariant = Color(0xFF1F2130),
    onSurfaceVariant = Color(0xFFB7BAC9),
    outline = Color(0xFF3A3D52),
    error = Color(0xFFFF6B6B)
)

@Composable
fun SoundLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = Typography(),
        content = content
    )
}
