package com.cliuwu.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CliuwuColors = darkColorScheme(
    primary = Tungsten,
    onPrimary = Ink,
    secondary = Cached,
    onSecondary = Ink,
    background = Ink,
    onBackground = Ivory,
    surface = Surface,
    onSurface = Ivory,
    surfaceVariant = Elevated,
    onSurfaceVariant = Muted,
    outline = Border,
    error = androidx.compose.ui.graphics.Color(0xFFF06B6B),
)

@Composable
fun CliuwuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CliuwuColors,
        typography = CliuwuTypography,
        content = content,
    )
}
