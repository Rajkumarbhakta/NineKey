package com.rkexus.ninekey.bridge

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * "Fill the screen" in portrait: a keypad that shows only the D-pad or only the number pad has
 * the pad centred in the free area under the game's picture and made as big as it fits,
 * the soft keys sit in that area's top corners, and the extra keys the player shows (A, B,
 * Call, End) make a centred row under them. With both pads that only happens when [stackBoth]
 * is set (a phone skin is on): the D-pad sits on top, centred, with the soft keys at its sides, and
 * the number pad fills the width under it, as on a phone. Without a skin both pads keep the
 * player's own placements (side by side by default). The player's own placements are never
 * changed; this only gives the layout to draw in portrait, so landscape keeps them.
 */
fun KeypadLayout.fillsFreeArea(stackBoth: Boolean): Boolean = shown != KeysShown.Both || stackBoth

/** The free area is too short for a useful pad, so the player's own layout is used instead. */
private const val MIN_PAD_HEIGHT_DP = 96f

private const val EDGE_MARGIN_DP = 12f
private const val ROW_GAP_DP = 8f

private val EXTRA_ROW_ORDER = listOf(KeypadKey.Call, KeypadKey.KeyA, KeypadKey.KeyB, KeypadKey.End)

/** Size of the * and # keys beside a D-pad that fills the screen. */
private const val DPAD_ONLY_NUMBER_SCALE = 1.15f

/** Space between the extra keys in their row. */
private const val EXTRA_GAP_DP = 16f

/** Air between a soft key and the D-pad's disc. */
private const val SOFT_KEY_GAP_DP = 4f

/** Where the soft keys sit from the side edges (as in the built-in layouts). */
private const val SOFT_KEY_X_DP = 68f

/**
 * This layout with its pad filling the free area that starts [freeTop] dp from the top of an
 * [areaW] × [areaH] dp area; the same layout when it shows both pads or nothing is free.
 */
fun KeypadLayout.fillingFreeArea(areaW: Float, areaH: Float, freeTop: Float, stackBoth: Boolean = false): KeypadLayout =
    filledOrNull(areaW, areaH, freeTop, stackBoth) ?: this

/** Like [fillingFreeArea], but null when the pad doesn't fill (both pads shown without [stackBoth], or too little room). */
fun KeypadLayout.filledOrNull(areaW: Float, areaH: Float, freeTop: Float, stackBoth: Boolean = false): KeypadLayout? {
    if (!fillsFreeArea(stackBoth)) return null
    if (shown == KeysShown.Both) return bothPadsArranged(areaW, areaH, freeTop)

    // Soft keys: the top row of the free area, left and right.
    val softKeys = keysInUse.filter { it.key.group == KeyGroup.SoftKeys }
    val softRowHeight = softKeys.maxOfOrNull { it.heightDp } ?: 0f
    val softTop = freeTop + ROW_GAP_DP
    val extrasTop = if (softKeys.isEmpty()) softTop else softTop + softRowHeight + ROW_GAP_DP
    // Only the extra keys on screen get a row; hidden ones stay out of the way (still selectable in the editor).
    // Call on the left and End on the right, as on a phone; A and B between them.
    val extras = keysInUse.filter { it.key.group == KeyGroup.Extra && !it.hidden }
        .sortedBy { EXTRA_ROW_ORDER.indexOf(it.key) }
    val extrasHeight = extras.maxOfOrNull { it.heightDp } ?: 0f
    val padTop = if (extras.isEmpty()) extrasTop else extrasTop + extrasHeight + ROW_GAP_DP
    val padLeft = EDGE_MARGIN_DP
    val padW = areaW - 2 * EDGE_MARGIN_DP
    val padH = areaH - EDGE_MARGIN_DP - padTop
    if (padW <= 0f || padH < MIN_PAD_HEIGHT_DP) return null

    val placed = mutableMapOf<KeypadKey, KeyPlacement>()
    softKeys.forEach { soft ->
        val right = soft.key == KeypadKey.SoftRight
        placed[soft.key] = soft.copy(
            x = SOFT_KEY_X_DP,
            fromRight = right,
            y = softTop + softRowHeight / 2,
            fromBottom = false,
        )
    }
    val extrasWidth = extras.sumOf { it.widthDp.toDouble() }.toFloat() + EXTRA_GAP_DP * (extras.size - 1).coerceAtLeast(0)
    var extraLeft = (areaW - extrasWidth) / 2
    extras.forEach { extra ->
        placed[extra.key] = extra.copy(
            x = extraLeft + extra.widthDp / 2,
            fromRight = false,
            y = extrasTop + extrasHeight / 2,
            fromBottom = false,
        )
        extraLeft += extra.widthDp + EXTRA_GAP_DP
    }
    when (shown) {
        KeysShown.DPadOnly -> keysInUse.firstOrNull { it.key == KeypadKey.DPad }?.let { pad ->
            val side = min(padW, padH)
            placed[pad.key] = pad.copy(
                x = padLeft + padW / 2,
                fromRight = false,
                y = padTop + padH / 2,
                fromBottom = false,
                scale = side / KeypadKey.DPad.baseWidthDp,
            )
            // * and # in the bottom corners, outside the disc.
            keysInUse.filter { it.key in DPAD_ONLY_NUMBER_KEYS }.forEach { number ->
                val sized = number.copy(scale = DPAD_ONLY_NUMBER_SCALE)
                val right = number.key == KeypadKey.Pound
                placed[number.key] = sized.copy(
                    x = EDGE_MARGIN_DP + sized.widthDp / 2,
                    fromRight = right,
                    y = padTop + padH - sized.heightDp / 2,
                    fromBottom = false,
                )
            }
        }
        KeysShown.NumberPadOnly -> placeNumbers(placed, padLeft, padTop, padW, padH)
        KeysShown.Both -> Unit
    }
    return copy(keys = keys.map { placed[it.key] ?: it })
}

/** Puts the number keys in a 3 × 4 grid filling the [w] × [h] dp box at ([left], [top]). */
private fun KeypadLayout.placeNumbers(placed: MutableMap<KeypadKey, KeyPlacement>, left: Float, top: Float, w: Float, h: Float) {
    val numbers = keysInUse.filter { it.key.group == KeyGroup.NumberPad }
    val cellW = w / NUMBER_COLUMNS
    val cellH = h / NUMBER_ROWS
    // Each key is as tall as its row allows and as wide as its column allows, with a little air.
    val scale = cellH / KeypadKey.Num1.baseHeightDp * KEY_FILL
    val stretch = cellW * KEY_FILL / (KeypadKey.Num1.baseWidthDp * scale)
    numbers.forEach { number ->
        val index = NUMBER_GRID.indexOf(number.key)
        placed[number.key] = number.copy(
            x = left + cellW * (index % NUMBER_COLUMNS + 0.5f),
            fromRight = false,
            y = top + cellH * (index / NUMBER_COLUMNS + 0.5f),
            fromBottom = false,
            scale = scale,
            widthStretch = stretch,
        )
    }
}

/** The D-pad's share of the free height when both pads are shown, and its biggest size. */
private const val BOTH_DPAD_SHARE = 0.42f
private const val BOTH_DPAD_MAX_SCALE = 1.25f

/** Both pads need at least this much height to be arranged; less and the player's own layout is used. */
private const val MIN_BOTH_HEIGHT_DP = 240f

/** The D-pad on top with the soft keys beside it, the number pad under it, filling the free area. */
private fun KeypadLayout.bothPadsArranged(areaW: Float, areaH: Float, freeTop: Float): KeypadLayout? {
    val extras = keysInUse.filter { it.key.group == KeyGroup.Extra && !it.hidden }
        .sortedBy { EXTRA_ROW_ORDER.indexOf(it.key) }
    val extrasHeight = extras.maxOfOrNull { it.heightDp } ?: 0f
    val extrasTop = freeTop + ROW_GAP_DP
    val contentTop = if (extras.isEmpty()) extrasTop else extrasTop + extrasHeight + ROW_GAP_DP
    val padW = areaW - 2 * EDGE_MARGIN_DP
    val availH = areaH - EDGE_MARGIN_DP - contentTop
    if (padW <= 0f || availH < MIN_BOTH_HEIGHT_DP) return null
    val dpad = keysInUse.firstOrNull { it.key == KeypadKey.DPad } ?: return null

    val placed = mutableMapOf<KeypadKey, KeyPlacement>()
    val extrasWidth = extras.sumOf { it.widthDp.toDouble() }.toFloat() + EXTRA_GAP_DP * (extras.size - 1).coerceAtLeast(0)
    var extraLeft = (areaW - extrasWidth) / 2
    extras.forEach { extra ->
        placed[extra.key] = extra.copy(x = extraLeft + extra.widthDp / 2, fromRight = false, y = extrasTop + extrasHeight / 2, fromBottom = false)
        extraLeft += extra.widthDp + EXTRA_GAP_DP
    }
    val side = minOf(availH * BOTH_DPAD_SHARE, padW * 0.6f, KeypadKey.DPad.baseWidthDp * BOTH_DPAD_MAX_SCALE)
    placed[dpad.key] = dpad.copy(
        x = areaW / 2,
        fromRight = false,
        y = contentTop + side / 2,
        fromBottom = false,
        scale = side / KeypadKey.DPad.baseWidthDp,
    )
    // The soft keys sit in the free corners beside the disc, level with its upper part.
    keysInUse.filter { it.key.group == KeyGroup.SoftKeys }.forEach { soft ->
        val y = contentTop + soft.heightDp / 2 + side * 0.12f
        // The disc is round: at the key's lower edge it is already close to the side, so a wide key
        // (high contrast, a big key size) is moved out until it clears the disc.
        val dy = max(0f, contentTop + side / 2 - (y + soft.heightDp / 2))
        val discHalfWidth = sqrt(max(0f, (side / 2) * (side / 2) - dy * dy))
        val clearX = areaW / 2 - discHalfWidth - SOFT_KEY_GAP_DP - soft.widthDp / 2
        placed[soft.key] = soft.copy(
            x = min(SOFT_KEY_X_DP, clearX).coerceAtLeast(soft.widthDp / 2),
            fromRight = soft.key == KeypadKey.SoftRight,
            y = y,
            fromBottom = false,
        )
    }
    val numbersTop = contentTop + side + ROW_GAP_DP
    placeNumbers(placed, EDGE_MARGIN_DP, numbersTop, padW, areaH - EDGE_MARGIN_DP - numbersTop)
    return copy(keys = keys.map { placed[it.key] ?: it })
}

/**
 * How tall the game's picture is in dp in portrait, from the top of the keypad's area (which
 * includes the menu strip above it), for the scaling the game uses. [gameW] × [gameH] is the
 * game's own screen in pixels; [wholeScale] is the whole-number scale chosen for this phone.
 * [keptDp] is the room kept free at the bottom of the area (see [portraitRoomToKeepDp]): a
 * fitted picture leaves it alone, and a whole-number one drops to the biggest scale that does.
 * [fitToRoom] makes a whole-number one drop to the biggest scale that fits even with no room
 * kept (the core does so when a phone skin leaves room at the sides).
 */
fun portraitPictureBottomDp(
    areaW: Float,
    areaH: Float,
    stripDp: Float,
    gameW: Int,
    gameH: Int,
    scaling: Scaling,
    wholeScale: Int,
    density: Float,
    keptDp: Float = 0f,
    fitToRoom: Boolean = keptDp > 0f,
): Float {
    val room = areaH - stripDp - keptDp
    val height = when {
        gameW <= 0 || gameH <= 0 -> 0f
        scaling == Scaling.WholeNumber && wholeScale > 0 ->
            gameH * (if (fitToRoom) wholeScaleThatFits(wholeScale, areaW * density, room * density, gameW, gameH) else wholeScale) / density
        // The game's own size, unless it doesn't fit (a screen as big as the phone's): then it is shrunk like a fitted one.
        scaling == Scaling.OriginalSize && gameH / density <= room && gameW / density <= areaW -> gameH / density
        scaling == Scaling.OriginalSize -> min(areaW * gameH / gameW, room)
        // Fit, and Stretch (which covers everything, so the fitted size is the best guess).
        else -> min(areaW * gameH / gameW, room)
    }
    return stripDp + min(height, areaH - stripDp)
}

/**
 * How wide the game's picture is in dp in portrait (it is centred), worked out like
 * [portraitPictureBottomDp]; the whole [areaW] when it is stretched, fitted on a narrow area, or
 * its size isn't known.
 */
fun portraitPictureWidthDp(
    areaW: Float,
    areaH: Float,
    stripDp: Float,
    gameW: Int,
    gameH: Int,
    scaling: Scaling,
    wholeScale: Int,
    density: Float,
    keptDp: Float = 0f,
    fitToRoom: Boolean = keptDp > 0f,
): Float {
    if (gameW <= 0 || gameH <= 0) return areaW
    val room = areaH - stripDp - keptDp
    val width = when {
        scaling == Scaling.WholeNumber && wholeScale > 0 ->
            gameW * (if (fitToRoom) wholeScaleThatFits(wholeScale, areaW * density, room * density, gameW, gameH) else wholeScale) / density
        scaling == Scaling.OriginalSize && gameH / density <= room && gameW / density <= areaW -> gameW / density
        scaling == Scaling.OriginalSize -> min(areaW, room * gameW / gameH)
        scaling == Scaling.Stretch -> areaW
        else -> min(areaW, room * gameW / gameH)
    }
    return min(width, areaW)
}

/**
 * The least room a pad that fills the space under the game gets in portrait (plus a row when
 * extra keys are shown). When the game's picture would leave less (a pop-up window, a short
 * screen), the picture is made smaller.
 */
const val MIN_FILL_ROOM_DP = 200f

/** The same with both pads shown (the D-pad above the number pad). */
const val MIN_BOTH_ROOM_DP = 400f

/**
 * How much of the bottom of the keypad's area (dp, portrait) the game must leave free so that
 * this layout's pad, when it fills the space under the game, gets [MIN_FILL_ROOM_DP]. It is 0
 * when the picture already leaves that much, when both pads are shown, and for pictures whose
 * size can't follow the space (original size, stretched). The game always keeps at least half
 * the height under the menu strip.
 */
fun KeypadLayout.portraitRoomToKeepDp(
    areaW: Float,
    areaH: Float,
    stripDp: Float,
    gameW: Int,
    gameH: Int,
    scaling: Scaling,
    wholeScale: Int,
    density: Float,
    fitToRoom: Boolean = false,
    stackBoth: Boolean = false,
): Float {
    // Original size counts too: it only shrinks when the game's screen is bigger than the room.
    val shrinks = scaling == Scaling.Fit || scaling == Scaling.OriginalSize || (scaling == Scaling.WholeNumber && wholeScale > 1)
    if (!fillsFreeArea(stackBoth) || !shrinks || gameW <= 0 || gameH <= 0) return 0f
    // The extra keys on screen take a row of their own above the pad.
    val extraRow = keysInUse.filter { it.key.group == KeyGroup.Extra && !it.hidden }
        .maxOfOrNull { it.heightDp + ROW_GAP_DP } ?: 0f
    val needed = (if (shown == KeysShown.Both) MIN_BOTH_ROOM_DP else MIN_FILL_ROOM_DP) + extraRow
    val bottom = portraitPictureBottomDp(areaW, areaH, stripDp, gameW, gameH, scaling, wholeScale, density, fitToRoom = fitToRoom)
    if (areaH - bottom >= needed) return 0f
    return needed.coerceAtMost((areaH - stripDp) / 2).coerceAtLeast(0f)
}

/**
 * The biggest whole-number scale, at most [wholeScale] and at least 1, at which a [gameW] ×
 * [gameH] picture fits in [roomW] × [roomH] pixels.
 */
fun wholeScaleThatFits(wholeScale: Int, roomW: Float, roomH: Float, gameW: Int, gameH: Int): Int {
    if (gameW <= 0 || gameH <= 0) return wholeScale
    val fits = min(roomW / gameW, roomH / gameH).toInt()
    return fits.coerceIn(1, wholeScale.coerceAtLeast(1))
}

private const val NUMBER_COLUMNS = 3
private const val NUMBER_ROWS = 4

/** A little air between keys. */
private const val KEY_FILL = 0.94f

private val NUMBER_GRID = listOf(
    KeypadKey.Num1, KeypadKey.Num2, KeypadKey.Num3,
    KeypadKey.Num4, KeypadKey.Num5, KeypadKey.Num6,
    KeypadKey.Num7, KeypadKey.Num8, KeypadKey.Num9,
    KeypadKey.Star, KeypadKey.Num0, KeypadKey.Pound,
)
