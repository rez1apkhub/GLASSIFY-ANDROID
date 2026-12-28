package com.example.wallpaperapp

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Home screen screenshot theke app icon o widget-er jaiga khuje ber kore.
 * Ekhane ML nei: edge detection -> dilate -> connected components. Tai wallpaper khub busy hole
 * vul detection hote pare; UI-te sensitivity slider ar tap diye region on/off kora jay.
 */
object IconDetector {

    private const val WORK_WIDTH = 270
    private const val DILATE = 3

    fun detect(source: Bitmap, sensitivity: Float): List<Region> {
        val dims = RegionGeometry.boundedSize(source.width, source.height, 900, 243000)
        val w = min(WORK_WIDTH, dims[0]).coerceAtLeast(1)
        val h = max(1, (source.height * w / source.width.toFloat()).roundToInt()).coerceAtMost(900)
        val small = Bitmap.createScaledBitmap(source, w, h, true)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        if (small !== source) small.recycle()

        val lum = FloatArray(w * h) { i ->
            val c = px[i]
            0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
        }

        // 1) Edge mask (status bar o nav bar bad)
        val threshold = 80f - 65f * sensitivity.coerceIn(0f, 1f)
        val edge = BooleanArray(w * h)
        val yStart = max(1, (h * 0.05f).toInt())
        val yEnd = min(h - 1, (h * 0.98f).toInt())
        for (y in yStart until yEnd) {
            for (x in 1 until w - 1) {
                val i = y * w + x
                val g = abs(lum[i + 1] - lum[i - 1]) + abs(lum[i + w] - lum[i - w])
                edge[i] = g > threshold
            }
        }

        // 2) Dilate: icon + tar label ek blob hoye jay
        val dilated = dilate(edge, w, h, DILATE)

        // 3) Connected components
        val visited = BooleanArray(w * h)
        val stack = IntArray(w * h)
        val regions = mutableListOf<Region>()

        for (start in 0 until w * h) {
            if (!dilated[start] || visited[start]) continue
            var sp = 0
            stack[sp++] = start
            visited[start] = true
            var minX = w
            var maxX = -1
            var minY = h
            var maxY = -1
            while (sp > 0) {
                val p = stack[--sp]
                val x = p % w
                val y = p / w
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (x > 0 && dilated[p - 1] && !visited[p - 1]) { visited[p - 1] = true; stack[sp++] = p - 1 }
                if (x < w - 1 && dilated[p + 1] && !visited[p + 1]) { visited[p + 1] = true; stack[sp++] = p + 1 }
                if (y > 0 && dilated[p - w] && !visited[p - w]) { visited[p - w] = true; stack[sp++] = p - w }
                if (y < h - 1 && dilated[p + w] && !visited[p + w]) { visited[p + w] = true; stack[sp++] = p + w }
            }

            // dilation-er jonno bbox ta fule thake, tai inset kori
            val x0 = minX + DILATE
            val x1 = maxX - DILATE
            val y0 = minY + DILATE
            val y1 = maxY - DILATE
            val bw = x1 - x0
            val bh = y1 - y0
            if (bw < w * 0.08f || bh < w * 0.05f) continue
            if (bw > w * 0.9f && bh > h * 0.5f) continue // pura wallpaper-er texture, icon na

            val isIcon = bw <= w * 0.26f && bh <= bw * 1.8f
            if (isIcon) {
                // Label bad diye shudhu upor-er square ta nei
                val size = min(bw, bh)
                val circle = looksCircular(edge, w, h, x0, y0, size)
                regions.add(
                    Region(
                        left = x0 / w.toFloat(),
                        top = y0 / h.toFloat(),
                        right = (x0 + bw) / w.toFloat(),
                        bottom = (y0 + bw).coerceAtMost(y1 + 1) / h.toFloat(),
                        kind = RegionKind.ICON,
                        shape = if (circle) IconShape.CIRCLE else IconShape.SQUIRCLE
                    )
                )
            } else {
                regions.add(
                    Region(
                        left = x0 / w.toFloat(),
                        top = y0 / h.toFloat(),
                        right = x1 / w.toFloat(),
                        bottom = y1 / h.toFloat(),
                        kind = RegionKind.WIDGET,
                        shape = IconShape.ROUNDED
                    )
                )
            }
        }
        return regions.sortedWith(compareBy({ (it.top * 40).toInt() }, { it.left })).take(100)
    }

    private fun dilate(src: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
        val tmp = BooleanArray(w * h)
        val out = BooleanArray(w * h)
        val preRow = IntArray(w + 1)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) preRow[x + 1] = preRow[x] + if (src[row + x]) 1 else 0
            for (x in 0 until w) {
                tmp[row + x] = preRow[min(w, x + r + 1)] - preRow[max(0, x - r)] > 0
            }
        }
        val preCol = IntArray(h + 1)
        for (x in 0 until w) {
            for (y in 0 until h) preCol[y + 1] = preCol[y] + if (tmp[y * w + x]) 1 else 0
            for (y in 0 until h) {
                out[y * w + x] = preCol[min(h, y + r + 1)] - preCol[max(0, y - r)] > 0
            }
        }
        return out
    }

    /** Square-er 4 kone edge pixel na thakle gol icon dhore nei. */
    private fun looksCircular(edge: BooleanArray, w: Int, h: Int, x0: Int, y0: Int, size: Int): Boolean {
        if (size < 8) return false
        var total = 0
        for (yy in y0 until min(h, y0 + size)) {
            for (xx in x0 until min(w, x0 + size)) if (edge[yy * w + xx]) total++
        }
        if (total < 8) return false

        val c = max(1, (size * 0.09f).roundToInt())
        val corners = listOf(
            x0 to y0,
            x0 + size - c to y0,
            x0 to y0 + size - c,
            x0 + size - c to y0 + size - c
        )
        var emptyCorners = 0
        for ((cx, cy) in corners) {
            var any = false
            for (yy in cy until cy + c) {
                for (xx in cx until cx + c) {
                    if (xx in 0 until w && yy in 0 until h && edge[yy * w + xx]) any = true
                }
            }
            if (!any) emptyCorners++
        }
        return emptyCorners >= 3
    }
}
