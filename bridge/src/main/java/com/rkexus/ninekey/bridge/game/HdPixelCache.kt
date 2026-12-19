package com.rkexus.ninekey.bridge.game

import android.graphics.Bitmap
import android.os.SystemClock
import javax.microedition.lcdui.Image

/**
 * HD graphics for pixels a game draws itself (the core's `Graphics.drawRGB`). Many games,
 * Gameloft's among them, decode their own pictures and draw the pixels, so those never become
 * images the core can upscale as they load: title screens, fonts, cars and sprites stayed blocky.
 *
 * Each block of pixels gets one upscaled copy, kept by its content:
 * - The first time a block shows, a quick copy is drawn at once: a [saved] AI copy from an
 *   earlier start, or [fast] (ScaleFX). So art a game draws only once, into its own buffer, is
 *   smooth too. This runs on the game's thread within a time budget; past it the copy is made
 *   on the HD thread instead, so a busy screen never stalls the game.
 * - [better] (AI HD) then redraws bigger blocks on the HD thread. Later draws use that copy,
 *   and it is saved for the next start. Small pieces ([SMALL_MAX] or less: letters, icons)
 *   keep the ScaleFX copy, which keeps their edges crisp.
 * - A place where every frame brings new pixels (3D, video, effects) is left as it is.
 * - Each draw is told to the [joiner], which gives pieces of one picture a joined copy.
 */
internal class HdPixelCache(
    private val fast: (Bitmap) -> Bitmap,
    private val saved: ((Bitmap) -> Bitmap?)? = null,
    private val better: ((Bitmap) -> Bitmap?)? = null,
    /** After each copy made on the HD thread (for the progress chip). */
    private val afterHdWork: () -> Unit = {},
    private val joiner: PieceJoiner? = null,
) : Image.HdPixels {

    private inner class Entry(private val key: Long, override val pixels: Bitmap) : PieceJoiner.Piece {
        @Volatile var bitmap: Bitmap? = null

        /** Holds its part of a joined picture's copy: copies made for it alone aren't kept. */
        @Volatile var joined = false

        override val id: Any get() = key

        override fun join(hd: Bitmap) {
            joined = true
            store(key, this, hd)
        }
    }

    /** One place drawn on: the content it had last, and how many new contents in a row. */
    private class Spot(var lastKey: Long) {
        var fresh = 0
    }

    private val lock = Any()
    private var bytes = 0L
    private val entries = LinkedHashMap<Long, Entry>(256, 0.75f, true)
    private val spots = object : LinkedHashMap<Long, Spot>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Spot>?) = size > MAX_SPOTS
    }
    private var budgetFrom = 0L
    private var budgetUsed = 0L

    override fun find(pixels: IntArray, width: Int, height: Int, target: Any, x: Int, y: Int): Bitmap? {
        if (width < MIN_SIDE || height < MIN_SIDE || width.toLong() * height > MAX_AREA) return null
        val key = contentKey(pixels, width, height)
        var known: Entry? = null
        synchronized(lock) {
            val spot = spots.getOrPut(spotKey(target, x, y, width, height)) { Spot(key) }
            known = entries[key]
            if (known != null) {
                spot.lastKey = key
                spot.fresh = 0
            } else {
                if (spot.lastKey != key) {
                    spot.lastKey = key
                    spot.fresh++
                }
                // New pixels here again and again: animation or 3D, not art worth keeping.
                if (spot.fresh >= DYNAMIC_AFTER) return null
            }
        }
        known?.let {
            joiner?.drawn(target, x, y, it)
            return it.bitmap
        }

        // The caller's own copy of the pixels: safe to keep for the HD thread.
        val src = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        val entry = Entry(key, src)
        synchronized(lock) {
            // Another thread may have drawn the same pixels meanwhile.
            entries[key]?.let { return it.bitmap }
            entries[key] = entry
        }
        joiner?.drawn(target, x, y, entry)
        val small = width <= SMALL_MAX && height <= SMALL_MAX
        val start = SystemClock.elapsedRealtime()
        if (!takeBudget(start)) {
            // Over budget: everything is made on the HD thread; plain pixels until then.
            Image.runOnHdThread {
                if (!entry.joined) {
                    val copy = saved?.invoke(src) ?: if (small || better == null) fast(src) else better.invoke(src) ?: fast(src)
                    if (!entry.joined) store(key, entry, copy)
                }
                afterHdWork()
            }
            return null
        }
        saved?.invoke(src)?.let {
            spend(start)
            store(key, entry, it)
            return it
        }
        val quick = fast(src)
        spend(start)
        store(key, entry, quick)
        if (!small && better != null) {
            Image.runOnHdThread {
                if (!entry.joined) better.invoke(src)?.let { if (!entry.joined) store(key, entry, it) }
                afterHdWork()
            }
        }
        return quick
    }

    private fun takeBudget(now: Long): Boolean = synchronized(lock) {
        if (now - budgetFrom >= BUDGET_WINDOW_MS) {
            budgetFrom = now
            budgetUsed = 0
        }
        budgetUsed < BUDGET_MS
    }

    private fun spend(start: Long) = synchronized(lock) {
        budgetUsed += SystemClock.elapsedRealtime() - start
    }

    /** Keeps [copy] for [key], while the cache stays under [MAX_BYTES] (least recently drawn go first). */
    private fun store(key: Long, entry: Entry, copy: Bitmap) = synchronized(lock) {
        if (entries[key] !== entry) return@synchronized // dropped meanwhile
        entry.bitmap?.let { bytes -= it.byteCount }
        entry.bitmap = copy
        bytes += copy.byteCount
        val iterator = entries.entries.iterator()
        while (bytes > MAX_BYTES && iterator.hasNext()) {
            val eldest = iterator.next()
            if (eldest.key == key) continue
            eldest.value.bitmap?.let { bytes -= it.byteCount }
            iterator.remove()
        }
    }

    private companion object {
        /** Thinner blocks (lines, gradient rows) gain nothing. */
        const val MIN_SIDE = 4
        /** Bigger than a 640×640 screen: not a picture. */
        const val MAX_AREA = 640L * 640
        /** Letters, icons and tiny sprites: ScaleFX only. */
        const val SMALL_MAX = 16
        /** New pixels this many times in a row at one place: leave that place as it is. */
        const val DYNAMIC_AFTER = 8
        const val MAX_SPOTS = 4096
        /** Upscaled copies kept in memory. */
        const val MAX_BYTES = 48L * 1024 * 1024
        /** Game-thread time for quick copies, per second. */
        const val BUDGET_MS = 120L
        const val BUDGET_WINDOW_MS = 1000L

        /** 64-bit fingerprint of the pixels and their size. */
        fun contentKey(pixels: IntArray, width: Int, height: Int): Long {
            var h = -0x340d631b7bdddcdbL // FNV-1a offset basis
            h = (h xor (width.toLong() shl 32 or height.toLong())) * FNV_PRIME
            for (p in pixels) h = (h xor (p.toLong() and 0xFFFFFFFFL)) * FNV_PRIME
            return mix(h)
        }

        fun spotKey(target: Any, x: Int, y: Int, width: Int, height: Int): Long {
            var h = System.identityHashCode(target).toLong()
            h = h * 31 + x
            h = h * 31 + y
            h = h * 31 + width
            h = h * 31 + height
            return mix(h)
        }

        const val FNV_PRIME = 0x100000001b3L

        /** MurmurHash3's finaliser: spreads every bit. */
        fun mix(value: Long): Long {
            var h = value
            h = (h xor (h ushr 33)) * -0xae502812aa7333L
            h = (h xor (h ushr 33)) * -0x3b314601e57a13adL
            return h xor (h ushr 33)
        }
    }
}
