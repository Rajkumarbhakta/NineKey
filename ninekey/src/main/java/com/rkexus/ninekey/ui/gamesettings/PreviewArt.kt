package com.rkexus.ninekey.ui.gamesettings

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs

/**
 * A tiny pixel-art night scene drawn by NineKey (not taken from any game), used to preview how
 * the scaling and smoothing settings look. 30×40 keeps the 3:4 shape of most old phone screens.
 */
internal fun previewArt(): ImageBitmap {
    val w = ART_WIDTH
    val h = ART_HEIGHT
    val px = IntArray(w * h)
    fun set(x: Int, y: Int, c: Int) {
        if (x in 0 until w && y in 0 until h) px[y * w + x] = c
    }

    // Sky in three bands, darkest at the top.
    for (y in 0 until h) for (x in 0 until w) {
        px[y * w + x] = when {
            y < 8 -> 0xFF141B3D.toInt()
            y < 16 -> 0xFF1F2A5C.toInt()
            else -> 0xFF2F3C7A.toInt()
        }
    }
    // Stars.
    listOf(3 to 3, 9 to 6, 14 to 2, 5 to 11, 27 to 13, 11 to 14, 26 to 3).forEach { (x, y) ->
        set(x, y, 0xFFE8EEFF.toInt())
    }
    // Moon: a filled circle with a bite taken out.
    for (y in 0 until h) for (x in 0 until w) {
        val inMoon = (x - 21) * (x - 21) + (y - 7) * (y - 7) <= 12
        val inBite = (x - 23) * (x - 23) + (y - 6) * (y - 6) <= 8
        if (inMoon && !inBite) set(x, y, 0xFFF3F1E7.toInt())
    }
    // Two hill ranges.
    for (x in 0 until w) {
        val far = 20 + abs((x % 14) - 7) / 2
        val near = 24 + abs(((x + 5) % 18) - 9) / 3
        for (y in far until h) set(x, y, 0xFF2A4A3B.toInt())
        for (y in near until h) set(x, y, 0xFF1E3B2E.toInt())
    }
    // Ground: grass edge, then soil with a dotted pattern.
    for (y in 31 until h) for (x in 0 until w) {
        val c = when {
            y == 31 -> 0xFFC6F25E.toInt()
            y == 32 -> 0xFF6E9E3A.toInt()
            (x + y) % 5 == 0 -> 0xFF4A2F22.toInt()
            else -> 0xFF5C3B2B.toInt()
        }
        set(x, y, c)
    }
    // A gem floating above the ground: a diamond with a light and a dark half.
    val gx = 14
    val gy = 24
    for (dy in -5..5) for (dx in -5..5) {
        if (abs(dx) + abs(dy) <= 5) {
            val c = when {
                abs(dx) + abs(dy) == 5 -> 0xFF0F6E78.toInt()
                dx < 0 && dy < 0 -> 0xFFB8F6F9.toInt()
                dx < 0 -> 0xFF5FE1E8.toInt()
                else -> 0xFF2FB4C0.toInt()
            }
            set(gx + dx, gy + dy, c)
        }
    }
    set(gx - 2, gy - 2, 0xFFFFFFFF.toInt())
    // Its shadow on the grass.
    for (dx in -3..3) set(gx + dx, 33, 0xFF3A2519.toInt())

    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

internal const val ART_WIDTH = 30
internal const val ART_HEIGHT = 40
