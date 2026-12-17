/*
   CPU version of Sp00kyFox's ScaleFX: the settings sheet's preview, and HD sprites (each
   piece of a game's artwork upscaled once when the game loads it).
   Same maths as the five passes in bridge/src/main/assets/ninekey-scalefx (threshold 0.5,
   filter AA on, filter corners on), which the game screen runs on the GPU.

   Copyright (c) 2016 Sp00kyFox - ScaleFX@web.de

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
package com.rkexus.ninekey.bridge

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** ScaleFX always makes a picture this many times bigger. */
const val SCALEFX_SCALE = 3

/**
 * Upscales [bmp] 3× with ScaleFX: smooth edges, only the picture's own colours. With
 * [alphaAware], a see-through pixel next to a solid one counts as an edge (for sprites).
 */
fun scaleFxUpscale(bmp: Bitmap, alphaAware: Boolean = false): Bitmap {
    val w = bmp.width
    val h = bmp.height
    val pixels = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
    fun at(x: Int, y: Int) = y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)

    val dist: (Int, Int) -> Float = if (alphaAware) ::alphaDist else ::dist
    // Pass 0: colour distance from each pixel to its upper-left, upper, upper-right and right neighbours.
    val metric = Array(w * h) { i ->
        val x = i % w
        val y = i / w
        val e = pixels[i]
        F4(
            dist(e, pixels[at(x - 1, y - 1)]),
            dist(e, pixels[at(x, y - 1)]),
            dist(e, pixels[at(x + 1, y - 1)]),
            dist(e, pixels[at(x + 1, y)]),
        )
    }
    fun m(x: Int, y: Int) = metric[at(x, y)]

    // Pass 1: corner strength.
    val strength = Array(w * h) { i ->
        val x = i % w
        val y = i / w
        val a = m(x - 1, y - 1); val b = m(x, y - 1)
        val d = m(x - 1, y); val e = m(x, y); val f = m(x + 1, y)
        val g = m(x - 1, y + 1); val hh = m(x, y + 1); val ii = m(x + 1, y + 1)
        F4(
            str(d.z, d.w, e.y, a.w, d.y),
            str(f.x, e.w, e.y, b.w, f.y),
            str(hh.z, e.w, hh.y, hh.w, ii.y),
            str(hh.x, d.w, hh.y, g.w, g.y),
        )
    }
    fun s(x: Int, y: Int) = strength[at(x, y)]

    // Pass 2: ambiguity solving: which corners are kept, edge direction and orientation.
    val edges = Array(w * h) { i ->
        val x = i % w
        val y = i / w
        val a = m(x - 1, y - 1); val b = m(x, y - 1)
        val d = m(x - 1, y); val e = m(x, y); val f = m(x + 1, y)
        val g = m(x - 1, y + 1); val hh = m(x, y + 1); val ii = m(x + 1, y + 1)
        val As = s(x - 1, y - 1); val Bs = s(x, y - 1); val Cs = s(x + 1, y - 1)
        val Ds = s(x - 1, y); val Es = s(x, y); val Fs = s(x + 1, y)
        val Gs = s(x - 1, y + 1); val Hs = s(x, y + 1); val Is = s(x + 1, y + 1)

        val jSx = junction(As, Bs, Es, Ds); val jDx = dom(As, Bs, Es, Ds)
        val jSy = junction(Bs, Cs, Fs, Es); val jDy = dom(Bs, Cs, Fs, Es)
        val jSz = junction(Es, Fs, Is, Hs); val jDz = dom(Es, Fs, Is, Hs)
        val jSw = junction(Ds, Es, Hs, Gs); val jDw = dom(Ds, Es, Hs, Gs)

        val jx = vote(jDx); val jy = vote(jDy); val jz = vote(jDz); val jw = vote(jDw)

        var res = F4(
            min(jx.z + not(jx.y) * not(jx.w) * gt(jSx.z, 0f) * (jx.x + gt(jSx.x + jSx.z, jSx.y + jSx.w)), 1f),
            min(jy.w + not(jy.z) * not(jy.x) * gt(jSy.w, 0f) * (jy.y + gt(jSy.y + jSy.w, jSy.x + jSy.z)), 1f),
            min(jz.x + not(jz.w) * not(jz.y) * gt(jSz.x, 0f) * (jz.z + gt(jSz.x + jSz.z, jSz.y + jSz.w)), 1f),
            min(jw.y + not(jw.x) * not(jw.z) * gt(jSw.y, 0f) * (jw.w + gt(jSw.y + jSw.w, jSw.x + jSw.z)), 1f),
        )
        // Single pixel and end of line.
        val keep = F4(jx.z, jy.w, jz.x, jw.y)
        res = F4.of { k -> min(res[k] * (keep[k] + not(res[k + 3] * res[k + 1])), 1f) }

        val clr = F4(
            clear(d.z, e.x, d.w, e.y, a.w, d.y),
            clear(f.x, e.z, e.w, e.y, b.w, f.y),
            clear(hh.z, ii.x, e.w, hh.y, hh.w, ii.y),
            clear(hh.x, g.z, d.w, hh.y, g.w, g.y),
        )
        val hz = F4(min(d.w, a.w), min(e.w, b.w), min(e.w, hh.w), min(d.w, g.w))
        val vt = F4(min(e.y, d.y), min(e.y, f.y), min(hh.y, ii.y), min(hh.y, g.y))
        val hz2 = F4(d.w, e.w, e.w, d.w)
        val vt2 = F4(e.y, e.y, hh.y, hh.y)
        Edges(
            corner = BooleanArray(4) { res[it] != 0f },
            hori = BooleanArray(4) { hz[it] < vt[it] && clr[it] != 0f },
            vert = BooleanArray(4) { hz[it] > vt[it] && clr[it] != 0f },
            orient = BooleanArray(4) { hz[it] + hz2[it] > vt[it] + vt2[it] },
        )
    }
    fun ed(x: Int, y: Int) = edges[at(x, y)]

    // Pass 3: which neighbour each of the 3×3 sub-pixels takes its colour from.
    val out = IntArray(w * SCALEFX_SCALE * h * SCALEFX_SCALE)
    val ow = w * SCALEFX_SCALE
    for (y in 0 until h) for (x in 0 until w) {
        val E = ed(x, y)
        val D = ed(x - 1, y); val D0 = ed(x - 2, y); val D1 = ed(x - 3, y)
        val F = ed(x + 1, y); val F0 = ed(x + 2, y); val F1 = ed(x + 3, y)
        val B = ed(x, y - 1); val B0 = ed(x, y - 2); val B1 = ed(x, y - 3)
        val H = ed(x, y + 1); val H0 = ed(x, y + 2); val H1 = ed(x, y + 3)
        val (crn, mid) = subpixels(E, D, D0, D1, F, F0, F1, B, B0, B1, H, H0, H1)

        // Pass 4: the 3× picture.
        for (fy in 0 until SCALEFX_SCALE) for (fx in 0 until SCALEFX_SCALE) {
            val sp = when (fy) {
                0 -> when (fx) { 0 -> crn[0]; 1 -> mid[0]; else -> crn[1] }
                1 -> when (fx) { 0 -> mid[3]; 1 -> 0; else -> mid[1] }
                else -> when (fx) { 0 -> crn[3]; 1 -> mid[2]; else -> crn[2] }
            }
            val (dx, dy) = OFFSETS[sp]
            out[(y * SCALEFX_SCALE + fy) * ow + x * SCALEFX_SCALE + fx] = pixels[at(x + dx, y + dy)]
        }
    }
    return Bitmap.createBitmap(out, ow, h * SCALEFX_SCALE, Bitmap.Config.ARGB_8888)
}

private class Edges(
    val corner: BooleanArray,
    val hori: BooleanArray,
    val vert: BooleanArray,
    val orient: BooleanArray,
)

/** Pass 3 for one pixel: corner (x, y, z, w) and middle sub-pixel sources, 0–8. */
@Suppress("LocalVariableName")
private fun subpixels(
    E: Edges, D: Edges, D0: Edges, D1: Edges, F: Edges, F0: Edges, F1: Edges,
    B: Edges, B0: Edges, B1: Edges, H: Edges, H0: Edges, H1: Edges,
): Pair<IntArray, IntArray> {
    val Ec = E.corner; val Eh = E.hori; val Ev = E.vert; val Eo = E.orient
    val Dc = D.corner; val Dh = D.hori; val Do = D.orient; val D0c = D0.corner; val D0h = D0.hori; val D1h = D1.hori
    val Fc = F.corner; val Fh = F.hori; val Fo = F.orient; val F0c = F0.corner; val F0h = F0.hori; val F1h = F1.hori
    val Bc = B.corner; val Bv = B.vert; val Bo = B.orient; val B0c = B0.corner; val B0v = B0.vert; val B1v = B1.vert
    val Hc = H.corner; val Hv = H.vert; val Ho = H.orient; val H0c = H0.corner; val H0v = H0.vert; val H1v = H1.vert
    val X = 0; val Y = 1; val Z = 2; val W = 3

    // lvl1 corners (filter corners on)
    val lvl1x = Ec[X]; val lvl1y = Ec[Y]; val lvl1z = Ec[Z]; val lvl1w = Ec[W]

    // lvl2 mid (left, right / up, down)
    val lvl2x = (Ec[X] && Eh[Y] && Dc[Z]) to (Ec[Y] && Eh[X] && Fc[W])
    val lvl2y = (Ec[Y] && Ev[Z] && Bc[W]) to (Ec[Z] && Ev[Y] && Hc[X])
    val lvl2z = (Ec[W] && Eh[Z] && Dc[Y]) to (Ec[Z] && Eh[W] && Fc[X])
    val lvl2w = (Ec[X] && Ev[W] && Bc[Z]) to (Ec[W] && Ev[X] && Hc[Y])

    // lvl3 corners (hori, vert)
    val lvl3x = (lvl2x.second && Dh[Y] && Dh[X] && Fh[Z]) to (lvl2w.second && Bv[W] && Bv[X] && Hv[Z])
    val lvl3y = (lvl2x.first && Fh[X] && Fh[Y] && Dh[W]) to (lvl2y.second && Bv[Z] && Bv[Y] && Hv[W])
    val lvl3z = (lvl2z.first && Fh[W] && Fh[Z] && Dh[X]) to (lvl2y.first && Hv[Y] && Hv[Z] && Bv[X])
    val lvl3w = (lvl2z.second && Dh[Z] && Dh[W] && Fh[Y]) to (lvl2w.first && Hv[X] && Hv[W] && Bv[Y])

    // lvl4 corners (hori, vert)
    val lvl4x = (Dc[X] && Dh[Y] && Eh[X] && Eh[Y] && Fh[X] && Fh[Y] && D0c[Z] && D0h[W]) to
        (Bc[X] && Bv[W] && Ev[X] && Ev[W] && Hv[X] && Hv[W] && B0c[Z] && B0v[Y])
    val lvl4y = (Fc[Y] && Fh[X] && Eh[Y] && Eh[X] && Dh[Y] && Dh[X] && F0c[W] && F0h[Z]) to
        (Bc[Y] && Bv[Z] && Ev[Y] && Ev[Z] && Hv[Y] && Hv[Z] && B0c[W] && B0v[X])
    val lvl4z = (Fc[Z] && Fh[W] && Eh[Z] && Eh[W] && Dh[Z] && Dh[W] && F0c[X] && F0h[Y]) to
        (Hc[Z] && Hv[Y] && Ev[Z] && Ev[Y] && Bv[Z] && Bv[Y] && H0c[X] && H0v[W])
    val lvl4w = (Dc[W] && Dh[Z] && Eh[W] && Eh[Z] && Fh[W] && Fh[Z] && D0c[Y] && D0h[X]) to
        (Hc[W] && Hv[X] && Ev[W] && Ev[X] && Bv[W] && Bv[X] && H0c[Y] && H0v[Z])

    // lvl5 mid (left, right / up, down)
    val lvl5x = (lvl4x.first && F0h[X] && F0h[Y] && D1h[Z] && D1h[W]) to
        (lvl4y.first && D0h[Y] && D0h[X] && F1h[W] && F1h[Z])
    val lvl5y = (lvl4y.second && H0v[Y] && H0v[Z] && B1v[W] && B1v[X]) to
        (lvl4z.second && B0v[Z] && B0v[Y] && H1v[X] && H1v[W])
    val lvl5z = (lvl4w.first && F0h[W] && F0h[Z] && D1h[Y] && D1h[X]) to
        (lvl4z.first && D0h[Z] && D0h[W] && F1h[X] && F1h[Y])
    val lvl5w = (lvl4x.second && H0v[X] && H0v[W] && B1v[Z] && B1v[Y]) to
        (lvl4w.second && B0v[W] && B0v[X] && H1v[Y] && H1v[Z])

    // lvl6 corners (hori, vert)
    val lvl6x = (lvl5x.second && D1h[Y] && D1h[X]) to (lvl5w.second && B1v[W] && B1v[X])
    val lvl6y = (lvl5x.first && F1h[X] && F1h[Y]) to (lvl5y.second && B1v[Z] && B1v[Y])
    val lvl6z = (lvl5z.first && F1h[W] && F1h[Z]) to (lvl5y.first && H1v[Y] && H1v[Z])
    val lvl6w = (lvl5z.second && D1h[Z] && D1h[W]) to (lvl5w.first && H1v[X] && H1v[W])

    // sub-pixels: 0 = E, 1 = D, 2 = D0, 3 = F, 4 = F0, 5 = B, 6 = B0, 7 = H, 8 = H0
    val crn = intArrayOf(
        when {
            lvl1x && Eo[X] || lvl3x.first && Eo[Y] || lvl4x.first && Do[X] || lvl6x.first && Fo[Y] -> 5
            lvl1x || lvl3x.second && !Eo[W] || lvl4x.second && !Bo[X] || lvl6x.second && !Ho[W] -> 1
            lvl3x.first -> 3; lvl3x.second -> 7; lvl4x.first -> 2; lvl4x.second -> 6
            lvl6x.first -> 4; lvl6x.second -> 8; else -> 0
        },
        when {
            lvl1y && Eo[Y] || lvl3y.first && Eo[X] || lvl4y.first && Fo[Y] || lvl6y.first && Do[X] -> 5
            lvl1y || lvl3y.second && !Eo[Z] || lvl4y.second && !Bo[Y] || lvl6y.second && !Ho[Z] -> 3
            lvl3y.first -> 1; lvl3y.second -> 7; lvl4y.first -> 4; lvl4y.second -> 6
            lvl6y.first -> 2; lvl6y.second -> 8; else -> 0
        },
        when {
            lvl1z && Eo[Z] || lvl3z.first && Eo[W] || lvl4z.first && Fo[Z] || lvl6z.first && Do[W] -> 7
            lvl1z || lvl3z.second && !Eo[Y] || lvl4z.second && !Ho[Z] || lvl6z.second && !Bo[Y] -> 3
            lvl3z.first -> 1; lvl3z.second -> 5; lvl4z.first -> 4; lvl4z.second -> 8
            lvl6z.first -> 2; lvl6z.second -> 6; else -> 0
        },
        when {
            lvl1w && Eo[W] || lvl3w.first && Eo[Z] || lvl4w.first && Do[W] || lvl6w.first && Fo[Z] -> 7
            lvl1w || lvl3w.second && !Eo[X] || lvl4w.second && !Ho[W] || lvl6w.second && !Bo[X] -> 1
            lvl3w.first -> 3; lvl3w.second -> 5; lvl4w.first -> 2; lvl4w.second -> 8
            lvl6w.first -> 4; lvl6w.second -> 6; else -> 0
        },
    )
    val mid = intArrayOf(
        when {
            lvl2x.first && Eo[X] || lvl2x.second && Eo[Y] || lvl5x.first && Do[X] || lvl5x.second && Fo[Y] -> 5
            lvl2x.first -> 1; lvl2x.second -> 3; lvl5x.first -> 2; lvl5x.second -> 4
            Ec[X] && Dc[Z] && Ec[Y] && Fc[W] -> if (Eo[X]) (if (Eo[Y]) 5 else 3) else 1
            else -> 0
        },
        when {
            lvl2y.first && !Eo[Y] || lvl2y.second && !Eo[Z] || lvl5y.first && !Bo[Y] || lvl5y.second && !Ho[Z] -> 3
            lvl2y.first -> 5; lvl2y.second -> 7; lvl5y.first -> 6; lvl5y.second -> 8
            Ec[Y] && Bc[W] && Ec[Z] && Hc[X] -> if (!Eo[Y]) (if (!Eo[Z]) 3 else 7) else 5
            else -> 0
        },
        when {
            lvl2z.first && Eo[W] || lvl2z.second && Eo[Z] || lvl5z.first && Do[W] || lvl5z.second && Fo[Z] -> 7
            lvl2z.first -> 1; lvl2z.second -> 3; lvl5z.first -> 2; lvl5z.second -> 4
            Ec[Z] && Fc[X] && Ec[W] && Dc[Y] -> if (Eo[Z]) (if (Eo[W]) 7 else 1) else 3
            else -> 0
        },
        when {
            lvl2w.first && !Eo[X] || lvl2w.second && !Eo[W] || lvl5w.first && !Bo[X] || lvl5w.second && !Ho[W] -> 1
            lvl2w.first -> 5; lvl2w.second -> 7; lvl5w.first -> 6; lvl5w.second -> 8
            Ec[W] && Hc[Y] && Ec[X] && Bc[Z] -> if (!Eo[W]) (if (!Eo[X]) 1 else 5) else 7
            else -> 0
        },
    )
    return crn to mid
}

/** Where each sub-pixel source is, from the pixel: E, D, D0, F, F0, B, B0, H, H0. */
private val OFFSETS = arrayOf(0 to 0, -1 to 0, -2 to 0, 1 to 0, 2 to 0, 0 to -1, 0 to -2, 0 to 1, 0 to 2)

private class F4(val x: Float, val y: Float, val z: Float, val w: Float) {
    /** Component [i] mod 4, so [i] + 1 is GLSL's .yzwx and [i] + 3 its .wxyz. */
    operator fun get(i: Int) = when (i and 3) { 0 -> x; 1 -> y; 2 -> z; else -> w }

    companion object {
        inline fun of(f: (Int) -> Float) = F4(f(0), f(1), f(2), f(3))
    }
}

/** Colour distance (compuphase's weighted RGB), 0–1. */
private fun dist(a: Int, b: Int): Float {
    val ar = (a shr 16 and 0xFF) / 255f; val ag = (a shr 8 and 0xFF) / 255f; val ab = (a and 0xFF) / 255f
    val br = (b shr 16 and 0xFF) / 255f; val bg = (b shr 8 and 0xFF) / 255f; val bb = (b and 0xFF) / 255f
    val r = 0.5f * (ar + br)
    val dr = ar - br; val dg = ag - bg; val db = ab - bb
    return sqrt((2f + r) * dr * dr + 4f * dg * dg + (3f - r) * db * db) / 3f
}

/** [dist] for sprites: solid next to see-through is as different as it gets; two see-through pixels are alike. */
private fun alphaDist(a: Int, b: Int): Float {
    val aSolid = a ushr 24 >= 128
    val bSolid = b ushr 24 >= 128
    return when {
        aSolid != bSolid -> 1f
        !aSolid -> 0f
        else -> dist(a, b)
    }
}

/** Pass 1's corner strength, for a corner distance [d] and edge pairs (ax, ay), (bx, by). */
private fun str(d: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
    val diff = ax - ay
    val wght1 = max(CLR - d, 0f) / CLR
    val wght2 = ((1f - d) + if (min(ax, bx) + ax > min(ay, by) + ay) diff else -diff).coerceIn(0f, 1f)
    return wght1 * wght2 * (ax * ay)
}

/** The four strengths that meet at a junction, from the pixels around it. */
private fun junction(p: F4, q: F4, r: F4, s: F4) = F4(p.z, q.w, r.x, s.y)

/** Corner dominance at a junction. */
private fun dom(p: F4, q: F4, r: F4, s: F4) = F4(
    2f * p.z - (p.y + p.w),
    2f * q.w - (q.z + q.x),
    2f * r.x - (r.w + r.y),
    2f * s.y - (s.x + s.z),
)

/** Majority vote for ambiguous dominance junctions. */
private fun vote(j: F4) = F4.of { k ->
    min(gt(j[k], 0f) * (leq(j[k + 1], 0f) * leq(j[k + 3], 0f) + gt(j[k] + j[k + 2], j[k + 1] + j[k + 3])), 1f)
}

/** Necessary but not sufficient junction condition for orthogonal edges. */
private fun clear(cx: Float, cy: Float, ax: Float, ay: Float, bx: Float, by: Float): Float =
    if (cx >= max(min(ax, ay), min(bx, by)) && cy >= max(min(ax, by), min(bx, ay))) 1f else 0f

private fun gt(a: Float, b: Float) = if (a > b) 1f else 0f
private fun leq(a: Float, b: Float) = if (a <= b) 1f else 0f
private fun not(a: Float) = 1f - a

/** ScaleFX's threshold (0.5, libretro's default). */
private const val CLR = 0.5f
