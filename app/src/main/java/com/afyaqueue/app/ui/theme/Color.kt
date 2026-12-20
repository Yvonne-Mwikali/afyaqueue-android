package com.afyaqueue.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * AfyaQueue palette, carried over from the reference app's theme
 * (warm white page, cream/peach surfaces, orange marks, navy-charcoal ink).
 * Orange marks; it rarely fills: one filled CTA per screen.
 */
@Immutable
data class AfyaColors(
    val background: Color,
    val foreground: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val surfaceTertiary: Color,
    val muted: Color,
    val border: Color,
    val separator: Color,
    val fieldBorder: Color,
    /** Filled CTA / active navigation (AA with white text in light mode). */
    val accent: Color,
    val onAccent: Color,
    /** Icons, wordmark, decoration; never small text. */
    val brandVivid: Color,
    /** Small orange text: eyebrows, links. */
    val brandText: Color,
    /** Peach: icon tiles, pills. */
    val brandSubtle: Color,
    val onBrandSubtle: Color,
    /** Deeper peach for decorative hero shapes. */
    val brandBlob: Color,
    val heroFrom: Color,
    val heroTo: Color,
    /** Icon tile gradient (top-left → bottom-right). */
    val tileFrom: Color,
    val tileTo: Color,
    val ctaFrom: Color,
    val ctaTo: Color,
    /** Orange glow under the primary CTA (transparent in dark mode). */
    val ctaGlow: Color,
    /** Sheets, dialogs and menus. */
    val overlay: Color,
    /** Scrim behind sheets and dialogs. */
    val backdrop: Color,
    /** Neutral control fill (secondary/tertiary buttons). */
    val defaultFill: Color,
    val field: Color,
    /** Secondary button label: accent mixed 80/20 with ink (HeroUI accent-soft-foreground). */
    val accentSoftForeground: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val tintPink: Color,
    val onTintPink: Color,
    val isDark: Boolean,
)

val LightAfyaColors = AfyaColors(
    background = Color(0xFFFFFCFA),
    foreground = Color(0xFF141B34),
    surface = Color(0xFFFFFFFF),
    surfaceSecondary = Color(0xFFFFF7F1),
    surfaceTertiary = Color(0xFFFBEFE5),
    muted = Color(0xFF5F6577),
    border = Color(0xFFF1E7DF),
    separator = Color(0xFFEBE3DC),
    fieldBorder = Color(0xFF958E86),
    accent = Color(0xFFC8460C),
    onAccent = Color(0xFFFFFFFF),
    brandVivid = Color(0xFFEA580C),
    brandText = Color(0xFFC2410C),
    brandSubtle = Color(0xFFFDEBDD),
    onBrandSubtle = Color(0xFFB23F08),
    brandBlob = Color(0xFFFCD9BF),
    heroFrom = Color(0xFFFFF6EE),
    heroTo = Color(0xFFFDE6D3),
    tileFrom = Color(0xFFFFF4EC),
    tileTo = Color(0xFFFDE7D8),
    ctaFrom = Color(0xFFCC4A0B),
    ctaTo = Color(0xFFB23F08),
    ctaGlow = Color(0x47CC4A0B),
    overlay = Color(0xFFFFFFFF),
    backdrop = Color(0x52141B34),
    defaultFill = Color(0xFFF5F1EE),
    field = Color(0xFFFFFFFF),
    accentSoftForeground = Color(0xFFA43D14),
    success = Color(0xFF17804F),
    warning = Color(0xFFE3A008),
    danger = Color(0xFFC8312F),
    tintPink = Color(0xFFFCE4F0),
    onTintPink = Color(0xFFD1468F),
    isDark = false,
)

val DarkAfyaColors = AfyaColors(
    background = Color(0xFF121317),
    foreground = Color(0xFFF5F2EF),
    surface = Color(0xFF1C1D22),
    surfaceSecondary = Color(0xFF23242A),
    surfaceTertiary = Color(0xFF2A2B31),
    muted = Color(0xFFA39E99),
    border = Color(0xFF2A2B31),
    separator = Color(0xFF2E2F35),
    fieldBorder = Color(0xFF7A746E),
    accent = Color(0xFFFF7A33),
    onAccent = Color(0xFF14161D),
    brandVivid = Color(0xFFFF7A33),
    brandText = Color(0xFFFFB38A),
    brandSubtle = Color(0xFF3A2418),
    onBrandSubtle = Color(0xFFFFB38A),
    brandBlob = Color(0xFF4A2C1C),
    heroFrom = Color(0xFF23242A),
    heroTo = Color(0xFF2E241E),
    tileFrom = Color(0xFF2A2B31),
    tileTo = Color(0xFF3A2418),
    ctaFrom = Color(0xFFFF7A33),
    ctaTo = Color(0xFFF2661B),
    ctaGlow = Color(0x00000000),
    overlay = Color(0xFF1F2025),
    backdrop = Color(0x80000000),
    defaultFill = Color(0xFF2A2B31),
    field = Color(0xFF1C1D22),
    accentSoftForeground = Color(0xFFFD9259),
    success = Color(0xFF3DBE7E),
    warning = Color(0xFFF2B53A),
    danger = Color(0xFFF0605A),
    tintPink = Color(0xFF3A2030),
    onTintPink = Color(0xFFF08CC0),
    isDark = true,
)

val LocalAfyaColors = staticCompositionLocalOf { LightAfyaColors }
