package com.rkexus.ninekey.ui.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.bridge.PhoneSkin
import com.rkexus.ninekey.bridge.SKIN_BODY_MARGIN_DP
import com.rkexus.ninekey.bridge.SKIN_FRAME_PAD_DP

/**
 * How one phone skin looks. All of it is NineKey's own drawing, with no brand or model look.
 * Keys take [keyFill] with a [keyShade] under them; the D-pad's disc and OK key and the Call and
 * End handsets have their own colours so they stay readable on both dark and light skins.
 */
data class SkinArt(
    val body: Color,
    /** The thin rim along the handset's edge. */
    val edge: Color,
    /** The dark frame round the game's picture. */
    val screenRim: Color,
    /** The earpiece grille. */
    val speaker: Color,
    val keyFill: Color,
    val keyPressed: Color,
    /** The key's lower edge, which makes it look raised. */
    val keyShade: Color,
    val keyContent: Color,
    val keySubtle: Color,
    val padDisc: Color,
    val padRing: Color,
    /** The pressed arrow. */
    val accent: Color,
    val okFill: Color,
    val okPressed: Color,
    val okContent: Color,
    val callTint: Color,
    val endTint: Color,
)

/** The art for [this] skin; null for [PhoneSkin.Off]. */
fun PhoneSkin.art(): SkinArt? = when (this) {
    PhoneSkin.Off -> null
    PhoneSkin.Silver -> SkinArt(
        body = Color(0xFFE6E9ED), edge = Color(0xFFC9CED4), screenRim = Color(0xFF0E1012), speaker = Color(0xFF9AA2AA),
        keyFill = Color(0xFFF6F7F9), keyPressed = Color(0xFFFFFFFF), keyShade = Color(0xFFBEC4CB),
        keyContent = Color(0xFF23282C), keySubtle = Color(0xFF6A7279),
        padDisc = Color(0xFFEDEFF2), padRing = Color(0xFFCFD4DA), accent = Color(0xFF2E9B52),
        okFill = Color(0xFF3AA45B), okPressed = Color(0xFF55BD76), okContent = Color.White,
        callTint = Color(0xFF2E9B52), endTint = Color(0xFFD1382E),
    )
    PhoneSkin.Graphite -> SkinArt(
        body = Color(0xFF2B2F33), edge = Color(0xFF454B51), screenRim = Color(0xFF08090A), speaker = Color(0xFF59616A),
        keyFill = Color(0xFF3B4146), keyPressed = Color(0xFF555D64), keyShade = Color(0xFF181B1E),
        keyContent = Color(0xFFEEF1F3), keySubtle = Color(0xFF9FAAB2),
        padDisc = Color(0xFF32373B), padRing = Color(0xFF1E2124), accent = Color(0xFFC6F25E),
        okFill = Color(0xFFC6F25E), okPressed = Color(0xFFDDF79A), okContent = Color(0xFF10221B),
        callTint = Color(0xFFC6F25E), endTint = Color(0xFFFFB4AB),
    )
    PhoneSkin.Ocean -> SkinArt(
        body = Color(0xFF1B4A73), edge = Color(0xFF3270A3), screenRim = Color(0xFF071420), speaker = Color(0xFF5E8DB4),
        keyFill = Color(0xFF2B669C), keyPressed = Color(0xFF3F84BF), keyShade = Color(0xFF0F2E4A),
        keyContent = Color.White, keySubtle = Color(0xFFD6E6F5),
        padDisc = Color(0xFF225887), padRing = Color(0xFF133A5C), accent = Color(0xFFC6F25E),
        okFill = Color(0xFFC6F25E), okPressed = Color(0xFFDDF79A), okContent = Color(0xFF10221B),
        callTint = Color(0xFFC6F25E), endTint = Color(0xFFFFC9C2),
    )
    PhoneSkin.Coral -> SkinArt(
        body = Color(0xFFD1574F), edge = Color(0xFFE98A84), screenRim = Color(0xFF220C0B), speaker = Color(0xFF8E2F2A),
        keyFill = Color(0xFFFFEBE7), keyPressed = Color(0xFFFFFFFF), keyShade = Color(0xFF9E3A35),
        keyContent = Color(0xFF3A1210), keySubtle = Color(0xFF7A3B36),
        padDisc = Color(0xFFBF4A43), padRing = Color(0xFFA23D37), accent = Color(0xFF7A1F1A),
        okFill = Color(0xFF3A1210), okPressed = Color(0xFF5A2320), okContent = Color.White,
        callTint = Color(0xFF1E7B34), endTint = Color(0xFFB3261E),
    )
}

private val BODY_CORNER = 40.dp
private val FRAME_CORNER = 14.dp
private val WINDOW_CORNER = 4.dp
private val BODY_BOTTOM_GAP = 6.dp

/**
 * A handset in portrait, behind the keypad: a rounded body from [bodyTop] to the bottom of this
 * area, a dark frame round the game's picture, an earpiece grille above it. The picture's place
 * is [pictureLeft]..[pictureRight] × [pictureTop]..[pictureBottom] (dp from this area's top-left);
 * the body is drawn on top of the game, so that window must match where the core puts the picture.
 */
@Composable
fun PhoneSkinBody(
    art: SkinArt,
    bodyTop: Dp,
    pictureLeft: Dp,
    pictureRight: Dp,
    pictureTop: Dp,
    pictureBottom: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.fillMaxSize()) {
        val margin = SKIN_BODY_MARGIN_DP.dp.toPx()
        val body = RoundRect(
            Rect(margin, bodyTop.toPx(), size.width - margin, size.height - BODY_BOTTOM_GAP.toPx()),
            CornerRadius(BODY_CORNER.toPx()),
        )
        val pad = SKIN_FRAME_PAD_DP.dp.toPx()
        val window = Rect(pictureLeft.toPx(), pictureTop.toPx(), pictureRight.toPx(), pictureBottom.toPx())
        val frame = RoundRect(
            Rect(window.left - pad, window.top - pad, window.right + pad, window.bottom + pad),
            CornerRadius(FRAME_CORNER.toPx()),
        )
        // The body with the frame's outline cut out, so the game shows through.
        drawPath(
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRoundRect(body)
                addRoundRect(frame)
            },
            art.body,
        )
        drawPath(Path().apply { addRoundRect(body) }, art.edge, style = Stroke(1.5.dp.toPx()))
        // The frame, with the picture's window cut out of it.
        drawPath(
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRoundRect(frame)
                addRoundRect(RoundRect(window.inflate(0.5f), CornerRadius(WINDOW_CORNER.toPx())))
            },
            art.screenRim,
        )
        grille(art, centerX = size.width / 2, y = (body.top + frame.top) / 2)
    }
}

/** Nine short bars, the earpiece. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.grille(art: SkinArt, centerX: Float, y: Float) {
    val barW = 2.5.dp.toPx()
    val gap = 3.dp.toPx()
    val barH = 7.dp.toPx()
    val count = 9
    val total = count * barW + (count - 1) * gap
    repeat(count) { i ->
        drawRoundRect(
            art.speaker,
            topLeft = Offset(centerX - total / 2 + i * (barW + gap), y - barH / 2),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(barW / 2),
        )
    }
}

/** A small handset in the skin's colours, for the choice list. */
@Composable
fun PhoneSkinSwatch(skin: PhoneSkin, modifier: Modifier = Modifier.size(width = 32.dp, height = 52.dp)) {
    val art = skin.art()
    Canvas(modifier) {
        val corner = 10.dp.toPx()
        if (art == null) {
            // Off: an outlined phone with nothing drawn on it.
            drawRoundRect(Color(0xFF6E8B7B), cornerRadius = CornerRadius(corner), style = Stroke(1.5.dp.toPx()))
            return@Canvas
        }
        drawRoundRect(art.body, cornerRadius = CornerRadius(corner))
        drawRoundRect(art.edge, cornerRadius = CornerRadius(corner), style = Stroke(1.dp.toPx()))
        val inset = 4.dp.toPx()
        drawRoundRect(
            art.screenRim,
            topLeft = Offset(inset, inset + 3.dp.toPx()),
            size = Size(size.width - 2 * inset, size.height * 0.42f),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )
        val keyW = (size.width - 2 * inset - 2 * 2.dp.toPx()) / 3
        val keyH = 5.dp.toPx()
        var y = size.height * 0.42f + inset + 9.dp.toPx()
        repeat(3) {
            repeat(3) { column ->
                drawRoundRect(
                    art.keyFill,
                    topLeft = Offset(inset + column * (keyW + 2.dp.toPx()), y),
                    size = Size(keyW, keyH),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            y += keyH + 2.dp.toPx()
        }
    }
}
