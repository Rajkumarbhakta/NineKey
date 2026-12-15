package com.rkexus.ninekey.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.rkexus.ninekey.R

// Both fonts are bundled variable TTFs (SIL OFL, licences in assets/licenses) so text works offline.
@OptIn(ExperimentalTextApi::class)
private fun variableFamily(resId: Int, weights: List<Int>) = FontFamily(
    weights.map { w ->
        Font(resId, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

/** Headlines and the wordmark. */
val SpaceGrotesk = variableFamily(R.font.space_grotesk, listOf(500, 600, 700))

/** Everything else. */
val Inter = variableFamily(R.font.inter, listOf(400, 500, 600, 700))

private fun grotesk(size: Int, weight: Int, line: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = SpaceGrotesk,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

private fun inter(size: Int, weight: Int, line: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

/**
 * Type scale mapped from the design (sizes in px at 390 wide = dp):
 * - display: import counter 44, splash wordmark 40
 * - headline: screen titles 36, game title 34, empty-state title 28
 * - title: hero/sheet titles 22–24, section headers 20, list rows 17
 * - body 16 / 15 / 13, labels 16 (buttons) / 14 / 12 (nav)
 */
internal val NineKeyTypography = Typography(
    displayLarge = grotesk(57, 700, 64, -1.0),
    displayMedium = grotesk(44, 700, 52, -1.0),
    displaySmall = grotesk(40, 700, 48, -0.5),
    headlineLarge = grotesk(36, 700, 44, -0.5),
    headlineMedium = grotesk(34, 700, 42, -0.5),
    headlineSmall = grotesk(28, 700, 36),
    titleLarge = grotesk(22, 700, 28),
    titleMedium = grotesk(20, 600, 26),
    titleSmall = inter(17, 600, 24),
    bodyLarge = inter(16, 400, 24),
    bodyMedium = inter(15, 400, 22),
    bodySmall = inter(13, 400, 18),
    labelLarge = inter(16, 600, 24),
    labelMedium = inter(14, 600, 20),
    labelSmall = inter(12, 500, 16),
)

/** Small caps label above a title, e.g. "CONTINUE PLAYING". Use with text.uppercase(). */
val NineKeyOverline = inter(12, 600, 16).copy(letterSpacing = 0.066.em)
