package com.rkexus.ninekey.bridge

import kotlin.math.min

/**
 * "Fill the screen" for a keypad that shows only the D-pad or only the number pad (portrait):
 * the pad is centred in the free area under the game's picture and made as big as it fits,
 * and the soft keys sit in that area's top corners. The player's own placements are not
 * changed; this only gives the layout to draw while the choice is D-pad or Number pad, so
 * choosing Both brings their own positions back.
 */
val KeypadLayout.fillsFreeArea: Boolean get() = shown != KeysShown.Both

/** The free area is too short for a useful pad, so the player's own layout is used instead. */
private const val MIN_PAD_HEIGHT_DP = 96f

private const val EDGE_MARGIN_DP = 12f
private const val ROW_GAP_DP = 8f

/** Where the soft keys sit from the side edges (as in the built-in layouts). */
private const val SOFT_KEY_X_DP = 68f

/**
 * This layout with its pad filling the free area that starts [freeTop] dp from the top of an
 * [areaW] × [areaH] dp area; the same layout when it shows both pads or nothing is free.
 */
fun KeypadLayout.fillingFreeArea(areaW: Float, areaH: Float, freeTop: Float): KeypadLayout =
    filledOrNull(areaW, areaH, freeTop) ?: this

/** Like [fillingFreeArea], but null when the pad doesn't fill (both pads shown, or too little room). */
fun KeypadLayout.filledOrNull(areaW: Float, areaH: Float, freeTop: Float): KeypadLayout? {
    if (!fillsFreeArea) return null

    // Soft keys: the top row of the free area, left and right.
    val softKeys = keysInUse.filter { it.key.group == KeyGroup.SoftKeys }
    val softRowHeight = softKeys.maxOfOrNull { it.heightDp } ?: 0f
    val softTop = freeTop + ROW_GAP_DP
    val padTop = if (softKeys.isEmpty()) freeTop + ROW_GAP_DP else softTop + softRowHeight + ROW_GAP_DP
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
        }
        KeysShown.NumberPadOnly -> {
            val numbers = keysInUse.filter { it.key.group == KeyGroup.NumberPad }
            val cellW = padW / NUMBER_COLUMNS
            val cellH = padH / NUMBER_ROWS
            // Each key is as tall as its row allows and as wide as its column allows, with a little air.
            val scale = cellH / KeypadKey.Num1.baseHeightDp * KEY_FILL
            val stretch = cellW * KEY_FILL / (KeypadKey.Num1.baseWidthDp * scale)
            numbers.forEach { number ->
                val index = NUMBER_GRID.indexOf(number.key)
                placed[number.key] = number.copy(
                    x = padLeft + cellW * (index % NUMBER_COLUMNS + 0.5f),
                    fromRight = false,
                    y = padTop + cellH * (index / NUMBER_COLUMNS + 0.5f),
                    fromBottom = false,
                    scale = scale,
                    widthStretch = stretch,
                )
            }
        }
        KeysShown.Both -> Unit
    }
    return copy(keys = keys.map { placed[it.key] ?: it })
}

/**
 * How tall the game's picture is in dp in portrait, from the top of the keypad's area (which
 * includes the menu strip above it), for the scaling the game uses. [gameW] × [gameH] is the
 * game's own screen in pixels; [wholeScale] is the whole-number scale chosen for this phone.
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
): Float {
    val height = when {
        gameW <= 0 || gameH <= 0 -> 0f
        scaling == Scaling.WholeNumber && wholeScale > 0 -> gameH * wholeScale / density
        scaling == Scaling.OriginalSize -> gameH / density
        // Fit, and Stretch (which covers everything, so the fitted size is the best guess).
        else -> min(areaW * gameH / gameW, areaH - stripDp)
    }
    return stripDp + min(height, areaH - stripDp)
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
