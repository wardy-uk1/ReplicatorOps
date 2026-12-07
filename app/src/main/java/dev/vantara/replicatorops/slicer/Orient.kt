package dev.vantara.replicatorops.slicer

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Finds the best way up to print an object, and lays it on a chosen face.
 *
 * "Best" is balanced: little overhang to support, a good flat base on the bed and a low
 * height (print time and wobble). Candidates are the model's biggest flat faces plus the six
 * straight-down directions; each is scored and the lowest score wins.
 */
object Orient {

    /** How one way up scored (lower [score] is better). */
    data class Score(
        /** Direction in the model (unit vector) that ends up pointing at the bed. */
        val down: DoubleArray,
        val overhang: Double,
        val contact: Double,
        val height: Double,
        val score: Double,
    )

    private const val OVERHANG_COS = 0.7071   // facing down more than 45° from vertical
    private const val FLAT_COS = 0.9986       // within about 3° of facing straight down
    private const val CONTACT_TOL = 0.3       // mm above the lowest point that still counts as on the bed
    private const val MAX_SAMPLE = 250_000    // triangles looked at (larger models are sampled)

    fun normal(t: FloatArray, i: Int): DoubleArray {
        val b = i * 9
        val ux = (t[b + 3] - t[b]).toDouble(); val uy = (t[b + 4] - t[b + 1]).toDouble(); val uz = (t[b + 5] - t[b + 2]).toDouble()
        val vx = (t[b + 6] - t[b]).toDouble(); val vy = (t[b + 7] - t[b + 1]).toDouble(); val vz = (t[b + 8] - t[b + 2]).toDouble()
        return doubleArrayOf(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx)  // length = 2 × area
    }

    private fun unit(v: DoubleArray): DoubleArray {
        val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        return if (l < 1e-12) doubleArrayOf(0.0, 0.0, -1.0) else doubleArrayOf(v[0] / l, v[1] / l, v[2] / l)
    }

    /** Scores every candidate way up for mesh [t]; best first. */
    fun candidates(t: FloatArray): List<Score> {
        val n = t.size / 9
        if (n == 0) return emptyList()
        val step = max(1, n / MAX_SAMPLE)
        val idx = (0 until n step step).toList()
        val normals = idx.map { normal(t, it) }
        val areas = normals.map { sqrt(it[0] * it[0] + it[1] * it[1] + it[2] * it[2]) / 2 }
        val units = normals.map(::unit)
        val total = areas.sum().coerceAtLeast(1e-9)

        // Biggest flat faces: cluster normals by direction, weighted by area.
        data class Cluster(var x: Double, var y: Double, var z: Double, var area: Double)
        val clusters = ArrayList<Cluster>()
        val order = idx.indices.sortedByDescending { areas[it] }.take(6000)
        for (k in order) {
            val u = units[k]; val a = areas[k]
            val c = clusters.firstOrNull { c ->
                val l = sqrt(c.x * c.x + c.y * c.y + c.z * c.z)
                (c.x * u[0] + c.y * u[1] + c.z * u[2]) / l > 0.996
            }
            if (c == null) { if (clusters.size < 400) clusters += Cluster(u[0] * a, u[1] * a, u[2] * a, a) }
            else { c.x += u[0] * a; c.y += u[1] * a; c.z += u[2] * a; c.area += a }
        }
        val dirs = ArrayList<DoubleArray>()
        clusters.sortedByDescending { it.area }.take(40).forEach { dirs += unit(doubleArrayOf(it.x, it.y, it.z)) }
        listOf(
            doubleArrayOf(0.0, 0.0, -1.0), doubleArrayOf(0.0, 0.0, 1.0), doubleArrayOf(1.0, 0.0, 0.0),
            doubleArrayOf(-1.0, 0.0, 0.0), doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(0.0, -1.0, 0.0),
        ).forEach { d -> if (dirs.none { it[0] * d[0] + it[1] * d[1] + it[2] * d[2] > 0.999 }) dirs += d }

        // Raw measures for each direction.
        data class Raw(val d: DoubleArray, val overhang: Double, val contact: Double, val height: Double)
        val raws = dirs.map { d ->
            // Height above the bed of a point = -(p · d), shifted so the lowest point is 0.
            var lo = Double.MAX_VALUE; var hi = -Double.MAX_VALUE
            for (k in idx) {
                val b = k * 9
                for (v in 0 until 3) {
                    val h = -(t[b + v * 3] * d[0] + t[b + v * 3 + 1] * d[1] + t[b + v * 3 + 2] * d[2])
                    if (h < lo) lo = h; if (h > hi) hi = h
                }
            }
            var overhang = 0.0; var contact = 0.0
            for ((j, k) in idx.withIndex()) {
                val u = units[j]
                val facing = u[0] * d[0] + u[1] * d[1] + u[2] * d[2]   // 1 = facing straight down
                if (facing < OVERHANG_COS) continue
                val b = k * 9
                var top = -Double.MAX_VALUE
                for (v in 0 until 3) {
                    val h = -(t[b + v * 3] * d[0] + t[b + v * 3 + 1] * d[1] + t[b + v * 3 + 2] * d[2]) - lo
                    if (h > top) top = h
                }
                if (top <= CONTACT_TOL && facing >= FLAT_COS) contact += areas[j] else overhang += areas[j] * facing
            }
            Raw(d, overhang, contact, hi - lo)
        }
        val maxContact = raws.maxOf { it.contact }.coerceAtLeast(1e-9)
        val maxHeight = raws.maxOf { it.height }.coerceAtLeast(1e-9)
        return raws.map { r ->
            // Balanced: support matters most, then a solid base, then height.
            var score = 1.0 * (r.overhang / total) + 0.35 * (1 - r.contact / maxContact) + 0.25 * (r.height / maxHeight)
            if (r.contact < 0.02 * maxContact) score += 0.3   // would balance on a point or edge
            Score(r.d, r.overhang, r.contact, r.height, score)
        }.sortedBy { it.score }
    }

    /** Direction (in the model) that should face the bed for the best print. */
    fun best(t: FloatArray): DoubleArray = candidates(t).firstOrNull()?.down ?: doubleArrayOf(0.0, 0.0, -1.0)

    /**
     * Turns the mesh so [down] points at the bed (0, 0, -1) and sets it back down on the bed,
     * centred where it was.
     */
    fun layOn(t: FloatArray, down: DoubleArray): FloatArray {
        val d = unit(down)
        val r = rotationTo(d, doubleArrayOf(0.0, 0.0, -1.0))
        val out = FloatArray(t.size)
        val count = t.size / 3
        var cx = 0.0; var cy = 0.0
        for (i in 0 until count) { cx += t[i * 3]; cy += t[i * 3 + 1] }
        cx /= max(1, count); cy /= max(1, count)
        var minZ = Double.MAX_VALUE
        for (i in 0 until count) {
            val x = t[i * 3].toDouble(); val y = t[i * 3 + 1].toDouble(); val z = t[i * 3 + 2].toDouble()
            val nx = r[0] * x + r[1] * y + r[2] * z
            val ny = r[3] * x + r[4] * y + r[5] * z
            val nz = r[6] * x + r[7] * y + r[8] * z
            out[i * 3] = nx.toFloat(); out[i * 3 + 1] = ny.toFloat(); out[i * 3 + 2] = nz.toFloat()
            if (nz < minZ) minZ = nz
        }
        // Back to the same centre, resting on the bed.
        var ncx = 0.0; var ncy = 0.0
        for (i in 0 until count) { ncx += out[i * 3]; ncy += out[i * 3 + 1] }
        ncx /= max(1, count); ncy /= max(1, count)
        for (i in 0 until count) {
            out[i * 3] = (out[i * 3] - ncx + cx).toFloat()
            out[i * 3 + 1] = (out[i * 3 + 1] - ncy + cy).toFloat()
            out[i * 3 + 2] = (out[i * 3 + 2] - minZ).toFloat()
        }
        return out
    }

    /** True when [down] is already (within ~1°) pointing at the bed. */
    fun alreadyDown(down: DoubleArray): Boolean = unit(down)[2] < -0.9998

    /** Row-major 3×3 rotation taking unit vector [a] onto unit vector [b] (Rodrigues). */
    fun rotationTo(a: DoubleArray, b: DoubleArray): DoubleArray {
        val vx = a[1] * b[2] - a[2] * b[1]; val vy = a[2] * b[0] - a[0] * b[2]; val vz = a[0] * b[1] - a[1] * b[0]
        val c = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        if (c > 0.999999) return doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        if (c < -0.999999) {
            // Opposite: turn 180° about any axis at right angles to a.
            val axis = unit(if (abs(a[0]) < 0.9) doubleArrayOf(0.0, -a[2], a[1]) else doubleArrayOf(-a[2], 0.0, a[0]))
            val (x, y, z) = Triple(axis[0], axis[1], axis[2])
            return doubleArrayOf(2 * x * x - 1, 2 * x * y, 2 * x * z, 2 * x * y, 2 * y * y - 1, 2 * y * z, 2 * x * z, 2 * y * z, 2 * z * z - 1)
        }
        val k = 1 / (1 + c)
        return doubleArrayOf(
            vx * vx * k + c, vx * vy * k - vz, vx * vz * k + vy,
            vy * vx * k + vz, vy * vy * k + c, vy * vz * k - vx,
            vz * vx * k - vy, vz * vy * k + vx, vz * vz * k + c,
        )
    }
}
