package com.rkexus.ninekey.ui.keypad

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.bridge.GameKey
import com.rkexus.ninekey.bridge.KeyPlacement
import com.rkexus.ninekey.bridge.KeypadKey
import com.rkexus.ninekey.bridge.KeypadLayout
import com.rkexus.ninekey.bridge.KeysShown
import com.rkexus.ninekey.bridge.fillingFreeArea
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * NineKey's keypad over the game (designs 10, 13). Only the keys take touches; everything
 * between them reaches the game underneath. Several keys can be held at once.
 */
@Composable
fun Keypad(
    layout: KeypadLayout,
    onPress: (GameKey) -> Unit,
    onRelease: (GameKey) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Where the game's picture ends in this area (dp from its top), for a D-pad-only or
     * number-pad-only layout to fill the space below; null when the picture's place isn't known.
     */
    fillBelowGame: ((areaW: Float, areaH: Float) -> Float?)? = null,
) {
    val press by rememberUpdatedState(onPress)
    val release by rememberUpdatedState(onRelease)
    val style = LocalKeypadStyle.current
    BoxWithConstraints(modifier) {
        val areaW = maxWidth.value
        val areaH = maxHeight.value
        val shown = fillBelowGame?.invoke(areaW, areaH)?.let { layout.fillingFreeArea(areaW, areaH, it, stackBoth = style.skin != null) } ?: layout
        shown.visibleKeys.forEach { placement -> key(placement.key) {
            val (left, top) = placement.topLeftIn(areaW, areaH)
            var pressed by remember { mutableStateOf(emptySet<GameKey>()) }
            val key = placement.key
            KeyFace(
                key = key,
                scale = placement.scale,
                widthStretch = placement.widthStretch,
                diagonals = layout.shown == KeysShown.DPadOnly,
                pressed = pressed,
                modifier = Modifier
                    .offset(left.dp, top.dp)
                    .alpha(style.opacity(placement.opacity))
                    // The key's name only, not its label text again.
                    .clearAndSetSemantics { contentDescription = key.label }
                    .pointerInput(key) {
                        val update: (Set<GameKey>) -> Unit = { now ->
                            (pressed - now).forEach(release)
                            (now - pressed).forEach(press)
                            pressed = now
                        }
                        try {
                            if (key == KeypadKey.DPad) trackDPad(placement.scale, layout.shown == KeysShown.DPadOnly, update) else trackKey(key.gameKey!!, update)
                        } finally {
                            // The keypad left the screen (pause, editor, game screen change) mid-press.
                            update(emptySet())
                        }
                    },
            )
        } }
    }
}

/** The key's top-left corner in dp, kept fully inside a [width] × [height] area. */
fun KeyPlacement.topLeftIn(width: Float, height: Float): Pair<Float, Float> {
    val (cx, cy) = centerIn(width, height)
    val left = (cx - widthDp / 2).coerceIn(0f, (width - widthDp).coerceAtLeast(0f))
    val top = (cy - heightDp / 2).coerceIn(0f, (height - heightDp).coerceAtLeast(0f))
    return left to top
}

/** A plain key: held while any finger that started on it is down. */
private suspend fun PointerInputScope.trackKey(key: GameKey, update: (Set<GameKey>) -> Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false).consume()
        update(setOf(key))
        do {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
        update(emptySet())
    }
}

/**
 * The D-pad, like a phone's rocker: the middle is OK; elsewhere the finger's direction picks
 * one arrow, or two for a diagonal. Sliding the finger changes direction without lifting.
 */
private suspend fun PointerInputScope.trackDPad(scale: Float, wideDiagonals: Boolean, update: (Set<GameKey>) -> Unit) {
    val okRadius = 30.dp.toPx() * scale
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        var pointer = down.id
        update(dpadKeys(down.position, size.width / 2f, size.height / 2f, okRadius, wideDiagonals))
        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
            // Follow the first finger; if it lifts while another is still down, follow that one.
            val change = event.changes.firstOrNull { it.id == pointer && it.pressed }
                ?: event.changes.firstOrNull { it.pressed }?.also { pointer = it.id }
                ?: break
            update(dpadKeys(change.position, size.width / 2f, size.height / 2f, okRadius, wideDiagonals))
        }
        update(emptySet())
    }
}

/** Arrows are 60° wide and diagonals 30°, so a diagonal needs a deliberate corner press. */
private fun dpadKeys(at: Offset, cx: Float, cy: Float, okRadius: Float, wideDiagonals: Boolean): Set<GameKey> {
    val dx = at.x - cx
    val dy = at.y - cy
    if (hypot(dx, dy) < okRadius) return setOf(GameKey.Fire)
    // 0° = right, 90° = down (screen y grows downwards).
    val angle = (Math.toDegrees(atan2(dy, dx).toDouble()) + 360) % 360
    fun near(target: Double, halfWidth: Double): Boolean {
        val d = abs(((angle - target + 540) % 360) - 180)
        return d <= halfWidth
    }
    // With the diagonal marks shown, the eight directions share the circle equally (45° each).
    val arrow = if (wideDiagonals) 22.5 else 30.0
    val diagonal = if (wideDiagonals) 22.5 else 15.0
    return when {
        near(0.0, arrow) -> setOf(GameKey.Right)
        near(90.0, arrow) -> setOf(GameKey.Down)
        near(180.0, arrow) -> setOf(GameKey.Left)
        near(270.0, arrow) -> setOf(GameKey.Up)
        near(45.0, diagonal) -> setOf(GameKey.Down, GameKey.Right)
        near(135.0, diagonal) -> setOf(GameKey.Down, GameKey.Left)
        near(225.0, diagonal) -> setOf(GameKey.Up, GameKey.Left)
        else -> setOf(GameKey.Up, GameKey.Right)
    }
}

