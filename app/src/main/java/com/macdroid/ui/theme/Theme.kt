package com.macdroid.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.macdroid.R
import com.macdroid.core.Mac

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

data class AccentColor(val name: String, val color: Color)

val Accents = listOf(
    AccentColor("Blue", Color(0xFF0A84FF)),
    AccentColor("Purple", Color(0xFFA550D8)),
    AccentColor("Pink", Color(0xFFF74F9E)),
    AccentColor("Red", Color(0xFFFF5257)),
    AccentColor("Orange", Color(0xFFF7821B)),
    AccentColor("Yellow", Color(0xFFFFC600)),
    AccentColor("Green", Color(0xFF62BA46)),
    AccentColor("Graphite", Color(0xFF8C8C8C)),
)

@Immutable
data class MacColors(
    val dark: Boolean,
    val accent: Color,
    val window: Color,
    val content: Color,
    val sidebar: Color,
    val titlebar: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val separator: Color,
    val control: Color,
    val controlBorder: Color,
    val hover: Color,
    val selection: Color,
    val menu: Color,
    val menuBorder: Color,
    val menuBar: Color,
    val menuBarText: Color,
    val field: Color,
    val shadow: Color,
    val alternateRow: Color,
)

fun macColors(dark: Boolean, accent: Color, reduceTransparency: Boolean): MacColors {
    val a = if (reduceTransparency) 1f else 0.86f
    return if (dark) MacColors(
        dark = true, accent = accent,
        window = Color(0xFF2A2A2C), content = Color(0xFF1E1E1E), sidebar = Color(0xFF2B2B2E),
        titlebar = Color(0xFF353538), text = Color(0xFFF2F2F7), textSecondary = Color(0xFFAEAEB2),
        textTertiary = Color(0xFF75757A), separator = Color(0x33FFFFFF), control = Color(0xFF4A4A4D),
        controlBorder = Color(0x26FFFFFF), hover = Color(0x1AFFFFFF), selection = accent.copy(alpha = 0.85f),
        menu = Color(0xFF2C2C2E).copy(alpha = if (reduceTransparency) 1f else 0.94f), menuBorder = Color(0x40FFFFFF),
        menuBar = Color(0xFF1C1C1E).copy(alpha = if (reduceTransparency) 1f else 0.55f), menuBarText = Color.White,
        field = Color(0xFF1C1C1E), shadow = Color(0xAA000000), alternateRow = Color(0x08FFFFFF),
    ) else MacColors(
        dark = false, accent = accent,
        window = Color(0xFFECECEC), content = Color.White, sidebar = Color(0xFFE5E3E8).copy(alpha = a.coerceAtLeast(0.97f)),
        titlebar = Color(0xFFE8E6EA), text = Color(0xFF1D1D1F), textSecondary = Color(0xFF6E6E73),
        textTertiary = Color(0xFFA1A1A6), separator = Color(0x1F000000), control = Color.White,
        controlBorder = Color(0x26000000), hover = Color(0x12000000), selection = accent,
        menu = Color(0xFFF6F6F6).copy(alpha = if (reduceTransparency) 1f else 0.95f), menuBorder = Color(0x26000000),
        menuBar = Color(0xFFF5F5F7).copy(alpha = if (reduceTransparency) 1f else 0.62f), menuBarText = Color(0xFF1D1D1F),
        field = Color.White, shadow = Color(0x55000000), alternateRow = Color(0x08000000),
    )
}

val LocalMacColors = staticCompositionLocalOf { macColors(false, Accents[0].color, false) }

object MacTheme {
    val colors: MacColors @Composable get() = LocalMacColors.current
}

@Composable
fun isDarkAppearance(): Boolean = when (Mac.settings.appearance) {
    "dark" -> true
    "light" -> false
    else -> isSystemInDarkTheme()
}

@Composable
fun MacDroidTheme(content: @Composable () -> Unit) {
    val s = Mac.settings
    val dark = isDarkAppearance()
    val accent = Accents.getOrElse(s.accent) { Accents[0] }.color
    val colors = macColors(dark, accent, s.reduceTransparency)
    val scheme = if (dark) darkColorScheme(primary = accent, surface = colors.window, background = colors.content)
    else lightColorScheme(primary = accent, surface = colors.window, background = colors.content)
    val base = TextStyle(fontFamily = Inter, fontSize = 13.sp, color = colors.text, letterSpacing = (-0.08).sp)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalMacColors provides colors,
            LocalTextStyle provides base,
            LocalContentColor provides colors.text,
            LocalTextSelectionColors provides TextSelectionColors(accent, accent.copy(alpha = 0.35f)),
            content = content,
        )
    }
}
