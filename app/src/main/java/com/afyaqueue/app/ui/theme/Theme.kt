package com.afyaqueue.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** Material slots mapped onto the reference radius scale (see [Radius]). */
val AfyaShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.xl),
    small = RoundedCornerShape(Radius.xxl),
    medium = RoundedCornerShape(Radius.xxl),
    large = RoundedCornerShape(Radius.xxxl),
    extraLarge = RoundedCornerShape(Radius.xxxxl),
)

enum class ThemeMode { System, Light, Dark }

@Composable
fun AfyaQueueTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val c = if (dark) DarkAfyaColors else LightAfyaColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            primaryContainer = c.brandSubtle, onPrimaryContainer = c.onBrandSubtle,
            secondary = c.brandVivid, onSecondary = c.onAccent,
            secondaryContainer = c.brandSubtle, onSecondaryContainer = c.onBrandSubtle,
            background = c.background, onBackground = c.foreground,
            surface = c.surface, onSurface = c.foreground,
            surfaceVariant = c.surfaceSecondary, onSurfaceVariant = c.muted,
            surfaceContainerLowest = c.background, surfaceContainerLow = c.surface,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceSecondary,
            surfaceContainerHighest = c.surfaceTertiary,
            outline = c.fieldBorder, outlineVariant = c.border,
            error = c.danger, onError = c.onAccent,
            scrim = c.backdrop, surfaceTint = c.surface,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            primaryContainer = c.brandSubtle, onPrimaryContainer = c.onBrandSubtle,
            secondary = c.brandVivid, onSecondary = c.onAccent,
            secondaryContainer = c.brandSubtle, onSecondaryContainer = c.onBrandSubtle,
            background = c.background, onBackground = c.foreground,
            surface = c.surface, onSurface = c.foreground,
            surfaceVariant = c.surfaceSecondary, onSurfaceVariant = c.muted,
            surfaceContainerLowest = c.surface, surfaceContainerLow = c.background,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceSecondary,
            surfaceContainerHighest = c.surfaceTertiary,
            outline = c.fieldBorder, outlineVariant = c.border,
            error = c.danger, onError = c.onAccent,
            scrim = c.backdrop, surfaceTint = c.surface,
        )
    }
    // System bar icons follow the app's theme choice, not only the system's.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalAfyaColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = AfyaTypography, shapes = AfyaShapes, content = content)
    }
}

/** `Afya.colors.brandVivid` etc. for brand extensions Material doesn't have. */
object Afya {
    val colors: AfyaColors
        @Composable @ReadOnlyComposable get() = LocalAfyaColors.current
}
