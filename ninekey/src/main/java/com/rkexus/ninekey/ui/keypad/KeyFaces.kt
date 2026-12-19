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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import com.rkexus.ninekey.bridge.GameKey
import com.rkexus.ninekey.bridge.KeypadKey
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height

/**
 * One keypad piece drawn at its 100 % size and scaled by [scale] (text included), inside a box
 * of the scaled size. [pressed] holds the game keys pressed on it right now.
 */
@Composable
fun KeyFace(key: KeypadKey, scale: Float, pressed: Set<GameKey>, modifier: Modifier = Modifier, widthStretch: Float = 1f) {
    Box(
        modifier.size((key.baseWidthDp * scale * widthStretch).dp, (key.baseHeightDp * scale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .requiredSize((key.baseWidthDp * widthStretch).dp, key.baseHeightDp.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            when (key) {
                KeypadKey.DPad -> DPadFace(pressed)
                KeypadKey.SoftLeft, KeypadKey.SoftRight -> SoftKeyFace(key.label, key.gameKey in pressed)
                KeypadKey.KeyA, KeypadKey.KeyB, KeypadKey.Call, KeypadKey.End -> ExtraKeyFace(key, key.gameKey in pressed)
                else -> NumberKeyFace(key.label, key.letters, key.gameKey in pressed, widthStretch)
            }
        }
    }
}

/** A key's fill and label colour; high contrast is black on white outline, white when pressed. */
private data class KeyColors(val fill: Color, val content: Color, val subtle: Color, val outline: Color?, val shade: Color? = null)

@Composable
private fun keyColors(pressed: Boolean): KeyColors {
    val highContrast = LocalKeypadStyle.current.highContrast
    val skin = LocalKeypadStyle.current.activeSkin
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        when {
            highContrast -> if (pressed) Color.White else Color.Black
            skin != null -> if (pressed) skin.keyPressed else skin.keyFill
            pressed -> scheme.surfaceBright
            else -> scheme.surfaceContainerHigh
        },
        MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "key",
    )
    return if (highContrast) {
        val content = if (pressed) Color.Black else Color.White
        KeyColors(fill, content, content, Color.White)
    } else if (skin != null) {
        KeyColors(fill, skin.keyContent, skin.keySubtle, null, skin.keyShade)
    } else {
        KeyColors(fill, scheme.onSurface, scheme.onSurfaceVariant, null)
    }
}

/** The key's background, with the high-contrast outline when there is one. */
private fun Modifier.keyBackground(colors: KeyColors, shape: Shape): Modifier =
    // A skin's keys stand a little off the body: a darker copy of the key, 2.5 dp lower, behind it.
    (if (colors.shade != null) {
        drawBehind {
            translate(top = 2.5.dp.toPx()) { drawOutline(shape.createOutline(size, layoutDirection, this), colors.shade) }
        }
    } else {
        this
    })
        .background(colors.fill, shape)
        .then(if (colors.outline != null) Modifier.border(2.dp, colors.outline, shape) else Modifier)

/**
 * Label size in sp that ignores the phone's font size (the keys don't grow with it) and
 * follows the keypad text size setting instead.
 */
@Composable
private fun keySp(size: Float): TextUnit {
    val density = LocalDensity.current
    return (size * LocalKeypadStyle.current.textScale / density.fontScale).sp
}

/** Design 10: 52×40, corner 14, number 600 17sp with its letters 500 10sp underneath. */
@Composable
private fun NumberKeyFace(label: String, letters: String?, pressed: Boolean, widthStretch: Float = 1f) {
    val colors = keyColors(pressed)
    val style = LocalKeypadStyle.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .requiredSize((52 * widthStretch).dp, 40.dp)
            .keyBackground(colors, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (style.activeSkin != null) {
            // On a handset the letters sit beside the number, small, on its baseline (2 ABC).
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    label,
                    color = colors.content,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = keySp(19f),
                        lineHeight = keySp(22f),
                        fontWeight = FontWeight.Medium,
                    ),
                )
                if (letters != null && style.showLetters) {
                    Text(
                        letters.uppercase(),
                        color = colors.subtle,
                        modifier = Modifier.padding(start = 3.dp, bottom = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = keySp(8f),
                            lineHeight = keySp(9f),
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }
            return@Box
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label,
                color = colors.content,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = keySp(17f),
                    lineHeight = keySp(18f),
                    fontWeight = if (style.highContrast) FontWeight.Bold else FontWeight.SemiBold,
                ),
            )
            if (letters != null && style.showLetters) {
                Text(
                    letters,
                    color = colors.subtle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = keySp(10f),
                        lineHeight = keySp(11f),
                        fontWeight = if (style.highContrast) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

/** Design 10: pill 40 high, 600 14sp. Long labels shrink to fit at the bigger text sizes. */
@Composable
private fun SoftKeyFace(label: String, pressed: Boolean) {
    val colors = keyColors(pressed)
    val target = keySp(14f)
    if (LocalKeypadStyle.current.activeSkin != null) {
        // On a handset the soft keys are short pills with a dash (the key's name is read out by the keypad).
        Box(Modifier.requiredSize(104.dp, 40.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.requiredSize(72.dp, 40.dp).keyBackground(colors, CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.width(16.dp).height(2.5.dp).background(colors.content, CircleShape))
            }
        }
        return
    }
    Box(
        Modifier
            .requiredSize(104.dp, 40.dp)
            .keyBackground(colors, CircleShape)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = colors.content,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (LocalKeypadStyle.current.highContrast) FontWeight.Bold else FontWeight.SemiBold,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = (10f / LocalDensity.current.fontScale).sp, maxFontSize = target),
        )
    }
}

/**
 * The extra keys: 40 round. A and B show their letter; Call is a green handset and End a red
 * one turned down, as on the phones.
 */
@Composable
private fun ExtraKeyFace(key: KeypadKey, pressed: Boolean) {
    val colors = keyColors(pressed)
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .requiredSize(40.dp)
            .keyBackground(colors, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when (key) {
            KeypadKey.Call, KeypadKey.End -> {
                val end = key == KeypadKey.End
                // Pressed high-contrast keys are white, so the handset turns black there.
                val tint = when {
                    LocalKeypadStyle.current.highContrast && pressed -> Color.Black
                    end -> LocalKeypadStyle.current.activeSkin?.endTint ?: scheme.error
                    else -> LocalKeypadStyle.current.activeSkin?.callTint ?: scheme.primary
                }
                Icon(
                    NineKeyIcons.Handset,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp).rotate(if (end) 135f else 0f),
                )
            }
            else -> Text(
                key.label,
                color = colors.content,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = keySp(16f),
                    lineHeight = keySp(18f),
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

/** Design 10: 156 disc, four 52 arrow keys (corner 16) and the round OK key in the middle. */
@Composable
private fun DPadFace(pressed: Set<GameKey>) {
    val highContrast = LocalKeypadStyle.current.highContrast
    val skin = LocalKeypadStyle.current.activeSkin
    Box(
        Modifier
            .requiredSize(156.dp)
            .background(
                when {
                    highContrast -> Color.Black
                    skin != null -> skin.padDisc
                    else -> MaterialTheme.colorScheme.surfaceContainer
                },
                CircleShape,
            )
            .then(if (skin != null && !highContrast) Modifier.border(2.dp, skin.padRing, CircleShape) else Modifier),
    ) {
        Arrow(GameKey.Up in pressed, 0f, Modifier.align(Alignment.TopCenter))
        Arrow(GameKey.Down in pressed, 180f, Modifier.align(Alignment.BottomCenter))
        Arrow(GameKey.Left in pressed, 270f, Modifier.align(Alignment.CenterStart))
        Arrow(GameKey.Right in pressed, 90f, Modifier.align(Alignment.CenterEnd))
        val ok by animateColorAsState(
            when {
                skin != null -> if (GameKey.Fire in pressed) skin.okPressed else skin.okFill
                GameKey.Fire in pressed -> MaterialTheme.colorScheme.primaryFixed
                else -> MaterialTheme.colorScheme.primary
            },
            MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "ok",
        )
        Box(
            Modifier
                .align(Alignment.Center)
                .requiredSize(if (skin != null) 58.dp else 48.dp)
                .background(ok, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "OK",
                color = skin?.okContent ?: MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = keySp(13f), fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
    }
}

/** An arrow key; [rotation] 0 points up. */
@Composable
private fun Arrow(pressed: Boolean, rotation: Float, modifier: Modifier) {
    val colors = keyColors(pressed)
    val tint = if (pressed && !LocalKeypadStyle.current.highContrast) {
        LocalKeypadStyle.current.activeSkin?.accent ?: MaterialTheme.colorScheme.primary
    } else {
        colors.content
    }
    // The arrow grows with the text size, like a label.
    val arrow = 12.dp * LocalKeypadStyle.current.textScale
    // On a handset the arrows are bare triangles on the disc, not keys.
    val bare = LocalKeypadStyle.current.activeSkin != null
    Box(
        modifier
            .requiredSize(52.dp)
            .then(if (bare) Modifier else Modifier.keyBackground(colors, RoundedCornerShape(16.dp))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(arrow).graphicsLayer { rotationZ = rotation }) {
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
