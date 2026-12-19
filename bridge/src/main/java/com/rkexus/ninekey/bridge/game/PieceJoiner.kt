package com.rkexus.ninekey.bridge.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import javax.microedition.lcdui.Image

/**
 * AI HD for one picture a game draws in pieces: N.O.V.A.'s menu background is 20 pictures of
 * 60×64 laid in a grid, Asphalt's title 8 of 120×80. Upscaled one by one, each piece's edges are
 * guessed without its neighbours, and lines show where they meet.
 *
 * Every piece drawn whole (an image, or pixels from [HdPixelCache]) is noted with its place.
 * When the drawing settles, pieces that meet edge to edge (or overlap by up to [MAX_OVERLAP]
 * pixels, as Asphalt's rows do) on the same surface and together cover a rectangle are joined
 * into one picture, layered in the order the game drew them. The AI upscales that once, on the HD thread, and each
 * piece gets its part: drawn from then on, and [keep]-saved as the piece's own AI copy so later
 * starts show the joined look from the first frame (a game that draws a screen only once shows it
 * from the next start).
 *
 * Only pieces bigger than letters and icons count, each piece once per picture (a grid of the
 * same tile is a map, not a picture), and nothing bigger than [MAX_AREA].
 */
internal class PieceJoiner(
    /** The joined picture at [scale]×, or null when the AI can't run. HD thread. */
    private val upscale: (Bitmap) -> Bitmap?,
    /** Saves [Piece.pixels]' part of a joined copy as its own AI copy. HD thread. */
    private val keep: (src: Bitmap, hd: Bitmap) -> Unit,
    /** After each joined picture (for the progress chip). HD thread. */
    private val afterHdWork: () -> Unit,
    private val scale: Int,
) : Image.HdDraws {

    /** A piece of artwork that isn't an image: pixels the game draws itself. */
    interface Piece {
        /** The same pixels give the same id. */
        val id: Any

        /** The game's own pixels (1×), never changed. */
        val pixels: Bitmap

        /** This piece's part of a joined copy ([scale]×). HD thread. */
        fun join(hd: Bitmap)
    }

    private class ImagePiece(private val image: Image) : Piece {
        /** Not the image itself: ids are kept after the image may be dropped. */
        override val id: Any = System.identityHashCode(image)
        override val pixels: Bitmap get() = image.bitmap
        override fun join(hd: Bitmap) = image.setJoinedHd(hd)
    }

    /** A piece's last draw at one place. Images are held weakly: a game drops them as it likes. */
    private class Slot(
        val image: WeakReference<Image>?,
        val other: Piece?,
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
        var time: Long,
        /** Drawing order: a later piece covers an earlier one where they overlap. */
        var order: Long,
    ) {
        fun piece(): Piece? = other ?: image?.get()?.let(::ImagePiece)

        fun isOf(img: Image?, piece: Piece?): Boolean =
            if (img != null) image?.get() === img else other != null && other.id == piece?.id
    }

    private class Surface {
        /** Slots by place, least recently drawn first. */
        val slots = LinkedHashMap<Long, Slot>(64, 0.75f, true)
    }

    private class Part(val piece: Piece, val x: Int, val y: Int, val w: Int, val h: Int, val order: Long)

    private val lock = Any()
    private var drawCount = 0L
    private val surfaces = WeakHashMap<Any, Surface>()

    /** Pictures already joined this session (their pieces and places). */
    private val joined = HashSet<List<Any>>()
    private val handler = Handler(Looper.getMainLooper())
    private val check = Runnable { joinSettled() }

    override fun drawn(piece: Image, target: Image, x: Int, y: Int) {
        val w = piece.width
        val h = piece.height
        if (!counts(w, h)) return
        note(target, x, y, w, h, piece, null)
    }

    /** Pixels drawn at ([x], [y]) on [target], from [HdPixelCache]. */
    fun drawn(target: Any, x: Int, y: Int, piece: Piece) {
        val w = piece.pixels.width
        val h = piece.pixels.height
        if (!counts(w, h)) return
        note(target, x, y, w, h, null, piece)
    }

    private fun counts(w: Int, h: Int) = (w > SMALL_MAX || h > SMALL_MAX) && w.toLong() * h <= MAX_AREA

    private fun note(target: Any, x: Int, y: Int, w: Int, h: Int, image: Image?, piece: Piece?) {
        val now = SystemClock.uptimeMillis()
        synchronized(lock) {
            val slots = surfaces.getOrPut(target) { Surface() }.slots
            val place = place(x, y)
            val slot = slots[place]
            drawCount++
            if (slot != null && slot.w == w && slot.h == h && slot.isOf(image, piece)) {
                slot.time = now // drawn again: nothing new
                slot.order = drawCount
                return
            }
            slots[place] = Slot(image?.let(::WeakReference), piece, x, y, w, h, now, drawCount)
            if (slots.size > MAX_SLOTS) slots.remove(slots.keys.first())
        }
        // Something new: look for pictures once the drawing has settled.
        handler.removeCallbacks(check)
        handler.postDelayed(check, SETTLE_MS)
    }

    /** Main thread: finds the pieces that make one picture, and joins each new picture. */
    private fun joinSettled() {
        val pictures = mutableListOf<List<Part>>()
        synchronized(lock) {
            for (surface in surfaces.values) {
                val all = surface.slots.values
                if (all.size < 2) continue
                val newest = all.maxOf { it.time }
                // Only the latest drawing: pieces from an earlier screen may still be listed.
                val recent = all.filter { newest - it.time <= RECENT_MS }
                pictures += findPictures(recent)
            }
        }
        for (parts in pictures) Image.runOnHdThread { join(parts) }
    }

    /** Groups [slots] that meet edge to edge; each group that covers a rectangle is a picture. */
    private fun findPictures(slots: List<Slot>): List<List<Part>> {
        val atTopLeft = HashMap<Long, Slot>()
        val atTopRight = HashMap<Long, Slot>()
        val atBottomLeft = HashMap<Long, Slot>()
        for (s in slots) {
            atTopLeft[place(s.x, s.y)] = s
            atTopRight[place(s.x + s.w, s.y)] = s
            atBottomLeft[place(s.x, s.y + s.h)] = s
        }
        val seen = HashSet<Slot>()
        val pictures = mutableListOf<List<Part>>()
        for (start in slots) {
            if (!seen.add(start)) continue
            val group = mutableListOf(start)
            var i = 0
            while (i < group.size) {
                val s = group[i++]
                for (d in 0..MAX_OVERLAP) {
                    val neighbours = listOf(
                        atTopLeft[place(s.x + s.w - d, s.y)]?.takeIf { it.h == s.h }, // right
                        atTopRight[place(s.x + d, s.y)]?.takeIf { it.h == s.h }, // left
                        atTopLeft[place(s.x, s.y + s.h - d)]?.takeIf { it.w == s.w }, // below
                        atBottomLeft[place(s.x, s.y + d)]?.takeIf { it.w == s.w }, // above
                    )
                    for (n in neighbours) if (n != null && n !== s && seen.add(n)) group += n
                }
            }
            if (group.size < 2) continue
            val left = group.minOf { it.x }
            val top = group.minOf { it.y }
            val width = group.maxOf { it.x + it.w } - left
            val height = group.maxOf { it.y + it.h } - top
            // Pieces that leave gaps aren't one picture; nor is anything bigger than a small screen.
            if (width.toLong() * height > MAX_AREA || !covers(group, left, top, width, height)) continue
            val parts = group.mapNotNull { s -> s.piece()?.let { Part(it, s.x - left, s.y - top, s.w, s.h, s.order) } }
            if (parts.size != group.size) continue // an image was dropped meanwhile
            // The same piece twice: tiles of a map.
            if (parts.map { it.piece.id }.toSet().size != parts.size) continue
            val signature = parts.sortedWith(compareBy({ it.y }, { it.x })).flatMap { listOf(it.piece.id, it.x, it.y) }
            if (joined.add(signature)) pictures += parts
        }
        return pictures
    }

    /** Whether the [group]'s pieces leave no gap in the [width]×[height] rectangle at ([left], [top]). */
    private fun covers(group: List<Slot>, left: Int, top: Int, width: Int, height: Int): Boolean {
        val covered = BooleanArray(width * height)
        for (s in group) {
            for (y in s.y - top until s.y - top + s.h) {
                java.util.Arrays.fill(covered, y * width + s.x - left, y * width + s.x - left + s.w, true)
            }
        }
        return covered.all { it }
    }

    /** HD thread: one picture from the [parts], upscaled once, cut back into the parts. */
    private fun join(parts: List<Part>) {
        val width = parts.maxOf { it.x + it.w }
        val height = parts.maxOf { it.y + it.h }
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        for (p in parts.sortedBy { it.order }) canvas.drawBitmap(p.piece.pixels, p.x.toFloat(), p.y.toFloat(), null)
        val start = SystemClock.elapsedRealtime()
        val hd = upscale(picture)
        if (hd == null || hd.width != width * scale || hd.height != height * scale) {
            afterHdWork()
            return
        }
        for (p in parts) {
            val part = Bitmap.createBitmap(hd, p.x * scale, p.y * scale, p.w * scale, p.h * scale)
            p.piece.join(part)
            keep(p.piece.pixels, part)
        }
        afterHdWork()
        Log.i(TAG, "AI HD: ${parts.size} pieces joined into one ${width}×$height picture in ${SystemClock.elapsedRealtime() - start} ms")
    }

    private companion object {
        const val TAG = "NineKeyHd"

        /** Letters, icons and tiny sprites (ScaleFX's) don't count as pieces. */
        const val SMALL_MAX = 16

        /** A joined picture's biggest area: a 360×360 screen (the AI's memory grows with it). */
        const val MAX_AREA = 360L * 360

        /** Quiet time after the last new piece before looking for pictures. */
        const val SETTLE_MS = 300L

        /** Pieces drawn within this time of the newest one belong to the same screen. */
        const val RECENT_MS = 1_500L

        /** Pieces may overlap their neighbours by this many pixels. */
        const val MAX_OVERLAP = 2

        /** Places remembered per surface. */
        const val MAX_SLOTS = 256

        fun place(x: Int, y: Int): Long = (x.toLong() shl 32) or (y.toLong() and 0xFFFFFFFFL)
    }
}
