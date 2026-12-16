/*
   CPU version of Hyllian's xBR-lv2 shader, used only to draw the settings sheet's preview.
   Same maths as bridge/src/main/assets/ninekey-shaders/xbr-lv2.fsh (CORNER_C, smooth tips).

   Copyright (C) 2011-2016 Hyllian - sergiogdb@gmail.com

   Permission is hereby granted, free of charge, to any person obtaining a copy
   of this software and associated documentation files (the "Software"), to deal
   in the Software without restriction, including without limitation the rights
   to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
   copies of the Software, and to permit persons to whom the Software is
   furnished to do so, subject to the following conditions:

   The above copyright notice and this permission notice shall be included in
   all copies or substantial portions of the Software.

   THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
   IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
   FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
   AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
   LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
   OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
   THE SOFTWARE.
*/
package com.rkexus.ninekey.ui.gamesettings

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor

/** Upscales [src] by the whole number [scale] with xBR-lv2. */
internal fun xbrUpscale(src: ImageBitmap, scale: Int): ImageBitmap {
    val bmp = src.asAndroidBitmap()
    val w = bmp.width
    val h = bmp.height
    val pixels = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
    val out = IntArray(w * scale * h * scale)
    val s = scale.toFloat()
    val delta = V4(1f / s, 1f / s, 1f / s, 1f / s)
    val deltaL = V4(0.5f / s, 1f / s, 0.5f / s, 1f / s)
    val deltaU = V4(deltaL.y, deltaL.x, deltaL.w, deltaL.z)

    fun rgb(x: Int, y: Int): FloatArray {
        val c = pixels[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
        return floatArrayOf((c shr 16 and 0xFF) / 255f, (c shr 8 and 0xFF) / 255f, (c and 0xFF) / 255f)
    }
    fun luma(c: FloatArray) = c[0] * 14.352f + c[1] * 28.176f + c[2] * 5.472f

    for (oy in 0 until h * scale) for (ox in 0 until w * scale) {
        val u = (ox + 0.5f) / s
        val v = (oy + 0.5f) / s
        val x = floor(u).toInt()
        val y = floor(v).toInt()
        val fpx = u - x
        val fpy = v - y

        val a1 = rgb(x - 1, y - 2); val b1 = rgb(x, y - 2); val c1 = rgb(x + 1, y - 2)
        val pa = rgb(x - 1, y - 1); val pb = rgb(x, y - 1); val pc = rgb(x + 1, y - 1)
        val pd = rgb(x - 1, y); val pe = rgb(x, y); val pf = rgb(x + 1, y)
        val pg = rgb(x - 1, y + 1); val ph = rgb(x, y + 1); val pi = rgb(x + 1, y + 1)
        val g5 = rgb(x - 1, y + 2); val h5c = rgb(x, y + 2); val i5c = rgb(x + 1, y + 2)
        val a0 = rgb(x - 2, y - 1); val d0 = rgb(x - 2, y); val g0 = rgb(x - 2, y + 1)
        val c4 = rgb(x + 2, y - 1); val f4c = rgb(x + 2, y); val i4c = rgb(x + 2, y + 1)

        val b = V4(luma(pb), luma(pd), luma(ph), luma(pf))
        val c = V4(luma(pc), luma(pa), luma(pg), luma(pi))
        val d = b.yzwx(); val e = V4(luma(pe)); val f = b.wxyz()
        val g = c.zwxy(); val hh = b.zwxy(); val i = c.wxyz()
        val i4 = V4(luma(i4c), luma(c1), luma(a0), luma(g5))
        val i5 = V4(luma(i5c), luma(c4), luma(a1), luma(g0))
        val h5 = V4(luma(h5c), luma(f4c), luma(b1), luma(d0))
        val f4 = h5.yzwx()

        val fx = AO * fpy + BO * fpx
        val fxL = AX * fpy + BX * fpx
        val fxU = AY * fpy + BY * fpx

        val irlv0 = diff(e, f) * diff(e, hh)
        val irlv1 = irlv0 * (neq(f, b) * neq(f, c) + neq(hh, d) * neq(hh, g) +
            eq(e, i) * (neq(f, f4) * neq(f, i4) + neq(hh, h5) * neq(hh, i5)) + eq(e, g) + eq(e, c))
        val irlv2l = diff(e, g) * diff(d, g)
        val irlv2u = diff(e, c) * diff(b, c)

        var fx45i = ((fx + delta - CO - CI) / (delta * 2f)).clamp01()
        var fx45 = ((fx + delta - CO) / (delta * 2f)).clamp01()
        var fx30 = ((fxL + deltaL - CX) / (deltaL * 2f)).clamp01()
        var fx60 = ((fxU + deltaU - CY) / (deltaU * 2f)).clamp01()

        val wd1 = wd(e, c, g, i, h5, f4, hh, f)
        val wd2 = wd(hh, d, i5, f, i4, b, e, i)

        val edri = step(wd1, wd2) * irlv0
        val edr = step(wd1 + V4(0.1f), wd2) * step(V4(0.5f), irlv1)
        val edrL = step(df(f, g) * LV2_CF, df(hh, c)) * irlv2l * edr
        val edrU = step(df(hh, c) * LV2_CF, df(f, g)) * irlv2u * edr

        fx45 = edr * fx45; fx30 = edrL * fx30; fx60 = edrU * fx60; fx45i = edri * fx45i
        val px = step(df(e, f), df(e, hh))
        val m = max(max(fx30, fx60), max(fx45, fx45i))

        var res1 = pe
        res1 = mix(res1, mix(ph, pf, px.x), m.x)
        res1 = mix(res1, mix(pb, pd, px.z), m.z)
        var res2 = pe
        res2 = mix(res2, mix(pf, pb, px.y), m.y)
        res2 = mix(res2, mix(pd, ph, px.w), m.w)
        // GLSL: mix(res1, res2, step(c_df(E, res1), c_df(E, res2)))
        val res = if (cdf(pe, res2) >= cdf(pe, res1)) res2 else res1

        out[oy * w * scale + ox] = (0xFF shl 24) or
            ((res[0] * 255f + 0.5f).toInt().coerceIn(0, 255) shl 16) or
            ((res[1] * 255f + 0.5f).toInt().coerceIn(0, 255) shl 8) or
            (res[2] * 255f + 0.5f).toInt().coerceIn(0, 255)
    }
    return Bitmap.createBitmap(out, w * scale, h * scale, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private data class V4(val x: Float, val y: Float, val z: Float, val w: Float) {
    constructor(a: Float) : this(a, a, a, a)
    operator fun plus(o: V4) = V4(x + o.x, y + o.y, z + o.z, w + o.w)
    operator fun minus(o: V4) = V4(x - o.x, y - o.y, z - o.z, w - o.w)
    operator fun times(o: V4) = V4(x * o.x, y * o.y, z * o.z, w * o.w)
    operator fun times(k: Float) = V4(x * k, y * k, z * k, w * k)
    operator fun div(o: V4) = V4(x / o.x, y / o.y, z / o.z, w / o.w)
    fun clamp01() = V4(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), z.coerceIn(0f, 1f), w.coerceIn(0f, 1f))
    fun yzwx() = V4(y, z, w, x)
    fun wxyz() = V4(w, x, y, z)
    fun zwxy() = V4(z, w, x, y)
}

private inline fun map2(a: V4, b: V4, op: (Float, Float) -> Float) =
    V4(op(a.x, b.x), op(a.y, b.y), op(a.z, b.z), op(a.w, b.w))

private fun df(a: V4, b: V4) = map2(a, b) { p, q -> abs(p - q) }
private fun diff(a: V4, b: V4) = map2(a, b) { p, q -> if (p != q) 1f else 0f }
/** GLSL step(edge, x): 1 where x >= edge. */
private fun step(edge: V4, x: V4) = map2(edge, x) { p, q -> if (q >= p) 1f else 0f }
private fun eq(a: V4, b: V4) = step(df(a, b), V4(EQ_THRESHOLD))
private fun neq(a: V4, b: V4) = V4(1f) - eq(a, b)
private fun max(a: V4, b: V4) = map2(a, b) { p, q -> maxOf(p, q) }
private fun wd(a: V4, b: V4, c: V4, d: V4, e: V4, f: V4, g: V4, h: V4) =
    df(a, b) + df(a, c) + df(d, e) + df(d, f) + df(g, h) * 4f

private fun mix(a: FloatArray, b: FloatArray, t: Float) =
    FloatArray(3) { a[it] + (b[it] - a[it]) * t }
private fun cdf(a: FloatArray, b: FloatArray) = abs(a[0] - b[0]) + abs(a[1] - b[1]) + abs(a[2] - b[2])

private const val EQ_THRESHOLD = 15f
private const val LV2_CF = 2f
private val AO = V4(1f, -1f, -1f, 1f)
private val BO = V4(1f, 1f, -1f, -1f)
private val CO = V4(1.5f, 0.5f, -0.5f, 0.5f)
private val AX = V4(1f, -1f, -1f, 1f)
private val BX = V4(0.5f, 2f, -0.5f, -2f)
private val CX = V4(1f, 1f, -0.5f, 0f)
private val AY = V4(1f, -1f, -1f, 1f)
private val BY = V4(2f, 0.5f, -2f, -0.5f)
private val CY = V4(2f, 0f, -1f, 0.5f)
private val CI = V4(0.25f)

/** Side-by-side check of the preview art: no filter, basic smoothing, xBR. */
@androidx.compose.ui.tooling.preview.Preview(widthDp = 390, heightDp = 200)
@androidx.compose.runtime.Composable
private fun FilterComparisonPreview() {
    val art = androidx.compose.runtime.remember { previewArt() }
    val xbr = androidx.compose.runtime.remember { xbrUpscale(art, 4) }
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            art to androidx.compose.ui.graphics.FilterQuality.None,
            art to androidx.compose.ui.graphics.FilterQuality.Low,
            xbr to androidx.compose.ui.graphics.FilterQuality.Low,
        ).forEach { (image, quality) ->
            androidx.compose.foundation.Canvas(
                androidx.compose.ui.Modifier.size(width = 120.dp, height = 160.dp),
            ) {
                drawImage(
                    image,
                    dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                    filterQuality = quality,
                )
            }
        }
    }
}
