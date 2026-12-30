package com.Nuzhat.assistant.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.Nuzhat.assistant.data.ThemeMode

val LocalNovaColors = staticCompositionLocalOf { DarkNovaColors }
val LocalNovaReducedMotion = staticCompositionLocalOf { false }

private fun darkScheme(c: NovaColorScheme) = darkColorScheme(
    primary = c.accent,
    onPrimary = c.onAccent,
    secondary = c.accentSecondary,
    background = c.background,
    onBackground = c.textPrimary,
    surface = c.surface,
    onSurface = c.textPrimary,
    surfaceVariant = c.surfaceRaised,
    onSurfaceVariant = c.textSecondary,
    error = c.error,
    outline = c.surfaceBorder,
)

private fun lightScheme(c: NovaColorScheme) = lightColorScheme(
    primary = c.accent,
    onPrimary = c.onAccent,
    secondary = c.accentSecondary,
    background = c.background,
    onBackground = c.textPrimary,
    surface = c.surface,
    onSurface = c.textPrimary,
    surfaceVariant = c.surfaceRaised,
    onSurfaceVariant = c.textSecondary,
    error = c.error,
    outline = c.surfaceBorder,
)

@Composable
fun NovaTheme(
    mode: ThemeMode = ThemeMode.DARK,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val nova = if (dark) DarkNovaColors else LightNovaColors
    val scheme = if (dark) darkScheme(nova) else lightScheme(nova)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = nova.background.toArgb()
            window.navigationBarColor = nova.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(
        LocalNovaColors provides nova,
        LocalNovaReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = androidx.compose.material3.Typography(),
            content = content,
        )
    }
}

object NovaThemeTokens {
    val colors: NovaColorScheme @Composable get() = LocalNovaColors.current
    val reducedMotion: Boolean @Composable get() = LocalNovaReducedMotion.current
}
