package com.afyaqueue.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

/** Spacing on a 4-point grid (reference: design-system/spacing.ts). */
object Spacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val gutter = 16.dp
    val sectionGap = 16.dp
    val itemGap = 10.dp
    val minTouch = 48.dp
}

/** Generous, friendly rounding: cards 24, rows 16, fields 12. */
val AfyaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
        )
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
