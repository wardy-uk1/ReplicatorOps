package dev.vantara.replicatorops.slicer

import kotlin.math.sqrt

/**
 * Colours painted on a model in Bambu Studio, OrcaSlicer, QIDI Studio (paint_color) or
 * PrusaSlicer (slic3rpe:mmu_segmentation).
 *
 * Each painted triangle carries a hex string: a tree that splits the triangle into smaller ones
 * (TriangleSelector's format), each leaf with a state: 0 = the part's own filament, n = filament n.
 * The string is read from its end, one hex digit at a time, children last-first.
 *
 * CuraEngine slices closed volumes, not painted surfaces, so each colour becomes a thin closed
 * shell just under its painted surface ([shell]); it's sliced first and cut out of the object.
 */
object Paint {

    /** Default depth of a painted colour under the surface (mm): enough for walls and top/bottom skins. */
    const val DEPTH = 1.0f

    /** Thinnest a painted colour goes, even on a very thin wall (mm). */
    const val MIN_DEPTH = 0.15f

    /**
     * Splits triangle [v] (x,y,z × 3) by the paint [code] into (state, triangle) leaves.
     * Leaves with state 0 are left out. Returns an empty list if the code is malformed.
     */
    internal fun decode(code: String, v: FloatArray, out: MutableMap<Int, FloatArrayList> = HashMap()): MutableMap<Int, FloatArrayList> {
        // Hex digits from the end.
        val nibbles = IntArray(code.length)
        var n = 0
        for (i in code.length - 1 downTo 0) {
            val c = code[i]
            nibbles[n++] = when (c) {
                in '0'..'9' -> c - '0'
                in 'A'..'F' -> c - 'A' + 10
                in 'a'..'f' -> c - 'a' + 10
                else -> return out
            }
        }
        var pos = 0
        var corrupt = false
        fun next(): Int = if (pos < n) nibbles[pos++] else { corrupt = true; 0 }
        val found = HashMap<Int, FloatArrayList>()

        fun mid(a: FloatArray, i: Int, j: Int): FloatArray =
            floatArrayOf((a[i * 3] + a[j * 3]) / 2, (a[i * 3 + 1] + a[j * 3 + 1]) / 2, (a[i * 3 + 2] + a[j * 3 + 2]) / 2)

        fun tri(vararg p: FloatArray): FloatArray = FloatArray(9).also { t -> for (k in 0 until 3) System.arraycopy(p[k], 0, t, k * 3, 3) }

        fun node(t: FloatArray, depth: Int) {
            if (corrupt || depth > 30) { corrupt = true; return }
            val code0 = next()
            val sides = code0 and 0b11
            if (sides == 0) {
                val state = if ((code0 and 0b1100) == 0b1100) { val x = next(); if (x == 0b1111) next() + 18 else x + 3 } else code0 shr 2
                if (state != 0) found.getOrPut(state) { FloatArrayList() }.let { l -> for (k in 0 until 9) l.add(t[k]) }
                return
            }
            val special = if (sides == 3) 0 else code0 shr 2
            if (special > 2) { corrupt = true; return }
            // Vertices starting from the special side, as PrusaSlicer's perform_split.
            val p0 = floatArrayOf(t[special * 3], t[special * 3 + 1], t[special * 3 + 2])
            val s1 = (special + 1) % 3; val s2 = (special + 2) % 3
            val p1 = floatArrayOf(t[s1 * 3], t[s1 * 3 + 1], t[s1 * 3 + 2])
            val p2 = floatArrayOf(t[s2 * 3], t[s2 * 3 + 1], t[s2 * 3 + 2])
            val r = tri(p0, p1, p2)
            val children: List<FloatArray> = when (sides) {
                1 -> { val m = mid(r, 1, 2); listOf(tri(p0, p1, m), tri(m, p2, p0)) }
                2 -> {
                    val m01 = mid(r, 0, 1); val m02 = mid(r, 0, 2)
                    listOf(tri(p0, m01, m02), tri(m01, p1, m02), tri(p1, p2, m02))
                }
                else -> {
                    val m01 = mid(r, 0, 1); val m12 = mid(r, 1, 2); val m20 = mid(r, 2, 0)
                    listOf(tri(p0, m01, m20), tri(m01, p1, m12), tri(m12, p2, m20), tri(m01, m12, m20))
                }
            }
            // Stored last child first.
            for (c in children.indices.reversed()) node(children[c], depth + 1)
        }

        node(v, 0)
        if (!corrupt) for ((k, l) in found) {
            val dst = out.getOrPut(k) { FloatArrayList() }
            val a = l.toArray()
            for (x in a) dst.add(x)
        }
        return out
    }

    /**
     * A closed shell under painted triangles [t] (outward-facing, as on the model): the painted
     * surface on top, the same surface moved [depth] mm inwards underneath, and walls around
     * the edges of each painted patch.
     */
    fun shell(t: FloatArray, depth: Float = DEPTH, solid: Thickness? = null): FloatArray {
        val count = t.size / 9
        if (count == 0) return FloatArray(0)
        fun key(i: Int): Long {
            val x = Math.round(t[i] * 2000.0); val y = Math.round(t[i + 1] * 2000.0); val z = Math.round(t[i + 2] * 2000.0)
            return (x * 73856093L) xor (y * 19349663L) xor (z * 83492791L)
        }
        // Vertex normals (area-weighted) for the inward offset, shared by touching triangles.
        val normals = HashMap<Long, DoubleArray>()
        val keys = LongArray(count * 3)
        for (f in 0 until count) {
            val b = f * 9
            val ux = (t[b + 3] - t[b]).toDouble(); val uy = (t[b + 4] - t[b + 1]).toDouble(); val uz = (t[b + 5] - t[b + 2]).toDouble()
            val vx = (t[b + 6] - t[b]).toDouble(); val vy = (t[b + 7] - t[b + 1]).toDouble(); val vz = (t[b + 8] - t[b + 2]).toDouble()
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            for (k in 0 until 3) {
                val kk = key(b + k * 3); keys[f * 3 + k] = kk
                val acc = normals.getOrPut(kk) { DoubleArray(3) }
                acc[0] += nx; acc[1] += ny; acc[2] += nz
            }
        }
        // How deep the colour goes at each vertex: [depth], but under half the wall's thickness
        // there, so it never comes through on the other side of a thin wall.
        val depthAt = HashMap<Long, Float>()
        fun depthOf(f: Int, k: Int, nx: Double, ny: Double, nz: Double): Float = depthAt.getOrPut(keys[f * 3 + k]) {
            if (solid == null) depth else {
                val b = f * 9 + k * 3
                val wall = solid.along(t[b], t[b + 1], t[b + 2], -nx.toFloat(), -ny.toFloat(), -nz.toFloat(), depth * 2.5f)
                if (wall == null) depth else (wall * 0.45f).coerceIn(MIN_DEPTH, depth)
            }
        }
        fun inner(f: Int, k: Int): FloatArray {
            val b = f * 9 + k * 3
            val nn = normals[keys[f * 3 + k]]!!
            val l = sqrt(nn[0] * nn[0] + nn[1] * nn[1] + nn[2] * nn[2]).takeIf { it > 1e-12 } ?: 1.0
            val d = depthOf(f, k, nn[0] / l, nn[1] / l, nn[2] / l)
            return floatArrayOf(
                (t[b] - d * nn[0] / l).toFloat(), (t[b + 1] - d * nn[1] / l).toFloat(), (t[b + 2] - d * nn[2] / l).toFloat(),
            )
        }
        // Edges used both ways inside the patch aren't on its border.
        val edges = HashMap<Long, Int>()
        fun edgeKey(a: Long, b: Long) = a * 1000003L + b
        for (f in 0 until count) for (k in 0 until 3) {
            val a = keys[f * 3 + k]; val bb = keys[f * 3 + (k + 1) % 3]
            edges.merge(edgeKey(a, bb), 1, Int::plus)
        }
        val out = FloatArrayList()
        fun put(p: FloatArray) { out.add(p[0]); out.add(p[1]); out.add(p[2]) }
        for (f in 0 until count) {
            val b = f * 9
            val top = Array(3) { k -> floatArrayOf(t[b + k * 3], t[b + k * 3 + 1], t[b + k * 3 + 2]) }
            val bot = Array(3) { k -> inner(f, k) }
            // Top as painted, bottom turned over.
            put(top[0]); put(top[1]); put(top[2])
            put(bot[2]); put(bot[1]); put(bot[0])
            for (k in 0 until 3) {
                val k2 = (k + 1) % 3
                if (edges.containsKey(edgeKey(keys[f * 3 + k2], keys[f * 3 + k]))) continue
                // Wall on the patch's border, facing out of it.
                put(top[k]); put(bot[k]); put(bot[k2])
                put(top[k]); put(bot[k2]); put(top[k2])
            }
        }
        return out.toArray()
    }

    /**
     * Wall thickness of a solid mesh: how far a ray from a point on its surface travels inside
     * before it comes out the other side. Triangles go in a grid of [cell] mm boxes; only
     * short rays are cast, so only a few boxes are looked at.
     */
    class Thickness(private val tris: FloatArray, private val cell: Float = 2f) {
        private val grid = HashMap<Long, IntArrayList>()
        private val big = IntArrayList()

        private fun key(ix: Int, iy: Int, iz: Int): Long =
            ((ix.toLong() and 0x1FFFFF) shl 42) or ((iy.toLong() and 0x1FFFFF) shl 21) or (iz.toLong() and 0x1FFFFF)

        init {
            for (t in 0 until tris.size / 9) {
                val b = t * 9
                var x0 = tris[b]; var x1 = x0; var y0 = tris[b + 1]; var y1 = y0; var z0 = tris[b + 2]; var z1 = z0
                for (v in 1 until 3) {
                    val x = tris[b + v * 3]; val y = tris[b + v * 3 + 1]; val z = tris[b + v * 3 + 2]
                    if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; if (z < z0) z0 = z; if (z > z1) z1 = z
                }
                val ax = (x0 / cell).toInt() - (if (x0 < 0) 1 else 0)
                val bx = (x1 / cell).toInt(); val ay = (y0 / cell).toInt() - (if (y0 < 0) 1 else 0); val by = (y1 / cell).toInt()
                val az = (z0 / cell).toInt() - (if (z0 < 0) 1 else 0); val bz = (z1 / cell).toInt()
                val cells = (bx - ax + 1).toLong() * (by - ay + 1) * (bz - az + 1)
                if (cells > 512) { big.add(t); continue }
                for (ix in ax..bx) for (iy in ay..by) for (iz in az..bz) grid.getOrPut(key(ix, iy, iz)) { IntArrayList() }.add(t)
            }
        }

        /** Distance along unit direction (dx, dy, dz) from (px, py, pz) to the next surface, up to [max] mm, or null. */
        fun along(px: Float, py: Float, pz: Float, dx: Float, dy: Float, dz: Float, max: Float): Float? {
            val seen = HashSet<Int>()
            var best = Float.MAX_VALUE
            fun test(t: Int) {
                if (!seen.add(t)) return
                hit(t, px, py, pz, dx, dy, dz)?.let { if (it > 0.02f && it < best) best = it }
            }
            for (i in 0 until big.size) test(big[i])
            // Boxes along the ray (stepping half a box at a time).
            val steps = (max / (cell / 2)).toInt() + 1
            for (sIdx in 0..steps) {
                val d = sIdx * cell / 2
                if (d > best) break
                val x = px + dx * d; val y = py + dy * d; val z = pz + dz * d
                val ix = (x / cell).toInt() - (if (x < 0) 1 else 0); val iy = (y / cell).toInt() - (if (y < 0) 1 else 0); val iz = (z / cell).toInt() - (if (z < 0) 1 else 0)
                for (ox in -1..1) for (oy in -1..1) for (oz in -1..1) grid[key(ix + ox, iy + oy, iz + oz)]?.let { l -> for (i in 0 until l.size) test(l[i]) }
            }
            return best.takeIf { it <= max }
        }

        /** Möller–Trumbore: distance to triangle [t] along the ray, or null. */
        private fun hit(t: Int, px: Float, py: Float, pz: Float, dx: Float, dy: Float, dz: Float): Float? {
            val b = t * 9
            val e1x = tris[b + 3] - tris[b]; val e1y = tris[b + 4] - tris[b + 1]; val e1z = tris[b + 5] - tris[b + 2]
            val e2x = tris[b + 6] - tris[b]; val e2y = tris[b + 7] - tris[b + 1]; val e2z = tris[b + 8] - tris[b + 2]
            val hx = dy * e2z - dz * e2y; val hy = dz * e2x - dx * e2z; val hz = dx * e2y - dy * e2x
            val a = e1x * hx + e1y * hy + e1z * hz
            if (kotlin.math.abs(a) < 1e-9f) return null
            val f = 1f / a
            val sx = px - tris[b]; val sy = py - tris[b + 1]; val sz = pz - tris[b + 2]
            val u = f * (sx * hx + sy * hy + sz * hz)
            if (u < 0f || u > 1f) return null
            val qx = sy * e1z - sz * e1y; val qy = sz * e1x - sx * e1z; val qz = sx * e1y - sy * e1x
            val v = f * (dx * qx + dy * qy + dz * qz)
            if (v < 0f || u + v > 1f) return null
            return f * (e2x * qx + e2y * qy + e2z * qz)
        }
    }

    /** Growable int list (no boxing). */
    class IntArrayList {
        private var data = IntArray(4)
        var size = 0; private set
        fun add(v: Int) { if (size == data.size) data = data.copyOf(size * 2); data[size++] = v }
        operator fun get(i: Int) = data[i]
    }
}
