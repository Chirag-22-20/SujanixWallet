package com.sujanix.wallet.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sujanix.wallet.R

@OptIn(ExperimentalTextApi::class)
private fun inter(weight: FontWeight) = Font(
    resId = R.font.inter,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Inter = FontFamily(
    inter(FontWeight.Normal),
    inter(FontWeight.Medium),
    inter(FontWeight.SemiBold),
    inter(FontWeight.Bold),
)

private fun style(size: Int, weight: FontWeight, line: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
)

val SxTypography = Typography(
    displayLarge = style(40, FontWeight.Bold, 46, -0.02),
    displayMedium = style(34, FontWeight.Bold, 40, -0.02),
    displaySmall = style(30, FontWeight.Bold, 36, -0.02),
    headlineLarge = style(28, FontWeight.Bold, 34, -0.015),
    headlineMedium = style(24, FontWeight.Bold, 30, -0.01),
    headlineSmall = style(21, FontWeight.Bold, 27, -0.01),
    titleLarge = style(19, FontWeight.SemiBold, 25),
    titleMedium = style(16, FontWeight.SemiBold, 22),
    titleSmall = style(14, FontWeight.SemiBold, 20),
    bodyLarge = style(16, FontWeight.Normal, 24),
    bodyMedium = style(14, FontWeight.Normal, 20),
    bodySmall = style(12, FontWeight.Normal, 17),
    labelLarge = style(16, FontWeight.SemiBold, 22),
    labelMedium = style(13, FontWeight.Medium, 18),
    labelSmall = style(11, FontWeight.SemiBold, 14, 0.14),
)
