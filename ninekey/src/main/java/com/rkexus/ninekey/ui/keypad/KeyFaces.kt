package com.rkexus.ninekey.ui.keypad

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rkexus.ninekey.bridge.GameKey
import com.rkexus.ninekey.bridge.KeypadKey

/**
 * One keypad piece drawn at its 100 % size and scaled by [scale] (text included), inside a box
 * of the scaled size. [pressed] holds the game keys pressed on it right now.
 */
@Composable
fun KeyFace(key: KeypadKey, scale: Float, pressed: Set<GameKey>, modifier: Modifier = Modifier) {
    Box(
        modifier.size((key.baseWidthDp * scale).dp, (key.baseHeightDp * scale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .requiredSize(key.baseWidthDp.dp, key.baseHeightDp.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            when (key) {
                KeypadKey.DPad -> DPadFace(pressed)
                KeypadKey.SoftLeft, KeypadKey.SoftRight -> SoftKeyFace(key.label, key.gameKey in pressed)
                else -> NumberKeyFace(key.label, key.letters, key.gameKey in pressed)
            }
        }
    }
}

@Composable
private fun keyColor(pressed: Boolean): Color {
    val color by animateColorAsState(
        if (pressed) MaterialTheme.colorScheme.surfaceBright else MaterialTheme.colorScheme.surfaceContainerHigh,
        MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "key",
    )
    return color
}

/** Design 10: 52×40, corner 14, number 600 17sp with its letters 500 10sp underneath. */
@Composable
private fun NumberKeyFace(label: String, letters: String?, pressed: Boolean) {
    Box(
        Modifier
            .requiredSize(52.dp, 40.dp)
            .background(keyColor(pressed), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
            )
            if (letters != null) {
                Text(
                    letters,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Medium),
                )
            }
        }
    }
}

/** Design 10: pill 40 high, 600 14sp. */
@Composable
private fun SoftKeyFace(label: String, pressed: Boolean) {
    Box(
        Modifier
            .requiredSize(104.dp, 40.dp)
            .background(keyColor(pressed), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}

/** Design 10: 156 disc, four 52 arrow keys (corner 16) and the round OK key in the middle. */
@Composable
private fun DPadFace(pressed: Set<GameKey>) {
    Box(
        Modifier
            .requiredSize(156.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape),
    ) {
        Arrow(GameKey.Up in pressed, 0f, Modifier.align(Alignment.TopCenter))
        Arrow(GameKey.Down in pressed, 180f, Modifier.align(Alignment.BottomCenter))
        Arrow(GameKey.Left in pressed, 270f, Modifier.align(Alignment.CenterStart))
        Arrow(GameKey.Right in pressed, 90f, Modifier.align(Alignment.CenterEnd))
        val ok by animateColorAsState(
            if (GameKey.Fire in pressed) MaterialTheme.colorScheme.primaryFixed else MaterialTheme.colorScheme.primary,
            MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "ok",
        )
        Box(
            Modifier
                .align(Alignment.Center)
                .requiredSize(48.dp)
                .background(ok, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "OK",
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

/** An arrow key; [rotation] 0 points up. */
@Composable
private fun Arrow(pressed: Boolean, rotation: Float, modifier: Modifier) {
    val tint = if (pressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .requiredSize(52.dp)
            .background(keyColor(pressed), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(12.dp).graphicsLayer { rotationZ = rotation }) {
            // A small filled triangle, as in the design.
            val path = Path().apply {
                moveTo(size.width / 2, size.height * 0.15f)
                lineTo(size.width * 0.95f, size.height * 0.85f)
                lineTo(size.width * 0.05f, size.height * 0.85f)
                close()
            }
            drawPath(path, tint)
        }
    }
}
