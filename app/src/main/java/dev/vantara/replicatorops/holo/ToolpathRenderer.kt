package dev.vantara.replicatorops.holo

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import dev.vantara.replicatorops.slicer.GcodeLayers
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws a sliced file's printed lines in 3D, each in its filament's colour, with the same
 * camera as the mesh view. Big files are thinned out so it stays quick on a phone.
 */
class ToolpathRenderer(private val path: Toolpath, private val maxLines: Int = 350_000) {
    private val layers = path.layers.layers
    private val minX: Float; private val maxX: Float; private val minY: Float; private val maxY: Float
    private val maxZ: Float = layers.maxOfOrNull { it.z } ?: 0f
    private val step: Int

    init {
        var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        for (l in layers) {
            var i = 0
            while (i < l.count * 4) {
                val x = l.lines[i]; val y = l.lines[i + 1]
                if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
                i += 4
            }
        }
        if (x0 > x1) { x0 = 0f; x1 = 0f; y0 = 0f; y1 = 0f }
        minX = x0; maxX = x1; minY = y0; maxY = y1
        step = max(1, path.layers.segmentCount / maxLines)
    }

    val layerCount: Int get() = layers.size
    fun layerZ(i: Int): Float = layers.getOrNull(i)?.z ?: 0f

    private val cx get() = (minX + maxX) / 2
    private val cy get() = (minY + maxY) / 2
    private val radius: Float get() {
        val dx = maxX - minX; val dy = maxY - minY
        return max(10f, sqrt(dx * dx + dy * dy + maxZ * maxZ) / 2)
    }

    private val paint = Paint().apply { isAntiAlias = false; strokeWidth = 1.6f; style = Paint.Style.STROKE }

    /** Draws layers 0..[upTo] (the top one brighter), [hiddenTools] left out. */
    fun draw(
        canvas: Canvas, w: Int, h: Int, turn: Float, tilt: Float, zoom: Float, panX: Float, panY: Float,
        upTo: Int, hiddenTools: Set<Int>,
    ) {
        canvas.drawColor(Color.BLACK)
        val scale = min(w, h) * 0.46f / radius * zoom
        val ct = cos(turn); val st = sin(turn)
        val cT = cos(tilt); val sT = sin(tilt)
        val ox = w / 2f + panX; val oy = h / 2f + panY
        val midZ = maxZ / 2
        paint.strokeWidth = (1.2f * zoom).coerceIn(1f, 4f)
        // Lines grouped by colour, then drawn in one call each.
        val batch = HashMap<Int, FloatArray>()
        val fill = HashMap<Int, Int>()
        fun flush(c: Int) {
            val a = batch[c] ?: return
            val n = fill[c] ?: 0
            if (n > 0) { paint.color = c; canvas.drawLines(a, 0, n, paint) }
            fill[c] = 0
        }
        val last = upTo.coerceIn(0, layers.size - 1)
        var k = 0
        for (li in 0..last) {
            val l = layers[li]
            val top = li == last
            val zs = (l.z - midZ) * sT
            for (s in 0 until l.count) {
                if (!top && (k++ % step) != 0) continue
                val tool = l.tools[s].toInt()
                if (tool in hiddenTools) continue
                val base = path.colours.getOrNull(tool)?.toInt() ?: GOLD
                // Lower layers a touch darker, so the shape reads; the current layer bright.
                val shade = if (top) 1f else 0.55f + 0.35f * (li.toFloat() / max(1, last))
                val c = Color.rgb((Color.red(base) * shade).toInt(), (Color.green(base) * shade).toInt(), (Color.blue(base) * shade).toInt()) and 0xFFF8F8F8.toInt() or 0xFF000000.toInt()
                val arr = batch.getOrPut(c) { FloatArray(4096) }
                var n = fill[c] ?: 0
                val b = s * 4
                val x0 = l.lines[b] - cx; val y0 = l.lines[b + 1] - cy; val x1 = l.lines[b + 2] - cx; val y1 = l.lines[b + 3] - cy
                arr[n++] = ox + (x0 * ct - y0 * st) * scale
                arr[n++] = oy - ((x0 * st + y0 * ct) * cT + zs) * scale
                arr[n++] = ox + (x1 * ct - y1 * st) * scale
                arr[n++] = oy - ((x1 * st + y1 * ct) * cT + zs) * scale
                fill[c] = n
                if (n == arr.size) flush(c)
            }
        }
        for (c in batch.keys) flush(c)
    }

    companion object { const val GOLD = 0xFFFFCC66.toInt() }
}
