package com.rkexus.ninekey.ui.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.ui.theme.NineKeyPalette
import com.rkexus.ninekey.ui.theme.NineKeyTheme

/**
 * Splash (design 01): the logo with its lit ninth key pulsing, the wordmark and the tagline,
 * and the loading shape near the bottom. Always in the brand's Night colours, like the
 * system's launch screen before it. The Surface keeps touches from reaching the app below.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    Surface(color = NineKeyPalette.Night, contentColor = NineKeyPalette.Text, modifier = modifier.fillMaxSize()) {
        Box {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                NineKeyMark(Modifier.size(132.dp))
                Text("NineKey", style = MaterialTheme.typography.displaySmall)
                Text(
                    "Your old phone games, reimagined.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NineKeyPalette.TextMuted,
                )
            }
            LoadingIndicator(
                color = NineKeyPalette.Backlight,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp).size(48.dp),
            )
        }
    }
}

/**
 * The NineKey logo as in the design's SVG (108-unit grid): Ink tile, eight Key-coloured keys
 * and the lit ninth key, which pulses gently. Decorative: the wordmark next to it says the name.
 */
@Composable
private fun NineKeyMark(modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "lit key").animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lit key alpha",
    )
    Canvas(modifier) {
        val unit = size.minDimension / 108f
        drawRoundRect(NineKeyPalette.Ink, cornerRadius = CornerRadius(30 * unit))
        val keySize = Size(12 * unit, 12 * unit)
        for (row in 0..2) for (col in 0..2) {
            val lit = row == 2 && col == 2
            drawRoundRect(
                color = if (lit) NineKeyPalette.Backlight.copy(alpha = pulse) else NineKeyPalette.Key,
                topLeft = Offset((31 + 17 * col) * unit, (31 + 17 * row) * unit),
                size = keySize,
                cornerRadius = CornerRadius((if (lit) 6 else 4) * unit),
            )
        }
    }
}

@Preview(widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF0B1611)
@Composable
private fun SplashPreview() {
    NineKeyTheme { SplashScreen() }
}
