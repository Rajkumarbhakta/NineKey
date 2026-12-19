package com.rkexus.ninekey.bridge.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.TensorBuffer
import com.rkexus.ninekey.bridge.aiModelCacheDir
import java.io.File
import java.security.MessageDigest

/**
 * AI HD: a game's art redrawn at 3× by Real-ESRGAN's compact anime model (realesr-animevideov3,
 * BSD-3-Clause, Xintao Wang et al.) on the phone's GPU, with LiteRT. With a [downloaded] model
 * file ([modelId]'s, from Settings > Storage) instead: same input and output, bigger and slower. The model upscales 4× in
 * 32×32 tiles (24×24 of the art plus 4 pixels around it); the result is reduced to 3× and saved
 * in the app's cache, keyed by the art's pixels, so later starts don't run the model at all.
 *
 * Every call comes from the core's single "NineKeyHd" thread, which also creates the model
 * (LiteRT wants one thread to own it). Never closed: the game process ends with the game.
 */
internal class AiUpscaler(
    private val context: Context,
    private val modelId: String? = null,
    private val downloaded: File? = null,
) {

    /** The upscaled art and whether the model made it now (false: from the saved copies). */
    class Result(val bitmap: Bitmap, val madeNow: Boolean)

    private var model: CompiledModel? = null
    private var inputs: List<TensorBuffer> = emptyList()
    private var outputs: List<TensorBuffer> = emptyList()

    /** The GPU couldn't run the model; every later call returns null at once. */
    @Volatile var unavailable = false
        private set

    private val cacheDir = File(context.cacheDir, if (modelId != null) aiModelCacheDir(modelId) else CACHE_DIR).apply { mkdirs() }
    private val input = FloatArray(TILE * TILE * 3)

    private var made = 0
    private var tiles = 0
    private var totalMs = 0L

    /**
     * The saved copy of [src] from an earlier start, or null. Never runs the model, so any
     * thread may call it (the game's own, for pixels it draws once).
     */
    fun saved(src: Bitmap): Bitmap? {
        if (unavailable) return null
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
        val file = File(cacheDir, key(w, h, pixels) + ".png")
        if (!file.isFile) return null
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        return BitmapFactory.decodeFile(file.path, options)
    }

    /**
     * [src] redrawn at 3×, or null when the model can't run here (the caller uses ScaleFX).
     * [tileable]: a small, solid picture may be a tile laid side by side with copies of itself;
     * false for a picture known to be whole (pieces joined together).
     */
    fun upscale(src: Bitmap, tileable: Boolean = true): Result? {
        if (unavailable) return null
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
        val file = File(cacheDir, key(w, h, pixels) + ".png")
        if (file.isFile) {
            val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeFile(file.path, options)?.let { return Result(it, madeNow = false) }
        }
        if (!ensureModel()) return null
        val start = SystemClock.elapsedRealtime()

        val hasAlpha = pixels.any { (it ushr 24) != 0xFF }
        // Small, solid pictures are usually tiles laid side by side: their edges wrap around,
        // so the model draws each edge to meet the next copy and no seam shows between them.
        val wrap = tileable && !hasAlpha && w <= WRAP_MAX && h <= WRAP_MAX
        val rgb4 = run(bleed(pixels, w, h), w, h, wrap)
        val alpha4 = if (hasAlpha) {
            val a = FloatArray(w * h * 3)
            for (i in 0 until w * h) {
                val v = (pixels[i] ushr 24) / 255f
                a[i * 3] = v; a[i * 3 + 1] = v; a[i * 3 + 2] = v
            }
            run(a, w, h, wrap = false)
        } else {
            null
        }
        val w4 = w * MODEL_SCALE
        val h4 = h * MODEL_SCALE
        val out4 = IntArray(w4 * h4)
        for (i in out4.indices) {
            // The game's art is either see-through or not; keep that sharp.
            val a = when {
                alpha4 == null -> 255
                alpha4[i * 3] + alpha4[i * 3 + 1] + alpha4[i * 3 + 2] > 1.5f -> 255
                else -> 0
            }
            out4[i] = (a shl 24) or (channel(rgb4[i * 3]) shl 16) or (channel(rgb4[i * 3 + 1]) shl 8) or channel(rgb4[i * 3 + 2])
        }
        val big = Bitmap.createBitmap(out4, w4, h4, Bitmap.Config.ARGB_8888)
        val out = Bitmap.createScaledBitmap(big, w * OUT_SCALE, h * OUT_SCALE, true)
        if (out !== big) big.recycle()
        runCatching { file.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) } }

        made++
        totalMs += SystemClock.elapsedRealtime() - start
        if (made % LOG_EVERY == 0) Log.i(TAG, "AI HD: $made made in $totalMs ms ($tiles tiles)")
        return Result(out, madeNow = true)
    }

    /**
     * Saves [hd] as [src]'s copy, in place of one the model made for [src] alone: a piece's part
     * of a joined picture. Later starts then draw the joined look from the first frame.
     */
    fun keep(src: Bitmap, hd: Bitmap) {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
        val name = key(w, h, pixels)
        // Written beside it, then swapped in: the game's thread may be reading the old copy.
        val part = File(cacheDir, "$name.part")
        runCatching {
            part.outputStream().use { hd.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!part.renameTo(File(cacheDir, "$name.png"))) part.delete()
        }
    }

    /** RGB (0..1, w×h×3) through the model tile by tile: 4× as big. */
    private fun run(rgb: FloatArray, w: Int, h: Int, wrap: Boolean): FloatArray {
        val model = model!!
        val w4 = w * MODEL_SCALE
        val out = FloatArray(w4 * h * MODEL_SCALE * 3)
        var ty = 0
        while (ty < h) {
            var tx = 0
            while (tx < w) {
                // The tile's input: the art around (tx, ty); outside the picture its edges are
                // repeated, or wrapped around for tiles.
                for (y in 0 until TILE) {
                    val sy = (ty - PAD + y).let { if (wrap) it.mod(h) else it.coerceIn(0, h - 1) }
                    for (x in 0 until TILE) {
                        val sx = (tx - PAD + x).let { if (wrap) it.mod(w) else it.coerceIn(0, w - 1) }
                        val s = (sy * w + sx) * 3
                        val d = (y * TILE + x) * 3
                        input[d] = rgb[s]; input[d + 1] = rgb[s + 1]; input[d + 2] = rgb[s + 2]
                    }
                }
                inputs[0].writeFloat(input)
                model.run(inputs, outputs)
                val result = outputs[0].readFloat()
                tiles++
                // Keep the middle 24×24 (96×96 after 4×), the part that belongs to this tile.
                val cw = minOf(CORE, w - tx) * MODEL_SCALE
                val ch = minOf(CORE, h - ty) * MODEL_SCALE
                val rowLen = TILE * MODEL_SCALE
                for (y in 0 until ch) {
                    val srcRow = ((PAD * MODEL_SCALE + y) * rowLen + PAD * MODEL_SCALE) * 3
                    val dstRow = ((ty * MODEL_SCALE + y) * w4 + tx * MODEL_SCALE) * 3
                    System.arraycopy(result, srcRow, out, dstRow, cw * 3)
                }
                tx += CORE
            }
            ty += CORE
        }
        return out
    }

    /** Loads the model on the GPU once. False (and [unavailable]) when the GPU can't run it. */
    private fun ensureModel(): Boolean {
        if (model != null) return true
        if (unavailable) return false
        val start = SystemClock.elapsedRealtime()
        var created: CompiledModel? = null
        try {
            val options = CompiledModel.Options(Accelerator.GPU)
            created = if (downloaded != null) {
                CompiledModel.create(downloaded.path, options, environment)
            } else {
                CompiledModel.create(context.assets, MODEL_ASSET, options, environment)
            }
            inputs = created.createInputBuffers()
            outputs = created.createOutputBuffers()
            // Warm-up: the first GPU run compiles its shaders.
            inputs[0].writeFloat(input)
            created.run(inputs, outputs)
            outputs[0].readFloat()
            model = created
            Log.i(TAG, "AI HD${if (modelId != null) " ($modelId)" else ""} model ready on the GPU in ${SystemClock.elapsedRealtime() - start} ms")
            return true
        } catch (e: Exception) {
            Log.w(TAG, "AI HD can't run on this GPU", e)
            (inputs + outputs).forEach { runCatching { it.close() } }
            inputs = emptyList()
            outputs = emptyList()
            created?.let { runCatching { it.close() } }
            unavailable = true
            return false
        }
    }

    private companion object {
        const val TAG = "NineKeyHd"
        const val MODEL_ASSET = "ai-hd/ai_hd_v1.tflite"
        /** Saved copies; a new model version gets a new folder. */
        const val CACHE_DIR = "ai-hd/v1"
        const val TILE = 32
        const val PAD = 4
        const val CORE = TILE - 2 * PAD
        const val MODEL_SCALE = 4
        /** NineKey draws HD art at 3× (as ScaleFX). */
        const val OUT_SCALE = 3
        /** Solid pictures up to this size count as tiles. */
        const val WRAP_MAX = 64
        const val LOG_EVERY = 100

        val environment: Environment by lazy { Environment.create() }

        fun channel(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()

        /** The art's size and pixels name its saved copy. */
        fun key(w: Int, h: Int, pixels: IntArray): String {
            val bytes = ByteArray(pixels.size * 4 + 8)
            fun put(i: Int, v: Int) {
                bytes[i] = (v ushr 24).toByte(); bytes[i + 1] = (v ushr 16).toByte()
                bytes[i + 2] = (v ushr 8).toByte(); bytes[i + 3] = v.toByte()
            }
            put(0, w); put(4, h)
            pixels.forEachIndexed { i, p -> put(8 + i * 4, p) }
            return MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }
        }

        /**
         * RGB 0..1, where see-through pixels take the colour of their nearest solid neighbours,
         * so the model doesn't draw a dark fringe around sprites.
         */
        fun bleed(pixels: IntArray, w: Int, h: Int): FloatArray {
            val rgb = FloatArray(w * h * 3)
            val filled = BooleanArray(w * h)
            for (i in pixels.indices) {
                val p = pixels[i]
                rgb[i * 3] = (p shr 16 and 0xFF) / 255f
                rgb[i * 3 + 1] = (p shr 8 and 0xFF) / 255f
                rgb[i * 3 + 2] = (p and 0xFF) / 255f
                filled[i] = (p ushr 24) != 0
            }
            if (filled.all { it } || filled.none { it }) return rgb
            while (true) {
                val next = filled.copyOf()
                var changed = false
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (filled[i]) continue
                    var r = 0f; var g = 0f; var b = 0f; var n = 0
                    fun take(j: Int) {
                        if (filled[j]) { r += rgb[j * 3]; g += rgb[j * 3 + 1]; b += rgb[j * 3 + 2]; n++ }
                    }
                    if (x > 0) take(i - 1)
                    if (x < w - 1) take(i + 1)
                    if (y > 0) take(i - w)
                    if (y < h - 1) take(i + w)
                    if (n > 0) {
                        rgb[i * 3] = r / n; rgb[i * 3 + 1] = g / n; rgb[i * 3 + 2] = b / n
                        next[i] = true
                        changed = true
                    }
                }
                if (!changed) break
                System.arraycopy(next, 0, filled, 0, filled.size)
            }
            return rgb
        }
    }
}
