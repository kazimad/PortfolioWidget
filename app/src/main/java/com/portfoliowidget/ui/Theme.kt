package com.portfoliowidget.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.portfoliowidget.data.ThemeMode

/** Brand palette shared by the app and the widget. */
object Palette {
    object Dark {
        val background = Color(0xFF0E1116)
        val surface = Color(0xFF171B22)
        val surfaceHigh = Color(0xFF1F2530)
        val text = Color(0xFFE6EAF0)
        val muted = Color(0xFF8B95A5)
        val outline = Color(0xFF3A4352)
        val accent = Color(0xFF4ADE80)
        val up = Color(0xFF4ADE80)
        val down = Color(0xFFF87171)
    }

    object Light {
        val background = Color(0xFFF4F6F9)
        val surface = Color(0xFFFFFFFF)
        val surfaceHigh = Color(0xFFEDF0F4)
        val text = Color(0xFF111827)
        val muted = Color(0xFF5B6472)
        val outline = Color(0xFFC5CBD5)
        val accent = Color(0xFF15803D)
        val up = Color(0xFF15803D)
        val down = Color(0xFFDC2626)
    }
}

@Immutable
data class MarketColors(val up: Color, val down: Color)

val LocalMarketColors = staticCompositionLocalOf { MarketColors(Palette.Dark.up, Palette.Dark.down) }

private val DarkScheme = with(Palette.Dark) {
    darkColorScheme(
        primary = accent,
        onPrimary = background,
        secondary = accent,
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = muted,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = surface,
        secondaryContainer = surfaceHigh,
        onSecondaryContainer = text,
        outline = outline,
        outlineVariant = outline,
        error = down,
    )
}

private val LightScheme = with(Palette.Light) {
    lightColorScheme(
        primary = accent,
        onPrimary = Color.White,
        secondary = accent,
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = muted,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = surface,
        secondaryContainer = Color(0xFFDCFCE7),
        onSecondaryContainer = text,
        outline = outline,
        outlineVariant = outline,
        error = down,
    )
}

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    val market = if (dark) MarketColors(Palette.Dark.up, Palette.Dark.down)
    else MarketColors(Palette.Light.up, Palette.Light.down)
    CompositionLocalProvider(LocalMarketColors provides market) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
    }
}
