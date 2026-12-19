package com.rkexus.ninekey.ui.keypad

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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

/** How far a key is pushed in right now (0..1), for [keyBackground]'s shade and the key's own motion. */
private val LocalPress = compositionLocalOf<() -> Float> { { 0f } }

/** The key's lower edge shows this far under it, and a pressed key sinks by [PRESS_SINK_DP] onto it. */
private const val SHADE_DP = 2.5f
private const val PRESS_SINK_DP = 2f

/**
 * One keypad piece drawn at its 100 % size and scaled by [scale] (text included), inside a box
 * of the scaled size. [pressed] holds the game keys pressed on it right now.
 */
@Composable
fun KeyFace(key: KeypadKey, scale: Float, pressed: Set<GameKey>, modifier: Modifier = Modifier, widthStretch: Float = 1f, diagonals: Boolean = false) {
    // The D-pad shows presses on its own arrows and OK key; every other key sinks as a whole.
    val down = key != KeypadKey.DPad && key.gameKey in pressed
    val press = animateFloatAsState(if (down) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press")
    Box(
        modifier.size((key.baseWidthDp * scale * widthStretch).dp, (key.baseHeightDp * scale).dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalPress provides { press.value }) {
            Box(
                Modifier
                    .requiredSize((key.baseWidthDp * widthStretch).dp, key.baseHeightDp.dp)
                    .graphicsLayer {
                        val p = press.value
                        scaleX = scale * (1f - 0.05f * p)
                        scaleY = scale * (1f - 0.05f * p)
                        translationY = PRESS_SINK_DP.dp.toPx() * p * scale
                    },
            ) {
                when (key) {
                    KeypadKey.DPad -> DPadFace(pressed, diagonals)
                    KeypadKey.SoftLeft, KeypadKey.SoftRight -> SoftKeyFace(key.label, key.gameKey in pressed)
                    KeypadKey.KeyA, KeypadKey.KeyB, KeypadKey.Call, KeypadKey.End -> ExtraKeyFace(key, key.gameKey in pressed)
                    else -> NumberKeyFace(key.label, key.letters, key.gameKey in pressed, widthStretch)
                }
            }
        }
    }
}

/** The handset look (raised keys, short soft keys, letters beside the numbers); high contrast keeps plain labelled keys. */
@Composable
private fun handsetLook() = !LocalKeypadStyle.current.highContrast

/** A key's fill and label colour; high contrast is black on white outline, white when pressed. [shade] is the raised key's lower edge. */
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
    return when {
        highContrast -> {
            val content = if (pressed) Color.Black else Color.White
            KeyColors(fill, content, content, Color.White)
        }
        skin != null -> KeyColors(fill, skin.keyContent, skin.keySubtle, null, skin.keyShade)
        else -> KeyColors(fill, scheme.onSurface, scheme.onSurfaceVariant, null, lerp(scheme.surfaceContainerHigh, Color.Black, 0.55f))
    }
}

/** The key's background: a raised key has its darker lower edge, high contrast its outline. */
@Composable
private fun Modifier.keyBackground(colors: KeyColors, shape: Shape): Modifier {
    val press = LocalPress.current
    return (if (colors.shade != null) {
        // The key sinks onto the edge when pressed, so the edge itself stays where it is.
        drawBehind {
            translate(top = (SHADE_DP - PRESS_SINK_DP * press()).dp.toPx()) {
                drawOutline(shape.createOutline(size, layoutDirection, this), colors.shade)
            }
        }
    } else {
        this
    })
        .background(colors.fill, shape)
        .then(if (colors.outline != null) Modifier.border(2.dp, colors.outline, shape) else Modifier)
}

/**
 * Label size in sp that ignores the phone's font size (the keys don't grow with it) and
 * follows the keypad text size setting instead.
 */
@Composable
private fun keySp(size: Float): TextUnit {
    val density = LocalDensity.current
    return (size * LocalKeypadStyle.current.textScale / density.fontScale).sp
}

/** 52×40, corner 14. Handset look: the number 19sp with its letters small beside it (2 ABC). Else the letters sit under the number. */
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
        if (handsetLook()) {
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
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    label,
                    color = colors.content,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = keySp(17f),
                        lineHeight = keySp(18f),
                        fontWeight = FontWeight.Bold,
                    ),
                )
                if (letters != null && style.showLetters) {
                    Text(
                        letters,
                        color = colors.subtle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = keySp(10f),
                            lineHeight = keySp(11f),
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
        }
    }
}

/**
 * Soft key. Handset look: a short pill with a dash (the keypad reads out the key's name).
 * High contrast: a 104×40 pill with its label, which shrinks to fit at the bigger text sizes.
 */
@Composable
private fun SoftKeyFace(label: String, pressed: Boolean) {
    val colors = keyColors(pressed)
    if (handsetLook()) {
        Box(Modifier.requiredSize(104.dp, 40.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.requiredSize(72.dp, 40.dp).keyBackground(colors, CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.width(16.dp).height(2.5.dp).background(colors.content, CircleShape))
            }
        }
        return
    }
    val target = keySp(14f)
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
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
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

/**
 * The D-pad: a 156 disc. Handset look: a ring round it, bare arrows and a big OK key with a lower
 * edge, each of which sinks when pressed. High contrast: four 52 arrow keys and a 48 OK.
 */
@Composable
private fun DPadFace(pressed: Set<GameKey>, diagonals: Boolean) {
    val highContrast = LocalKeypadStyle.current.highContrast
    val skin = LocalKeypadStyle.current.activeSkin
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .requiredSize(156.dp)
            .background(
                when {
                    highContrast -> Color.Black
                    skin != null -> skin.padDisc
                    else -> scheme.surfaceContainer
                },
                CircleShape,
            )
            .then(
                if (highContrast) Modifier else Modifier.border(2.dp, skin?.padRing ?: scheme.surfaceContainerHighest, CircleShape),
            ),
    ) {
        if (diagonals && !highContrast) DiagonalMarks(pressed)
        Arrow(GameKey.Up in pressed, 0f, Modifier.align(Alignment.TopCenter))
        Arrow(GameKey.Down in pressed, 180f, Modifier.align(Alignment.BottomCenter))
        Arrow(GameKey.Left in pressed, 270f, Modifier.align(Alignment.CenterStart))
        Arrow(GameKey.Right in pressed, 90f, Modifier.align(Alignment.CenterEnd))
        val okDown = GameKey.Fire in pressed
        val ok by animateColorAsState(
            when {
                skin != null -> if (okDown) skin.okPressed else skin.okFill
                okDown -> scheme.primaryFixed
                else -> scheme.primary
            },
            MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "ok",
        )
        val okPress = animateFloatAsState(if (okDown) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "okPress")
        val okShade = lerp(skin?.okFill ?: scheme.primary, Color.Black, 0.35f)
        Box(
            Modifier
                .align(Alignment.Center)
                .requiredSize(if (highContrast) 48.dp else 58.dp)
                .graphicsLayer {
                    val p = okPress.value
                    scaleX = 1f - 0.06f * p
                    scaleY = 1f - 0.06f * p
                    translationY = PRESS_SINK_DP.dp.toPx() * p
                }
                .drawBehind {
                    if (!highContrast) {
                        drawCircle(okShade, radius = size.minDimension / 2, center = center.copy(y = center.y + (SHADE_DP - PRESS_SINK_DP * okPress.value).dp.toPx()))
                    }
                }
                .background(ok, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "OK",
                color = skin?.okContent ?: scheme.onPrimary,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = keySp(13f), fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
    }
}

/**
 * Corner brackets in the disc's four diagonals, shown when the D-pad is the only pad: they show where to
 * press to go up-left, up-right, down-left and down-right, and light up when pressed.
 */
@Composable
private fun DiagonalMarks(pressed: Set<GameKey>) {
    val skin = LocalKeypadStyle.current.activeSkin
    val idle = skin?.keyContent ?: MaterialTheme.colorScheme.onSurface
    val lit = skin?.accent ?: MaterialTheme.colorScheme.primary
    val corners = listOf(
        Triple(-1f, -1f, GameKey.Up to GameKey.Left),
        Triple(1f, -1f, GameKey.Up to GameKey.Right),
        Triple(-1f, 1f, GameKey.Down to GameKey.Left),
        Triple(1f, 1f, GameKey.Down to GameKey.Right),
    )
    val press = corners.map { (_, _, keys) ->
        animateFloatAsState(if (keys.first in pressed && keys.second in pressed) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "diag")
    }
    Canvas(Modifier.fillMaxSize()) {
        val mid = center
        corners.forEachIndexed { i, (sx, sy, _) ->
            val p = press[i].value
            val colour = lerp(idle.copy(alpha = 0.75f), lit, p)
            // The corner sits at 52 dp along the diagonal; its two arms point back towards the middle.
            val corner = Offset(mid.x + sx * 46.dp.toPx(), mid.y + sy * 46.dp.toPx())
            val arm = (11 - 2 * p).dp.toPx()
            val path = Path().apply {
                moveTo(corner.x - sx * arm, corner.y)
                lineTo(corner.x, corner.y)
                lineTo(corner.x, corner.y - sy * arm)
            }
            drawPath(path, colour, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** An arrow; [rotation] 0 points up. Bare on the handset look, a key in high contrast. */
@Composable
private fun Arrow(pressed: Boolean, rotation: Float, modifier: Modifier) {
    val colors = keyColors(pressed)
    val tint = if (pressed && !LocalKeypadStyle.current.highContrast) {
        LocalKeypadStyle.current.activeSkin?.accent ?: MaterialTheme.colorScheme.primary
    } else {
        colors.content
    }
    val press = animateFloatAsState(if (pressed) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "arrowPress")
    // The arrow grows with the text size, like a label.
    val arrow = 12.dp * LocalKeypadStyle.current.textScale
    val bare = handsetLook()
    Box(
        modifier
            .requiredSize(52.dp)
            .then(if (bare) Modifier else Modifier.keyBackground(colors, RoundedCornerShape(16.dp))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .size(arrow)
                .graphicsLayer {
                    rotationZ = rotation
                    val s = 1f - 0.2f * press.value
                    scaleX = s
                    scaleY = s
                },
        ) {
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
