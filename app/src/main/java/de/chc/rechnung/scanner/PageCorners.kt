package de.chc.rechnung.scanner

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Scanner spike: finds the four corners of a sheet of paper in a photo and straightens it – own small algorithm,
 * no OpenCV (148 MB AAR, see docs/planung/scanner-spike.md). Works on a grey image as an [IntArray] of 0..255, so it
 * runs the same on the phone (from a Bitmap) and in JVM tests. Assumes what a receipt/invoice photo nearly always is:
 * a light sheet on a darker or busier background. The user can always drag the corners (capture screen, later).
 */
object PageCorners {
    data class Point(val x: Double, val y: Double)

    /** Corners in the order top-left, top-right, bottom-right, bottom-left (image coordinates). */
    data class Quad(val tl: Point, val tr: Point, val br: Point, val bl: Point) {
        val points get() = listOf(tl, tr, br, bl)
    }

    /**
     * Corners of the largest bright region (the sheet), or null when none covers at least [minShare] of the image
     * (then the capture screen keeps the whole photo). Steps: downscale to ≤ 400 px, Otsu threshold, largest bright
     * 4-connected region, corners = extreme points along the two diagonals, scaled back up.
     */
    fun detect(grey: IntArray, width: Int, height: Int, minShare: Double = 0.15): Quad? {
        val s = max(1, (max(width, height) + 399) / 400)
        val w = width / s; val h = height / s
        val small = IntArray(w * h) { i -> grey[(i / w) * s * width + (i % w) * s] }
        val t = otsu(small)
        val bright = BooleanArray(w * h) { small[it] > t }
        // Largest 4-connected bright region (iterative flood fill).
        val label = IntArray(w * h); var best = 0; var bestSize = 0; var next = 0
        val stack = IntArray(w * h)
        for (start in 0 until w * h) {
            if (!bright[start] || label[start] != 0) continue
            next++; var size = 0; var sp = 0; stack[sp++] = start; label[start] = next
            while (sp > 0) {
                val p = stack[--sp]; size++
                val x = p % w; val y = p / w
                if (x > 0) push(p - 1, bright, label, next, stack, sp).let { sp = it }
                if (x < w - 1) push(p + 1, bright, label, next, stack, sp).let { sp = it }
                if (y > 0) push(p - w, bright, label, next, stack, sp).let { sp = it }
                if (y < h - 1) push(p + w, bright, label, next, stack, sp).let { sp = it }
            }
            if (size > bestSize) { bestSize = size; best = next }
        }
        if (bestSize < minShare * w * h) return null
        var tl = 0; var tr = 0; var br = 0; var bl = 0
        var minSum = Int.MAX_VALUE; var maxSum = Int.MIN_VALUE; var minDiff = Int.MAX_VALUE; var maxDiff = Int.MIN_VALUE
        for (p in 0 until w * h) {
            if (label[p] != best) continue
            val x = p % w; val y = p / w
            if (x + y < minSum) { minSum = x + y; tl = p }
            if (x + y > maxSum) { maxSum = x + y; br = p }
            if (x - y > maxDiff) { maxDiff = x - y; tr = p }
            if (x - y < minDiff) { minDiff = x - y; bl = p }
        }
        fun pt(p: Int) = Point((p % w + 0.5) * s, (p / w + 0.5) * s)
        return Quad(pt(tl), pt(tr), pt(br), pt(bl))
    }

    private fun push(q: Int, bright: BooleanArray, label: IntArray, id: Int, stack: IntArray, sp: Int): Int {
        if (!bright[q] || label[q] != 0) return sp
        label[q] = id; stack[sp] = q; return sp + 1
    }

    /** Otsu's threshold over a 0..255 histogram. */
    fun otsu(grey: IntArray): Int {
        val hist = IntArray(256); grey.forEach { hist[it.coerceIn(0, 255)]++ }
        val total = grey.size.toDouble(); var sum = 0.0
        for (i in 0..255) sum += i * hist[i].toDouble()
        var sumB = 0.0; var wB = 0.0; var best = 0.0; var t = 127
        for (i in 0..255) {
            wB += hist[i]; if (wB == 0.0) continue
            val wF = total - wB; if (wF == 0.0) break
            sumB += i * hist[i].toDouble()
            val mB = sumB / wB; val mF = (sum - sumB) / wF
            val between = wB * wF * (mB - mF) * (mB - mF)
            if (between > best) { best = between; t = i }
        }
        return t
    }

    /**
     * Straightens [quad] of the source image into an [outW] × [outH] rectangle (perspective transform, bilinear
     * sampling). Pure Kotlin; for an A4 page at ~150 dpi (1240 × 1754) this is a few hundred ms on a phone.
     */
    fun warp(grey: IntArray, width: Int, height: Int, quad: Quad, outW: Int, outH: Int): IntArray {
        val m = homography(listOf(Point(0.0, 0.0), Point(outW - 1.0, 0.0), Point(outW - 1.0, outH - 1.0), Point(0.0, outH - 1.0)), quad.points)
        val out = IntArray(outW * outH)
        for (y in 0 until outH) for (x in 0 until outW) {
            val d = m[6] * x + m[7] * y + 1.0
            val sx = (m[0] * x + m[1] * y + m[2]) / d; val sy = (m[3] * x + m[4] * y + m[5]) / d
            out[y * outW + x] = sample(grey, width, height, sx, sy)
        }
        return out
    }

    private fun sample(g: IntArray, w: Int, h: Int, x: Double, y: Double): Int {
        if (x < 0 || y < 0 || x > w - 1 || y > h - 1) return 255
        val x0 = x.toInt(); val y0 = y.toInt(); val x1 = min(x0 + 1, w - 1); val y1 = min(y0 + 1, h - 1)
        val fx = x - x0; val fy = y - y0
        val top = g[y0 * w + x0] * (1 - fx) + g[y0 * w + x1] * fx
        val bottom = g[y1 * w + x0] * (1 - fx) + g[y1 * w + x1] * fx
        return (top * (1 - fy) + bottom * fy).roundToInt()
    }

    /** 3×3 homography (h33 = 1) mapping [from] to [to], solved from the 8 equations of four point pairs. */
    internal fun homography(from: List<Point>, to: List<Point>): DoubleArray {
        val a = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val (x, y) = from[i]; val (u, v) = to[i]
            a[2 * i] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, u)
            a[2 * i + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, v)
        }
        for (c in 0 until 8) { // Gauss-Jordan with partial pivoting
            val piv = (c until 8).maxByOrNull { kotlin.math.abs(a[it][c]) }!!
            val tmp = a[c]; a[c] = a[piv]; a[piv] = tmp
            val d = a[c][c]; for (k in c..8) a[c][k] /= d
            for (r in 0 until 8) if (r != c) { val f = a[r][c]; if (f != 0.0) for (k in c..8) a[r][k] -= f * a[c][k] }
        }
        return DoubleArray(8) { a[it][8] }
    }
}
