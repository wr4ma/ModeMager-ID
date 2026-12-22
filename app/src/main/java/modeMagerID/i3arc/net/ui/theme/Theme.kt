package modeMagerID.i3arc.net.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode { DARK, LIGHT, SYSTEM }

@Immutable
data class ModeColors(
    val background: Color,
    val surface: Color,
    val surface2: Color,
    val accent: Color,
    val cyan: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val error: Color,
    val success: Color,
    val warning: Color
)

val DarkModeColors = ModeColors(
    background = DarkBackground,
    surface = DarkSurface,
    surface2 = DarkSurface2,
    accent = DarkAccent,
    cyan = DarkCyan,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    border = DarkBorder,
    error = DarkError,
    success = DarkSuccess,
    warning = DarkWarning
)

val LightModeColors = ModeColors(
    background = LightBackground,
    surface = LightSurface,
    surface2 = LightSurface2,
    accent = LightAccent,
    cyan = LightCyan,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    border = LightBorder,
    error = LightError,
    success = LightSuccess,
    warning = LightWarning
)

val LocalModeColors = staticCompositionLocalOf { DarkModeColors }

object ModeTheme {
    val colors: ModeColors
        @Composable
        get() = LocalModeColors.current
}

@Composable
fun ModeMagerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val c = if (dark) DarkModeColors else LightModeColors

    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent,
            secondary = c.cyan,
            onPrimary = Color(0xFF060908),
            background = c.background,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.surface2,
            onSurfaceVariant = c.textSecondary,
            outline = c.border,
            error = c.error
        )
    } else {
        lightColorScheme(
            primary = c.accent,
            secondary = c.cyan,
            onPrimary = Color(0xFFFFFFFF),
            background = c.background,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.surface2,
            onSurfaceVariant = c.textSecondary,
            outline = c.border,
            error = c.error
        )
    }

    CompositionLocalProvider(LocalModeColors provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
