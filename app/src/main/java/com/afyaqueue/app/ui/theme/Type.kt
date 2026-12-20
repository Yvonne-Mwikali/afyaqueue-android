package com.afyaqueue.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.afyaqueue.app.R

val NunitoSans = FontFamily(
    Font(R.font.nunito_sans_regular, FontWeight.Normal),
    Font(R.font.nunito_sans_medium, FontWeight.Medium),
    Font(R.font.nunito_sans_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_sans_bold, FontWeight.Bold),
)

/** Tailwind `tracking-tight`, which HeroUI applies to every heading. */
private val Tight = (-0.025).em

/*
 * Lines are centred in their line box like React Native (no extra font
 * padding, line height split evenly above and below), so a 16/24 label sits
 * where it does in the reference.
 */
private val RnLineHeight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun style(size: Float, line: Float, weight: FontWeight, tight: Boolean = false) = TextStyle(
    fontFamily = NunitoSans,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = if (tight) Tight else 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = RnLineHeight,
)

/**
 * Text roles from the reference (design-system/typography.ts), resolved to
 * the HeroUI type scale they use: h1 36/40 · h2 30/36 · h3 24/32 · h4 20/28 ·
 * h5 18/28 · h6 16/24 (headings tracking-tight) · body 16/28 · body-sm 14/24 ·
 * body-xs 12/20, plus the AfyaQueue sizes title 22, label 13, micro 11 and
 * wordmark 28. Weight carries hierarchy more than size.
 */
object AfyaType {
    /** Rare: onboarding headlines (h1). */
    val display = style(36f, 40f, FontWeight.Bold, tight = true)
    /** Top-of-screen title when not in a header (h2, 30). */
    val screenTitle = style(30f, 36f, FontWeight.Bold, tight = true)
    /** Title of a tab screen under the brand row ("My Appointments", 24). */
    val pageTitle = style(24f, 32f, FontWeight.Bold, tight = true)
    /** The patient's own queue number (48). */
    val queueNumber = style(48f, 48f, FontWeight.Bold, tight = true)
    /** Prominent numbers: counts (h2). */
    val metric = style(30f, 36f, FontWeight.Bold, tight = true)
    /** The AfyaQueue wordmark (28). */
    val wordmark = style(28f, 34f, FontWeight.Bold, tight = true)
    /** Greetings and the title of a primary card (22). */
    val cardTitle = style(22f, 28f, FontWeight.Bold, tight = true)
    /** Section headings (20). */
    val sectionTitle = style(20f, 28f, FontWeight.Bold, tight = true)
    /** Primary line inside secondary cards; pushed-screen titles (18). */
    val cardPrimary = style(18f, 28f, FontWeight.SemiBold, tight = true)
    /** List-item or tile title (16). */
    val itemTitle = style(16f, 24f, FontWeight.Bold, tight = true)
    /** Default running text. */
    val body = style(16f, 28f, FontWeight.Normal)
    val bodyStrong = style(16f, 28f, FontWeight.SemiBold)
    /** Compact single-line values in icon rows (16 on a 24 line). */
    val detail = style(16f, 24f, FontWeight.Normal)
    /** List row title (ListGroup item, 16 medium). */
    val rowTitle = style(16f, 24f, FontWeight.Medium)
    /** Field label (HeroUI Label, 16 medium). */
    val label = style(16f, 24f, FontWeight.Medium)
    /** Button label (16; PrimaryButton semibold, others medium). */
    val button = style(16f, 24f, FontWeight.SemiBold)
    /** Short orange label above a card title (13). Use with brandText. */
    val eyebrow = style(13f, 18f, FontWeight.SemiBold)
    /** Labels under icon tiles (13). */
    val tileLabel = style(13f, 18f, FontWeight.Normal)
    /** Supporting text: metadata, timestamps, helper text (body-sm). */
    val supporting = style(14f, 24f, FontWeight.Normal)
    /** Supporting text in multi-line blocks (leading-5 override). */
    val supportingTight = style(14f, 20f, FontWeight.Normal)
    /** Captions, tab labels, status text (body-xs). */
    val caption = style(12f, 20f, FontWeight.Normal)
    /** Quiet context labels such as stepper steps (11). */
    val micro = style(11f, 14f, FontWeight.Normal)
}

/**
 * Material slots mapped onto the roles so components that read
 * MaterialTheme.typography still land on the reference scale.
 */
val AfyaTypography = Typography(
    displayLarge = AfyaType.display,
    displayMedium = AfyaType.screenTitle,
    displaySmall = AfyaType.wordmark,
    headlineLarge = AfyaType.screenTitle,
    headlineMedium = AfyaType.pageTitle,
    headlineSmall = AfyaType.cardTitle,
    titleLarge = AfyaType.sectionTitle,
    titleMedium = AfyaType.cardPrimary,
    titleSmall = AfyaType.itemTitle,
    bodyLarge = AfyaType.detail,
    bodyMedium = AfyaType.supportingTight,
    bodySmall = style(12f, 16f, FontWeight.Normal),
    labelLarge = AfyaType.button,
    labelMedium = style(14f, 20f, FontWeight.SemiBold),
    labelSmall = style(12f, 16f, FontWeight.Medium),
)
