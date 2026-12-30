package dev.vantara.replicatorops.holo

import dev.vantara.replicatorops.slicer.Filament
import dev.vantara.replicatorops.slicer.GcodeLayers
import dev.vantara.replicatorops.slicer.Geometry
import dev.vantara.replicatorops.slicer.ModelFile
import dev.vantara.replicatorops.slicer.Part
import dev.vantara.replicatorops.slicer.Plate
import java.io.File

/** One part of a model in the Holo Viewer: its triangles (mm, on the bed) and colour. */
class HoloPart(
    val name: String,
    val tris: FloatArray,
    /** ARGB, or null for the default gold. */
    val color: Long?,
    /** A colour painted on the surface (drawn over it). */
    val painted: Boolean = false,
    /** Colour of each triangle (RGB), for models coloured per face/vertex (OBJ, PLY). */
    val tint: IntArray? = null,
) {
    val triangleCount: Int get() = tris.size / 9
}

/** A sliced file's path: its layers and the colour of each filament (tool). */
class Toolpath(val layers: GcodeLayers, val colours: List<Long?>)

/** What the Holo Viewer shows. */
class HoloModel(
    val name: String,
    /** The file on the phone. */
    val file: File,
    val parts: List<HoloPart>,
    /** For 3MF: the plates, and which one this is. */
    val plateNames: List<String> = emptyList(),
    val plate: Int = 0,
    /** Set for G-code: the print's path instead of triangles. */
    val toolpath: Toolpath? = null,
    /** STL/3MF as the Slicer reads it, to send it there unchanged. */
    val modelFile: ModelFile? = null,
) {
    val isToolpath: Boolean get() = toolpath != null
    val triangleCount: Int get() = parts.sumOf { it.triangleCount }

    /** Width, depth, height (mm) of the shown parts, or of the toolpath. */
    fun size(hidden: Set<Int> = emptySet()): Triple<Float, Float, Float> {
        var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        var z0 = Float.MAX_VALUE; var z1 = -Float.MAX_VALUE
        val tp = toolpath
        if (tp != null) {
            for (l in tp.layers.layers) {
                if (l.count == 0) continue
                val a = l.lines
                var i = 0
                while (i < l.count * 4) {
                    for (j in 0 until 2) {
                        val x = a[i + j * 2]; val y = a[i + j * 2 + 1]
                        if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
                    }
                    i += 4
                }
                if (l.z < z0) z0 = l.z; if (l.z > z1) z1 = l.z
            }
            z0 = 0f
        } else {
            parts.forEachIndexed { pi, p ->
                if (pi in hidden) return@forEachIndexed
                val t = p.tris
                var i = 0
                while (i < t.size) {
                    val x = t[i]; val y = t[i + 1]; val z = t[i + 2]
                    if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; if (z < z0) z0 = z; if (z > z1) z1 = z
                    i += 3
                }
            }
        }
        if (x0 > x1) return Triple(0f, 0f, 0f)
        return Triple(x1 - x0, y1 - y0, z1 - z0)
    }

    /**
     * The model as the Slicer takes it: an STL/3MF as read from the file, otherwise the shown
     * parts as one object, each colour its own filament.
     */
    fun forSlicer(hidden: Set<Int>): ModelFile {
        modelFile?.takeIf { hidden.isEmpty() }?.let { return it }
        val shown = parts.withIndex().filter { it.index !in hidden }.map { it.value }
        val colours = shown.map { it.color }.distinct()
        val filaments = colours.map { Filament("PLA", it) }.ifEmpty { listOf(Filament("PLA", null)) }
        val slicerParts = shown.map { p -> Part(p.tris, colours.indexOf(p.color).coerceAtLeast(0), painted = p.painted, name = p.name) }
        val obj = Geometry.placeParts(1, name.substringBeforeLast('.'), slicerParts).copy(x = 135f, y = 135f)
        return ModelFile(name, listOf(Plate(1, "", listOf(obj), null, filaments)), null)
    }
}
