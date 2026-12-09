package com.nova.messenger.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Основная фирменная палитра NOVA — фиолетовый и бирюзовый.
val Violet = Color(0xFF3390EC)
val Cyan = Color(0xFF58A9F5)
val Ink = Color(0xFF0E1621)
val Graphite = Color(0xFF17212B)
val Navy = Color(0xFF182533)
val CardDark = Color(0xFF202B36)
val Gold = Color(0xFFFFC857)
val NovaGradient = Brush.linearGradient(listOf(Violet, Cyan))

private val Dark = darkColorScheme(
    primary = Violet, secondary = Cyan, background = Ink, surface = Graphite,
    surfaceVariant = CardDark, onBackground = Color(0xFFEDEEF5), onSurface = Color(0xFFEDEEF5),
    onSurfaceVariant = Color(0xFF9AA0B8), primaryContainer = Color(0xFF203A52), outline = Color(0xFF2B3948),
)
private val Light = lightColorScheme(
    primary = Color(0xFF3390EC), secondary = Color(0xFF2A9DDB), background = Color(0xFFF5F6FB),
    surface = Color.White, surfaceVariant = Color(0xFFE9EBF5), onBackground = Color(0xFF14161F),
    onSurface = Color(0xFF14161F), onSurfaceVariant = Color(0xFF5B6076), primaryContainer = Color(0xFFDCEEFF),
)
private val ClockDark = darkColorScheme(
    primary = Color(0xFF3390EC), secondary = Color(0xFF9BABB9), background = Color.Black,
    surface = Color(0xFF030305), surfaceVariant = Color(0xFF09090D),
    onBackground = Color(0xFFF5F5F7), onSurface = Color(0xFFF5F5F7),
    onSurfaceVariant = Color(0xFF858590), primaryContainer = Color(0xFF1D3448),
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
