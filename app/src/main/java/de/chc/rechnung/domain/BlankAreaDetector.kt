package de.chc.rechnung.domain

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Best-effort, purely-heuristic scan for empty-looking rectangular areas on
 * a photographed/scanned Vordruck — **not** real form understanding. It has
 * no idea which field belongs where; it only finds light/blank patches that
 * are plausibly a place to put *something*. The app surfaces each result as
 * a tappable marker the user assigns to a specific field themselves — the
 * automation is "find candidate empty spots", not "read the form", which is
 * an honest scope for pure-Kotlin pixel scanning without a real CV/ML
 * library (deliberately avoided here to keep the app dependency-free).
 *
 * Method: downsample the bitmap onto a coarse grid, mark each cell "blank"
 * if its average brightness is above a threshold (sampling every few pixels
 * per cell for speed, not every pixel), then greedily grow maximal blank
 * rectangles out of connected blank cells. Regions are ranked by area and
 * capped at [maxCandidates] so the canvas doesn't get flooded with markers.
 */
object BlankAreaDetector {

    data class Candidate(val xMm: Float, val yMm: Float, val widthMm: Float, val heightMm: Float)

    private const val GRID_COLS = 60
    private const val BLANK_THRESHOLD = 200 // 0..255 average brightness; above this counts as "blank paper"
    private const val SAMPLE_STEP = 3 // sample every 3rd pixel per axis within a cell, for speed
    private const val MIN_WIDTH_CELLS = 3
    private const val MIN_HEIGHT_CELLS = 2

    fun findBlankRegions(bitmap: Bitmap, pageWidthMm: Float, pageHeightMm: Float, maxCandidates: Int = 12): List<Candidate> {
        if (bitmap.width <= 0 || bitmap.height <= 0 || pageWidthMm <= 0f || pageHeightMm <= 0f) return emptyList()

        val cols = GRID_COLS
        val rows = (cols * (pageHeightMm / pageWidthMm)).toInt().coerceAtLeast(1)
        val cellW = (bitmap.width / cols).coerceAtLeast(1)
        val cellH = (bitmap.height / rows).coerceAtLeast(1)

        val blank = Array(rows) { r ->
            BooleanArray(cols) { c -> isCellBlank(bitmap, c * cellW, r * cellH, cellW, cellH) }
        }

        val visited = Array(rows) { BooleanArray(cols) }
        val regions = mutableListOf<Candidate>()

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (!blank[r][c] || visited[r][c]) continue

                // Grow right along this row while still blank.
                var c2 = c
                while (c2 + 1 < cols && blank[r][c2 + 1] && !visited[r][c2 + 1]) c2++

                // Grow down while the whole [c, c2] row-span stays blank.
                var r2 = r
                growDown@ while (r2 + 1 < rows) {
                    for (cc in c..c2) {
                        if (!blank[r2 + 1][cc] || visited[r2 + 1][cc]) break@growDown
                    }
                    r2++
                }

                for (rr in r..r2) for (cc in c..c2) visited[rr][cc] = true

                val widthCells = c2 - c + 1
                val heightCells = r2 - r + 1
                if (widthCells >= MIN_WIDTH_CELLS && heightCells >= MIN_HEIGHT_CELLS) {
                    val xMm = (c.toFloat() / cols) * pageWidthMm
                    val yMm = (r.toFloat() / rows) * pageHeightMm
                    val wMm = (widthCells.toFloat() / cols) * pageWidthMm
                    val hMm = (heightCells.toFloat() / rows) * pageHeightMm
                    regions.add(Candidate(xMm, yMm, wMm, hMm))
                }
            }
        }

        // Centered (ish) suggested point per region, largest regions first.
        return regions
            .sortedByDescending { it.widthMm * it.heightMm }
            .take(maxCandidates)
            .map { it.copy(xMm = it.xMm + it.widthMm / 4f, yMm = it.yMm + it.heightMm / 2f) }
    }

    private fun isCellBlank(bitmap: Bitmap, x0: Int, y0: Int, cellW: Int, cellH: Int): Boolean {
        var sum = 0L
        var count = 0
        var sx = x0
        while (sx < x0 + cellW && sx < bitmap.width) {
            var sy = y0
            while (sy < y0 + cellH && sy < bitmap.height) {
                val px = bitmap.getPixel(sx, sy)
                sum += (Color.red(px) + Color.green(px) + Color.blue(px)) / 3
                count++
                sy += SAMPLE_STEP
            }
            sx += SAMPLE_STEP
        }
        val avg = if (count > 0) sum / count else 255L
        return avg > BLANK_THRESHOLD
    }
}
