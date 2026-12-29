package com.example.droply.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DroplyColors = darkColorScheme(
    primary = Color(0xFFE93B36),
    onPrimary = Color.White,
    secondary = Color(0xFFC9F56A),
    onSecondary = Color(0xFF050505),
    background = Color(0xFF050505),
    onBackground = Color(0xFFF5F5F2),
    surface = Color(0xFF111111),
    onSurface = Color(0xFFF5F5F2),
    surfaceVariant = Color(0xFF191919),
    onSurfaceVariant = Color(0xFF898989),
    outline = Color(0xFF292929),
)

@Composable
fun DroplyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DroplyColors, typography = Typography, content = content)
}
