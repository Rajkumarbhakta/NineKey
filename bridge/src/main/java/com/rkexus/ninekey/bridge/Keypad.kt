package com.rkexus.ninekey.bridge

/** A key the game understands (the phone keys of the time). */
enum class GameKey {
    Num0, Num1, Num2, Num3, Num4, Num5, Num6, Num7, Num8, Num9,
    Star, Pound,
    SoftLeft, SoftRight,
    Up, Down, Left, Right,

    /** The D-pad's middle (OK / fire). */
    Fire,

    /** Sony Ericsson's gaming keys A and B. */
    GameA, GameB,

    /** The green Call key and the red End key. */
    Call, End,
}

/**
 * Which part of the keypad a piece belongs to; the player can show the D-pad, the number pad
 * or both. Soft keys and extra keys (A, B, Call, End) show with every choice.
 */
enum class KeyGroup { DPad, NumberPad, SoftKeys, Extra }

/** The pieces of NineKey's on-screen keypad; each can be moved, sized, faded and hidden on its own. */
enum class KeypadKey(
    /** The key the piece presses; null for the D-pad, which presses one or two directions or OK. */
    val gameKey: GameKey?,
    val label: String,
    /** The letters printed under the number, as on the phones. */
    val letters: String? = null,
) {
    Num1(GameKey.Num1, "1"),
    Num2(GameKey.Num2, "2", "abc"),
    Num3(GameKey.Num3, "3", "def"),
    Num4(GameKey.Num4, "4", "ghi"),
    Num5(GameKey.Num5, "5", "jkl"),
    Num6(GameKey.Num6, "6", "mno"),
    Num7(GameKey.Num7, "7", "pqrs"),
    Num8(GameKey.Num8, "8", "tuv"),
    Num9(GameKey.Num9, "9", "wxyz"),
    Star(GameKey.Star, "*"),
    Num0(GameKey.Num0, "0", "+"),
    Pound(GameKey.Pound, "#"),
    SoftLeft(GameKey.SoftLeft, "Left soft"),
    SoftRight(GameKey.SoftRight, "Right soft"),
    DPad(null, "D-pad"),

    // Extra keys: hidden in the built-in layouts, shown by the player for games that need them.
    KeyA(GameKey.GameA, "A"),
    KeyB(GameKey.GameB, "B"),
    Call(GameKey.Call, "Call"),
    End(GameKey.End, "End");

    val group: KeyGroup
        get() = when (this) {
            DPad -> KeyGroup.DPad
            SoftLeft, SoftRight -> KeyGroup.SoftKeys
            KeyA, KeyB, Call, End -> KeyGroup.Extra
            else -> KeyGroup.NumberPad
        }

    /** Size at 100 %, in dp (design 10; the extra keys are small round keys). */
    val baseWidthDp: Float
        get() = when (this) {
            DPad -> 156f
            SoftLeft, SoftRight -> 104f
            KeyA, KeyB, Call, End -> 40f
            else -> 52f
        }

    val baseHeightDp: Float
        get() = when (this) {
            DPad -> 156f
            else -> 40f
        }
}

enum class KeypadOrientation { Portrait, Landscape }

/** Which parts of the keypad are on screen. The soft keys show with every choice. */
enum class KeysShown(val label: String) {
    Both("Both"),
    DPadOnly("D-pad"),
    NumberPadOnly("Number pad");

    fun includes(group: KeyGroup): Boolean = when (group) {
        KeyGroup.SoftKeys, KeyGroup.Extra -> true
        KeyGroup.DPad -> this != NumberPadOnly
        KeyGroup.NumberPad -> this != DPadOnly
    }
}

/**
 * Where one key sits. The centre is measured in dp from the screen edges it is nearest to
 * (left or right, top or bottom), so a layout keeps its shape on taller or wider phones.
 */
data class KeyPlacement(
    val key: KeypadKey,
    val x: Float,
    val fromRight: Boolean,
    val y: Float,
    val fromBottom: Boolean,
    /** 1 = 100 %. */
    val scale: Float = 1f,
    /** 0..1. */
    val opacity: Float = 1f,
    /** Hidden by the player, one key at a time (apart from the D-pad / number pad choice). */
    val hidden: Boolean = false,
    /** Extra width only (1 = the key's own shape); set by a pad that fills the screen, never saved. */
    val widthStretch: Float = 1f,
) {
    /** The key's centre in an area of [width] × [height] dp. */
    fun centerIn(width: Float, height: Float): Pair<Float, Float> =
        (if (fromRight) width - x else x) to (if (fromBottom) height - y else y)

    val widthDp: Float get() = key.baseWidthDp * scale * widthStretch
    val heightDp: Float get() = key.baseHeightDp * scale

    /** The same key with its centre at ([cx], [cy]) in a [width] × [height] dp area. */
    fun movedTo(
        cx: Float,
        cy: Float,
        width: Float,
        height: Float,
        /** Which edges the position is kept from. A group of keys passes the same for all, so a screen of another size moves them together. */
        right: Boolean = cx > width / 2,
        bottom: Boolean = cy > height / 2,
    ): KeyPlacement {
        return copy(
            x = if (right) width - cx else cx,
            fromRight = right,
            y = if (bottom) height - cy else cy,
            fromBottom = bottom,
        )
    }

    companion object {
        const val MIN_SCALE = 0.5f
        const val MAX_SCALE = 2f
        const val MIN_OPACITY = 0.2f
    }
}

/** The two number keys that stay with the D-pad when only the D-pad is shown: games use * and # for shortcuts. */
val DPAD_ONLY_NUMBER_KEYS = setOf(KeypadKey.Star, KeypadKey.Pound)

/** NineKey's keypad for one orientation. */
data class KeypadLayout(
    val keys: List<KeyPlacement>,
    val shown: KeysShown = KeysShown.Both,
) {
    fun placement(key: KeypadKey): KeyPlacement? = keys.firstOrNull { it.key == key }

    /** Keys whose part of the keypad is shown (hidden single keys included). */
    val keysInUse: List<KeyPlacement> get() = keys.filter {
        shown.includes(it.key.group) || (shown == KeysShown.DPadOnly && it.key in DPAD_ONLY_NUMBER_KEYS)
    }

    /** The keys on screen while playing. */
    val visibleKeys: List<KeyPlacement> get() = keysInUse.filterNot { it.hidden }

    fun replace(placement: KeyPlacement): KeypadLayout =
        copy(keys = keys.map { if (it.key == placement.key) placement else it })

    companion object {
        /** Built-in layouts (designs 10 and 13), measured inside the screen's safe area. */
        fun default(orientation: KeypadOrientation): KeypadLayout = when (orientation) {
            KeypadOrientation.Portrait -> KeypadLayout(
                numberGrid(columnsFromRight = listOf(162f, 102f, 42f), rowsFromBottom = listOf(188f, 140f, 92f, 44f)) +
                    listOf(
                        KeyPlacement(KeypadKey.SoftLeft, 68f, false, 234f, true),
                        KeyPlacement(KeypadKey.SoftRight, 68f, true, 234f, true),
                        KeyPlacement(KeypadKey.DPad, 90f, false, 120f, true),
                        // Call and End beside the soft keys, as on a phone; A and B above the left side.
                        KeyPlacement(KeypadKey.Call, 148f, false, 234f, true, hidden = true),
                        KeyPlacement(KeypadKey.End, 148f, true, 234f, true, hidden = true),
                        KeyPlacement(KeypadKey.KeyA, 40f, false, 282f, true, hidden = true),
                        KeyPlacement(KeypadKey.KeyB, 92f, false, 282f, true, hidden = true),
                    ),
            )
            KeypadOrientation.Landscape -> KeypadLayout(
                // The number pad on the right, the soft keys above the D-pad on the left, the game between them.
                numberGrid(columnsFromRight = listOf(174f, 106f, 38f), rowsFromBottom = listOf(200f, 142f, 84f, 26f), scale = 1.2f) +
                    listOf(
                        KeyPlacement(KeypadKey.SoftLeft, 62f, false, 238f, true),
                        KeyPlacement(KeypadKey.SoftRight, 170f, false, 238f, true),
                        KeyPlacement(KeypadKey.DPad, 112f, false, 100f, true),
                        // Call and End beside the soft keys; A and B above them.
                        KeyPlacement(KeypadKey.Call, 62f, false, 290f, true, hidden = true),
                        KeyPlacement(KeypadKey.End, 170f, false, 290f, true, hidden = true),
                        KeyPlacement(KeypadKey.KeyA, 36f, false, 338f, true, hidden = true),
                        KeyPlacement(KeypadKey.KeyB, 88f, false, 338f, true, hidden = true),
                    ),
            )
        }

        private fun numberGrid(columnsFromRight: List<Float>, rowsFromBottom: List<Float>, scale: Float = 1f): List<KeyPlacement> {
            val grid = listOf(
                KeypadKey.Num1, KeypadKey.Num2, KeypadKey.Num3,
                KeypadKey.Num4, KeypadKey.Num5, KeypadKey.Num6,
                KeypadKey.Num7, KeypadKey.Num8, KeypadKey.Num9,
                KeypadKey.Star, KeypadKey.Num0, KeypadKey.Pound,
            )
            return grid.mapIndexed { i, key ->
                KeyPlacement(key, columnsFromRight[i % 3], true, rowsFromBottom[i / 3], true, scale = scale)
            }
        }
    }
}

/** A game's keypad for one orientation, and whether it is the game's own or the shared one. */
data class GameKeypad(val layout: KeypadLayout, val ownLayout: Boolean)
