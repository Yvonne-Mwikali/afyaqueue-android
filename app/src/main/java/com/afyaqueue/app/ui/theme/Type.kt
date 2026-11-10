package com.afyaqueue.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.afyaqueue.app.R

val NunitoSans = FontFamily(
    Font(R.font.nunito_sans_regular, FontWeight.Normal),
    Font(R.font.nunito_sans_medium, FontWeight.Medium),
    Font(R.font.nunito_sans_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_sans_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontFamily = NunitoSans, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

/**
 * Roles from the reference app: weight carries hierarchy more than size.
 * wordmark 28 · page title 22 · card title 20 · section 18 · body 16 ·
 * supporting/eyebrow 14 · caption 13 · micro 11.
 */
val AfyaTypography = Typography(
    displaySmall = style(28, 34, FontWeight.Bold),
    headlineSmall = style(22, 28, FontWeight.Bold),
    titleLarge = style(20, 26, FontWeight.Bold),
    titleMedium = style(18, 24, FontWeight.Bold),
    titleSmall = style(16, 22, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(16, 22, FontWeight.SemiBold),
    labelMedium = style(14, 20, FontWeight.SemiBold),
    labelSmall = style(11, 14, FontWeight.SemiBold),
)
