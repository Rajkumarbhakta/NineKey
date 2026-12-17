package com.rkexus.ninekey.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A game's icon plus a tile colour picked from it. */
class GameArtwork(val icon: ImageBitmap, val tint: Color)

/** Loads the icon off the main thread and derives a calm tile colour from its main hue. */
@Composable
fun rememberGameArtwork(iconPath: String?): GameArtwork? {
    // Art already loaded is there in the first frame (the launch motion draws the cover again).
    val art by produceState(initialValue = iconPath?.let(artCache::get), iconPath) {
        if (value != null) return@produceState
        value = iconPath?.let { path ->
            withContext(Dispatchers.IO) {
                val bitmap = BitmapFactory.decodeFile(path) ?: return@withContext null
                val palette = Palette.from(bitmap).clearFilters().generate()
                val swatch = palette.vibrantSwatch ?: palette.dominantSwatch
                GameArtwork(bitmap.asImageBitmap(), swatch?.rgb?.let(::tileTone) ?: Color.Unspecified)
            }?.also { artCache.put(path, it) }
        }
    }
    return art
}

/** Game icons are tiny (a few kB each); keep the recent ones. */
private val artCache = LruCache<String, GameArtwork>(64)

// Keep the icon's hue but pin saturation/lightness so every tile sits in the design's
// mid-tone range (#B8503A, #7357C9, #2F8F5B…) and the icon stays readable on it.
private fun tileTone(argb: Int): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[1] = hsl[1].coerceIn(0.25f, 0.5f)
    hsl[2] = 0.38f
    return Color(ColorUtils.HSLToColor(hsl))
}

/**
 * Square-ish art: the game's icon scaled up by a whole number (crisp pixels) on its tile
 * colour. Falls back to the Key colour when the game has no icon.
 *
 * @param iconFraction how much of the tile's shorter side the icon may cover.
 */
@Composable
fun GameArt(
    iconPath: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
    iconFraction: Float = 0.5f,
) {
    val art = rememberGameArtwork(iconPath)
    val background = art?.tint?.takeIf { it != Color.Unspecified }
        ?: MaterialTheme.colorScheme.secondaryContainer
    Box(modifier.clip(shape).background(background)) {
        art?.let { PixelIcon(it.icon, iconFraction) }
    }
}

@Composable
private fun PixelIcon(icon: ImageBitmap, fraction: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val maxSide = size.minDimension * fraction
        val scale = (maxSide / maxOf(icon.width, icon.height)).toInt().coerceAtLeast(1)
        val w = icon.width * scale
        val h = icon.height * scale
        drawImage(
            image = icon,
            dstOffset = IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()),
            dstSize = IntSize(w, h),
            filterQuality = FilterQuality.None,
        )
    }
}
