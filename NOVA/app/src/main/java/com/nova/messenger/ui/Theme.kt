package com.nova.messenger.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Основная фирменная палитра NOVA — фиолетовый и бирюзовый.
val Violet = Color(0xFF8B5CF6)
val Cyan = Color(0xFF22D3EE)
val Ink = Color(0xFF07080D)
val Graphite = Color(0xFF12141C)
val Navy = Color(0xFF0B1230)
val CardDark = Color(0xFF1A1D29)
val Gold = Color(0xFFFFC857)
val NovaGradient = Brush.linearGradient(listOf(Violet, Cyan))

private val Dark = darkColorScheme(
    primary = Violet, secondary = Cyan, background = Ink, surface = Graphite,
    surfaceVariant = CardDark, onBackground = Color(0xFFEDEEF5), onSurface = Color(0xFFEDEEF5),
    onSurfaceVariant = Color(0xFF9AA0B8), primaryContainer = Color(0xFF2A2250), outline = Color(0xFF3A3F55),
)
private val Light = lightColorScheme(
    primary = Color(0xFF6D3FE0), secondary = Color(0xFF0891B2), background = Color(0xFFF5F6FB),
    surface = Color.White, surfaceVariant = Color(0xFFE9EBF5), onBackground = Color(0xFF14161F),
    onSurface = Color(0xFF14161F), onSurfaceVariant = Color(0xFF5B6076), primaryContainer = Color(0xFFE4DAFF),
)
private val ClockDark = darkColorScheme(
    primary = Color(0xFFE7E7F0), secondary = Color(0xFF9B9BA8), background = Color.Black,
    surface = Color(0xFF030305), surfaceVariant = Color(0xFF09090D),
    onBackground = Color(0xFFF5F5F7), onSurface = Color(0xFFF5F5F7),
    onSurfaceVariant = Color(0xFF858590), primaryContainer = Color(0xFF15151B),
    outline = Color(0xFF292930),
)

@Composable
fun NovaTheme(mode: String, content: @Composable () -> Unit) {
    val scheme = when (mode) {
        "light" -> Light
        "clock" -> ClockDark
        "dark" -> Dark
        else -> if (isSystemInDarkTheme()) Dark else Light
    }
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}
