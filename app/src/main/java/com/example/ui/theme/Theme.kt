package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StudioDarkColorScheme =
  darkColorScheme(
    primary = StudioCyan,
    onPrimary = StudioBgDeep,
    primaryContainer = StudioCyanDim,
    onPrimaryContainer = StudioTextPrimary,
    secondary = StudioCrimson,
    onSecondary = StudioTextPrimary,
    secondaryContainer = StudioCrimsonDim,
    onSecondaryContainer = StudioTextPrimary,
    tertiary = StudioEmerald,
    background = StudioBgDeep,
    onBackground = StudioTextPrimary,
    surface = StudioPanelBg,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceCard,
    onSurfaceVariant = StudioTextSecondary,
    outline = StudioBorder,
    outlineVariant = StudioBorderBright,
  )

@Composable
fun KineCutStudioTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = StudioDarkColorScheme,
    typography = Typography,
    content = content,
  )
}
