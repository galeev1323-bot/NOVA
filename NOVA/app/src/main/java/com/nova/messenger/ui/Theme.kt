package com.nova.messenger.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Violet = Color(0xFFE7E7E7)
val Cyan = Color(0xFFBDBDBD)
val Ink = Color(0xFF050505)
val Graphite = Color(0xFF101010)
val Navy = Color(0xFF050505)
val CardDark = Color(0xFF191919)
val Gold = Color(0xFFFFC857)
val NovaGradient = Brush.linearGradient(listOf(Color(0xFFF4F4F4), Color(0xFF858585)))

private val Dark = darkColorScheme(
    primary = Color(0xFFEDEDED), secondary = Color(0xFFBDBDBD), background = Ink, surface = Graphite,
    surfaceVariant = CardDark, onBackground = Color(0xFFF2F2F2), onSurface = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFF929292), primaryContainer = Color(0xFF292929), outline = Color(0xFF393939),
)
private val Light = lightColorScheme(
    primary = Color(0xFF202020), secondary = Color(0xFF666666), background = Color(0xFFF5F5F5),
    surface = Color.White, surfaceVariant = Color(0xFFEAEAEA), onBackground = Color(0xFF141414),
    onSurface = Color(0xFF141414), onSurfaceVariant = Color(0xFF666666), primaryContainer = Color(0xFFE2E2E2),
)

@Composable
fun NovaTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Typography(), content = content)
}
