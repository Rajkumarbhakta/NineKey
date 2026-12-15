package com.rkexus.ninekey

import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Brand palette from the product plan. Spike only: the full scheme comes from the design file later.
private val Ink = Color(0xFF10221B)
private val Key = Color(0xFF2A4A3B)
private val Backlight = Color(0xFFC6F25E)
private val Paper = Color(0xFFF3F1E7)

private val NineKeyDark = darkColorScheme(
    primary = Backlight,
    onPrimary = Ink,
    background = Ink,
    onBackground = Paper,
    surface = Ink,
    onSurface = Paper,
    surfaceContainer = Key,
    onSurfaceVariant = Paper.copy(alpha = 0.72f),
)

@Composable
fun NineKeyTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = NineKeyDark,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
