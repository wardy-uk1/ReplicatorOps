package dev.vantara.replicatorops.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import dev.vantara.replicatorops.ui.lcars.LcarsStyle
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Home screen wallpaper, or lock screen (top kept clear for the clock). */
enum class MatrixKind { HOME, LOCK }

/** Display Matrix options. [printerName] null = leave the name off. */
data class MatrixOptions(
    val grids: Boolean = true,
    val readouts: Boolean = true,
    val printerName: String? = null,
)

/**
 * Display Matrix: LCARS wallpaper and lock screen art, laid out for the exact
 * width and height asked for (tall phones, tablets either way up, foldables).
 * Nothing is cropped or stretched: tall screens stack the printer drawing above
 * the readouts, wide ones put them side by side.
 */
object DisplayMatrixArt {
    fun stardate(d: LocalDate): String = "%d%02d.%02d".format(d.year, d.dayOfMonth, d.monthValue)

    fun render(
        width: Int,
        height: Int,
        style: LcarsStyle,
        kind: MatrixKind,
        options: MatrixOptions,
        typeface: Typeface,
        date: LocalDate = LocalDate.now(),
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(bmp), width.toFloat(), height.toFloat(), style, kind, options, typeface, date)
        return bmp
    }

    fun draw(
        canvas: Canvas, w: Float, h: Float, style: LcarsStyle, kind: MatrixKind,
        options: MatrixOptions, typeface: Typeface, date: LocalDate = LocalDate.now(),
    ) = Artist(canvas, w, h, Palette(style), kind, options, typeface, stardate(date)).draw()
}

private class Palette(s: LcarsStyle) {
    val frame = s.frame.toArgb()
    val frameAlt = s.frameAlt.toArgb()
    val nav = s.nav.map { it.toArgb() }
    val extra = s.sidebar.map { it.toArgb() }
    val accent = s.accent.toArgb()
    val accent2 = s.accent2.toArgb()
    val alert = s.alert.toArgb()
    val text = s.text.toArgb()
    val dim = s.dim.toArgb()
    val hint = s.hint.toArgb()
    val id = s.id
}

private class Artist(
    private val c: Canvas,
    private val W: Float,
    private val H: Float,
    private val s: Palette,
    private val kind: MatrixKind,
    private val o: MatrixOptions,
    private val typeface: Typeface,
    private val sd: String,
) {
    private val rng = Random("7-${s.id}-$kind".hashCode())
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { setTypeface(this@Artist.typeface) }

    private fun <T> pick(list: List<T>): T = list[rng.nextInt(list.size)]
    private fun chance(p: Double) = rng.nextDouble() < p

    // ---- Shapes ---------------------------------------------------------------

    private fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, rx: Float = 0f) {
        if (w <= 0f || h <= 0f) return
        fill.color = color
        c.drawRoundRect(RectF(x, y, x + w, y + h), rx, rx, fill)
    }

    /** Bar with optional round end caps. */
    private fun pill(x: Float, y: Float, w: Float, h: Float, color: Int, left: Boolean = true, right: Boolean = true) {
        val r = h / 2
        val l = if (left) r else 0f
        val rr = if (right) r else 0f
        val p = Path().apply {
            addRoundRect(RectF(x, y, x + w, y + h), floatArrayOf(l, l, rr, rr, rr, rr, l, l), Path.Direction.CW)
        }
        fill.color = color
        c.drawPath(p, fill)
    }

    private fun text(
        x: Float, y: Float, str: String, size: Float, color: Int,
        align: Paint.Align = Paint.Align.LEFT, weight: Int = 500, spacing: Float = 0f, alpha: Float = 1f,
    ) {
        textPaint.textSize = size
        textPaint.color = color
        textPaint.alpha = (alpha * 255).toInt()
        textPaint.textAlign = align
        textPaint.letterSpacing = if (size > 0f) spacing / size else 0f
        textPaint.setFontVariationSettings("'wght' $weight")
        c.drawText(str.uppercase(), x, y, textPaint)
    }

    /** LCARS elbow in box (x,y,w,h): vertical arm [bw] wide, horizontal arm [bh] tall. */
    private fun elbow(x: Float, y: Float, w: Float, h: Float, bw: Float, bh: Float, color: Int, bottom: Boolean) {
        val ro = min(bw, h) * 0.9f
        val ri = min(bh, bw) * 0.55f
        val p = Path().apply {
            moveTo(w, 0f)
            lineTo(ro, 0f)
            arcTo(RectF(0f, 0f, 2 * ro, 2 * ro), 270f, -90f, false)
            lineTo(0f, h)
            lineTo(bw, h)
            lineTo(bw, bh + ri)
            arcTo(RectF(bw, bh, bw + 2 * ri, bh + 2 * ri), 180f, 90f, false)
            lineTo(w, bh)
            close()
        }
        val m = Matrix()
        if (bottom) { m.setScale(1f, -1f); m.postTranslate(x, y + h) } else m.setTranslate(x, y)
        p.transform(m)
        fill.color = color
        c.drawPath(p, fill)
    }

    // ---- The Status-screen line drawing of the Q2C (124 x 150 design units) ----

    private fun printer(x: Float, y: Float, width: Float) {
        val k = width / 124f
        c.save()
        c.translate(x, y)
        c.scale(k, k)
        fun sRect(l: Float, t: Float, w: Float, h: Float, rx: Float, color: Int, sw: Float) {
            stroke.color = color; stroke.strokeWidth = sw; stroke.setPathEffect(null)
            c.drawRoundRect(RectF(l, t, l + w, t + h), rx, rx, stroke)
        }
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, sw: Float, dash: Boolean = false) {
            stroke.color = color; stroke.strokeWidth = sw
            stroke.setPathEffect(if (dash) DashPathEffect(floatArrayOf(3f, 3f), 0f) else null)
            c.drawLine(x1, y1, x2, y2, stroke)
        }
        fun dot(cx: Float, cy: Float, color: Int) { fill.color = color; c.drawCircle(cx, cy, 4f, fill) }
        sRect(4f, 4f, 116f, 134f, 8f, s.frame, 3f)
        line(4f, 18f, 120f, 18f, s.frame, 2f)
        sRect(14f, 26f, 96f, 88f, 4f, s.accent2, 2f)
        line(18f, 44f, 106f, 44f, s.frame, 2f)
        fill.color = s.frame; c.drawRoundRect(RectF(52f, 38f, 72f, 52f), 2f, 2f, fill)
        fill.color = s.accent
        c.drawPath(Path().apply { moveTo(58f, 52f); lineTo(66f, 52f); lineTo(62f, 58f); close() }, fill)
        dot(62f, 64f, s.accent)
        line(24f, 48f, 24f, 104f, s.accent2, 1.5f, dash = true)
        line(100f, 48f, 100f, 104f, s.accent2, 1.5f, dash = true)
        fill.color = s.nav[2]; c.drawRoundRect(RectF(26f, 96f, 98f, 101f), 1f, 1f, fill)
        dot(62f, 108f, s.nav[2])
        dot(96f, 32f, s.accent2)
        sRect(86f, 120f, 26f, 12f, 2f, s.frame, 2f)
        line(12f, 138f, 12f, 146f, s.frame, 4f)
        line(112f, 138f, 112f, 146f, s.frame, 4f)
        stroke.setPathEffect(null)
        c.restore()
    }

    /** Temperature-style callouts from the drawing, like the Status screen. */
    private fun callouts(px: Float, py: Float, pw: Float, u: Float) {
        val k = pw / 124f
        val ph = pw * 150f / 124f
        val step = max(0.32f * ph, 9.5f * u)
        data class Row(val cx: Float, val cy: Float, val label: String, val value: String, val color: Int)
        val rows = listOf(
            Row(96f, 32f, "Chamber", "45°", s.accent2),
            Row(62f, 64f, "Extruder", "220°", s.accent),
            Row(62f, 108f, "Build plate", "60°", s.nav[2]),
        )
        val lx = px + pw + 3 * u
        rows.forEachIndexed { i, r ->
            val ax = px + r.cx * k
            val ay = py + r.cy * k
            val ty = py + ph * 0.18f + step * i
            stroke.color = r.color
            stroke.alpha = 204
            stroke.strokeWidth = max(1.5f, u * 0.18f)
            stroke.setPathEffect(null)
            c.drawPath(Path().apply { moveTo(ax, ay); lineTo(lx - u, ty); lineTo(lx, ty) }, stroke)
            stroke.alpha = 255
            val tx = lx + u * 0.8f
            text(tx, ty - 0.4f * u, r.label, 2.4f * u, s.hint, spacing = 0.15f * u)
            text(tx, ty + 4.6f * u, r.value, 5.2f * u, r.color, weight = 600)
        }
    }

    private fun numberGrid(x: Float, y: Float, w: Float, h: Float, u: Float, size: Float = 2.5f * u) {
        val lh = size * 1.35f
        val cols = max(2, (w / (size * 3.6f)).toInt())
        val cw = w / cols
        val rows = max(1, (h / lh).toInt())
        val colours = s.extra + listOf(s.text, s.hint, s.hint)
        for (r in 0 until rows) for (col in 0 until cols) {
            if (chance(0.12)) continue
            val n = pick(listOf(2, 2, 3, 4, 4, 5, 6))
            var v = (pow10(n - 1) + rng.nextInt(pow10(n) - pow10(n - 1))).toString()
            if (chance(0.25) && v.length > 3) v = v.substring(0, 2) + "-" + v.substring(2)
            val colour = pick(colours)
            text(x + (col + 1) * cw - size * 0.3f, y + (r + 1) * lh, v, size, colour, Paint.Align.RIGHT,
                alpha = if (rng.nextDouble() > 0.2) 1f else 0.55f)
        }
    }

    private fun pow10(n: Int): Int { var v = 1; repeat(n) { v *= 10 }; return v }

    /** Segmented "pattern buffer" bar. */
    private fun segBar(x: Float, y: Float, w: Float, h: Float, u: Float, label: String, level: Float) {
        val n = max(8, (w / (2.4f * u)).toInt())
        val gap = 0.45f * u
        val sw = (w - gap * (n - 1)) / n
        val lit = (n * level).toInt()
        for (i in 0 until n) {
            var col = if (i < lit) s.accent else s.dim
            if (i == lit - 1) col = if (chance(0.3)) s.alert else s.accent2
            rect(x + i * (sw + gap), y, sw, h, col, 0.2f * u)
        }
        text(x, y - 0.8f * u, label, 2.2f * u, s.hint, spacing = 0.15f * u)
    }

    private fun sidebar(x: Float, y: Float, w: Float, h: Float, u: Float, labels: List<String>) {
        val gap = 0.7f * u
        val weights = labels.map { pick(listOf(1f, 1.4f, 2f, 2.6f, 3.4f)) }.toMutableList()
        weights[weights.lastIndex] += 2f
        val tot = weights.sum()
        val avail = h - gap * (labels.size - 1)
        var cy = y
        val cols = s.nav + listOf(s.frameAlt, s.accent)
        labels.forEachIndexed { i, lab ->
            val bh = avail * weights[i] / tot
            rect(x, cy, w, bh, cols[i % cols.size])
            if (bh > 3.4f * u) {
                val fs = min(2.3f * u, (w - 1.6f * u) / (lab.length * 0.5f))
                text(x + w - 0.8f * u, cy + bh - 0.9f * u, lab, fs, Color.BLACK, Paint.Align.RIGHT, 600, 0.05f * u)
            }
            cy += bh + gap
        }
    }

    /** Horizontal frame bar in coloured segments, with a round end cap. */
    private fun hbar(x: Float, y: Float, w: Float, h: Float, u: Float) {
        val gap = 0.7f * u
        val capw = h * 1.6f
        val usable = w - capw - gap
        val n = if (usable > 40 * u) 4 else 3
        val fracs = MutableList(n) { 0.6f + rng.nextFloat() }
        fracs[0] += 2f
        val t = fracs.sum()
        var cx = x
        val cols = listOf(s.frame, s.nav[0], s.frameAlt, s.nav[1], s.accent)
        fracs.forEachIndexed { i, f ->
            val sw = (usable - gap * (n - 1)) * f / t
            rect(cx, y, sw, h, cols[i % cols.size])
            cx += sw + gap
        }
        pill(x + w - capw, y, capw, h, s.nav[3], left = false, right = true)
    }

    /** "top": sidebar then an elbow with its bar along the bottom. "main": elbows top and bottom. */
    private fun section(x: Float, y: Float, w: Float, h: Float, u: Float, top: Boolean, sbw: Float, bh: Float, labels: List<String>) {
        val ew = sbw + 10 * u
        if (top) {
            val eh = min(h, sbw * 1.1f + bh)
            sidebar(x, y, sbw, h - eh - 0.7f * u, u, labels)
            elbow(x, y + h - eh, ew, eh, sbw, bh, s.frame, bottom = true)
            hbar(x + ew + 0.7f * u, y + h - bh, w - ew - 0.7f * u, bh, u)
        } else {
            val eh = sbw * 1.1f + bh
            elbow(x, y, ew, eh, sbw, bh, s.frame, bottom = false)
            hbar(x + ew + 0.7f * u, y, w - ew - 0.7f * u, bh, u)
            val midH = h - 2 * eh - 1.4f * u
            if (midH > 4 * u) sidebar(x, y + eh + 0.7f * u, sbw, midH, u, labels)
            elbow(x, y + h - eh, ew, eh, sbw, bh, s.frameAlt, bottom = true)
            hbar(x + ew + 0.7f * u, y + h - bh, w - ew - 0.7f * u, bh, u)
        }
    }

    private fun subtitle(extra: String? = null): String =
        listOfNotNull(o.printerName?.takeIf { it.isNotBlank() }, "Stardate $sd", extra).joinToString("  ·  ")

    // ---- Layout -------------------------------------------------------------------

    fun draw() {
        c.drawColor(Color.BLACK)
        val portrait = H >= W * 1.15f
        val u = if (portrait) min(W, H) / 100f else min(W / 130f, H / 100f)
        val m = 3f * u
        val topInset = H * 0.035f + m       // status bar
        val botInset = H * 0.03f + m        // gesture / navigation bar
        val sbw = if (portrait) 16 * u else 13 * u
        val bh = 2.6f * u
        val x0 = m
        val x1 = W - m

        val mainY: Float
        val mainH: Float
        val labels: List<String>
        if (kind == MatrixKind.HOME) {
            val topH = if (portrait) H * 0.17f else H * 0.24f
            section(x0, topInset, x1 - x0, topH, u, top = true, sbw = sbw, bh = bh,
                labels = listOf("01-" + (1000 + rng.nextInt(9000)), "LCARS"))
            text(x1, topInset + 8.5f * u, "Replicator Ops", 9.5f * u, s.text, Paint.Align.RIGHT, 600, 0.25f * u)
            text(x1, topInset + 13.4f * u, subtitle(), 3.4f * u, s.hint, Paint.Align.RIGHT, 500, 0.3f * u)
            val gx = x0 + sbw + 4 * u
            val gw = (x1 - gx) * (if (portrait) 0.45f else 0.5f)
            val gTop = topInset + 15.5f * u
            val gh = topInset + topH - bh - 1.5f * u - gTop
            if (o.grids && gh > 3 * u) numberGrid(gx, gTop, gw, gh, u, 2.3f * u)
            mainY = topInset + topH + 1.4f * u
            mainH = H - botInset - mainY
            labels = listOf("Status", "Replicator Stores", "Patterns", "History", "Starbase Uplink", "Ops " + (10 + rng.nextInt(90)))
        } else {
            val clear = H * (if (portrait) 0.40f else 0.38f)   // clock and notifications
            pill(x0, topInset, 6 * u, 1.4f * u, s.frame, left = true, right = false)
            pill(x1 - 6 * u, topInset, 6 * u, 1.4f * u, s.frame, left = false, right = true)
            mainY = clear
            mainH = H - botInset - mainY - (if (portrait) H * 0.06f else H * 0.04f)  // fingerprint / shortcuts
            labels = listOf("Status", "Stores", "Uplink", "Secured")
        }

        section(x0, mainY, x1 - x0, mainH, u, top = false, sbw = sbw, bh = bh, labels = labels)

        val cx0 = x0 + sbw + 4 * u
        val cx1 = x1 - 1 * u
        var cy0 = mainY + bh + 4 * u
        val cy1 = mainY + mainH - bh - 4 * u
        val cw = cx1 - cx0
        var ch = cy1 - cy0
        val wide = cw > ch * 1.25f

        if (kind == MatrixKind.LOCK && !wide) {
            text(cx1, cy0 + 7.5f * u, "Replicator Ops", 8 * u, s.text, Paint.Align.RIGHT, 600, 0.25f * u)
            text(cx1, cy0 + 12 * u, subtitle("Access restricted"), 2.8f * u, s.hint, Paint.Align.RIGHT, 500, 0.25f * u)
            cy0 += 16 * u
            ch = cy1 - cy0
        }

        val ratio = 150f / 124f
        if (wide) {
            val pw = min(ch / ratio * 0.92f, cw * 0.32f)
            val ph = pw * ratio
            val px = cx0 + 2 * u
            val py = cy0 + (ch - ph) / 2
            printer(px, py, pw)
            if (o.readouts) callouts(px, py, pw, u)
            val rx = px + pw + (if (o.readouts) 26 * u else 8 * u)
            val rw = cx1 - rx
            if (kind == MatrixKind.LOCK) {
                text(cx1, cy0 + 6.5f * u, "Replicator Ops", 7 * u, s.text, Paint.Align.RIGHT, 600, 0.25f * u)
                text(cx1, cy0 + 10.5f * u, subtitle("Access restricted"), 2.6f * u, s.hint, Paint.Align.RIGHT, 500, 0.25f * u)
                cy0 += 14 * u
                ch = cy1 - cy0
            }
            if (rw > 18 * u) {
                segBar(rx, cy0 + 4 * u, rw, 2.4f * u, u, "Pattern buffer", 0.68f)
                segBar(rx, cy0 + 12 * u, rw, 2.4f * u, u, "Matter stream", 0.42f)
                val gh = ch - 20 * u
                if (o.grids && gh > 6 * u) {
                    numberGrid(rx, cy0 + 18 * u, rw, if (kind == MatrixKind.HOME) gh else min(gh, 14 * u), u)
                }
            }
        } else {
            val pw = min(cw * 0.5f, ch * 0.45f / ratio)
            val ph = pw * ratio
            val px = cx0 + 1 * u
            val py = cy0 + 2 * u
            printer(px, py, pw)
            if (o.readouts) callouts(px, py, pw, u)
            val callBottom = if (o.readouts) py + ph * 0.18f + 2 * max(0.32f * ph, 9.5f * u) + 6 * u else 0f
            var ry = max(py + ph, callBottom) + 6 * u
            val rem = cy1 - ry
            if (rem > 8 * u) { segBar(cx0, ry, cw, 2.2f * u, u, "Pattern buffer", 0.68f); ry += 8 * u }
            if (rem > 16 * u) { segBar(cx0, ry, cw, 2.2f * u, u, "Matter stream", 0.42f); ry += 6 * u }
            val gh = cy1 - ry
            if (o.grids && gh > 4 * u) {
                numberGrid(cx0, ry, cw, if (kind == MatrixKind.HOME) gh else min(gh, 16 * u), u)
            }
        }
    }
}
