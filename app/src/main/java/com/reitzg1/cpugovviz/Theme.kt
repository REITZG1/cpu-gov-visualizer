package com.reitzg1.cpugovviz

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF59E2C2),
    secondary = Color(0xFF7C8CFF),
    tertiary = Color(0xFFBB7CFF),
    background = Color(0xFF07111F),
    surface = Color(0xFF0D1C30),
    surfaceVariant = Color(0xFF10213A),
    onPrimary = Color(0xFF06111B),
    onSecondary = Color(0xFF06111B),
    onBackground = Color(0xFFF6F9FF),
    onSurface = Color(0xFFF6F9FF),
    onSurfaceVariant = Color(0xFFA9B8CC),
    outline = Color(0xFF1E3550),
)

@Composable
fun CpuGovVizTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColorScheme, content = content)
}
