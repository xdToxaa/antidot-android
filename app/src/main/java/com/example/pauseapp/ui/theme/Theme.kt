package com.example.pauseapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PauseDarkColorScheme = darkColorScheme(
    primary = InkPrimary,
    onPrimary = CanvasBlack,
    primaryContainer = SurfaceInset,
    onPrimaryContainer = InkPrimary,
    secondary = InkSecondary,
    onSecondary = CanvasBlack,
    secondaryContainer = SurfaceCard,
    onSecondaryContainer = InkPrimary,
    tertiary = SignalAccent,
    onTertiary = InkPrimary,
    background = CanvasBlack,
    onBackground = InkPrimary,
    surface = SurfaceCard,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceInset,
    onSurfaceVariant = InkSecondary,
    outline = InkMuted,
    outlineVariant = Hairline,
    error = SignalAccent,
    onError = InkPrimary,
)

@Composable
fun PauseAppTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = PauseDarkColorScheme,
        typography = Typography,
        content = content,
    )
}
