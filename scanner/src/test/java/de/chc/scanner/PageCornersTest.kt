package de.chc.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import de.chc.scanner.core.PageCorners
import de.chc.scanner.core.ScanPages
import java.io.File
import kotlin.math.hypot

/** Scanner spike: corner detection, straightening and the page list – plain JVM, no Android, no OpenCV. */
class PageCornersTest {
    /** Even-odd point-in-polygon test (for drawing the synthetic sheet without AWT, which Android tests lack). */
    private fun inside(x: Double, y: Double, xs: IntArray, ys: IntArray): Boolean {
        var c = false; var j = xs.size - 1
        for (i in xs.indices) {
            if ((ys[i] > y) != (ys[j] > y) && x < (xs[j] - xs[i]) * (y - ys[i]) / (ys[j] - ys[i]).toDouble() + xs[i]) c = !c
            j = i
        }
        return c
    }

    @Test fun findsTiltedSheetOnTable() {
        val w = 1200; val h = 1600
        val xs = intArrayOf(180, 1040, 1100, 120); val ys = intArrayOf(150, 210, 1450, 1390)
        val g = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            when {
                !inside(x + 0.5, y + 0.5, xs, ys) -> 100                       // table
                x in 260..860 && (y - 300) in 0..1000 && (y - 300) % 50 < 12 -> 30 // "text" lines
                else -> 245                                                     // paper
            }
        }
        val q = PageCorners.detect(g, w, h)
        assertNotNull(q)
        val expected = xs.indices.map { xs[it] to ys[it] }
        q!!.points.zip(expected).forEach { (p, e) -> assertTrue("$p vs $e", hypot(p.x - e.first, p.y - e.second) < 12) }
    }

    @Test fun noSheetNoCorners() {
        val dark = IntArray(400 * 300) { 40 } // a dark photo without any sheet
        assertNull(PageCorners.detect(dark, 400, 300))
    }

    @Test fun warpOfIdentityKeepsImage() {
        val w = 50; val h = 40
        val g = IntArray(w * h) { (it % w) * 5 }
        val q = PageCorners.Quad(PageCorners.Point(0.0, 0.0), PageCorners.Point(w - 1.0, 0.0), PageCorners.Point(w - 1.0, h - 1.0), PageCorners.Point(0.0, h - 1.0))
        val out = PageCorners.warp(g, w, h, q, w, h)
        assertEquals(g.toList(), out.toList())
    }

    @Test fun pageList() {
        val p = ScanPages<String>().add("1").add("2").add("3").retake(1, "2b").move(2, 0).remove(1)
        assertEquals(listOf("3", "2b"), p.pages)
    }

    /** Spike run: straightens the phone-photo TEST pages (PGM files written by tools/scanner-spike/to_pgm.py), if present. */
    @Test fun spikeStraightenPhotos() {
        val dir = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "build/scanner-spike/pgm") }.firstOrNull { it.isDirectory } ?: return
        val out = File(dir.parentFile, "warped").apply { mkdirs() }
        val log = StringBuilder()
        dir.listFiles { f -> f.name.endsWith(".pgm") }!!.sortedBy { it.name }.forEach { f ->
            val (w, h, g) = readPgm(f)
            val t0 = System.nanoTime()
            val q = PageCorners.detect(g, w, h)
            if (q == null) { log.append("${f.name}: no sheet found\n"); return@forEach }
            val outW = hypot(q.tr.x - q.tl.x, q.tr.y - q.tl.y).toInt(); val outH = hypot(q.bl.x - q.tl.x, q.bl.y - q.tl.y).toInt()
            val warped = PageCorners.warp(g, w, h, q, outW, outH)
            val ms = (System.nanoTime() - t0) / 1_000_000
            File(out, f.name).outputStream().use { o ->
                o.write("P5\n$outW $outH\n255\n".toByteArray()); o.write(ByteArray(warped.size) { warped[it].toByte() })
            }
            log.append("${f.name}: ${w}x$h -> ${outW}x$outH in $ms ms (JVM)\n")
        }
        File(dir.parentFile, "warp-times.txt").writeText(log.toString())
    }

    private fun readPgm(f: File): Triple<Int, Int, IntArray> {
        val b = f.readBytes(); var pos = 0
        fun token(): String {
            while (b[pos].toInt().toChar().isWhitespace()) pos++
            val s = pos; while (!b[pos].toInt().toChar().isWhitespace()) pos++
            return String(b, s, pos - s)
        }
        check(token() == "P5"); val w = token().toInt(); val h = token().toInt(); token(); pos++
        return Triple(w, h, IntArray(w * h) { b[pos + it].toInt() and 255 })
    }
}
