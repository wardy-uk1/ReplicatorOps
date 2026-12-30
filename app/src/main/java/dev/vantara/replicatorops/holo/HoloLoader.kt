package dev.vantara.replicatorops.holo

import dev.vantara.replicatorops.slicer.GcodeLayers
import dev.vantara.replicatorops.slicer.ModelFile
import dev.vantara.replicatorops.slicer.ModelReader
import dev.vantara.replicatorops.slicer.Stl
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/**
 * Opens models for the Holo Viewer: STL, 3MF (with its colours, parts and painting), OBJ
 * (with its .mtl or vertex colours, also inside a .zip), G-code and .gcode.3mf (the print's
 * path in its filament colours). STEP and IGES go through [CadBridge].
 */
object HoloLoader {

    enum class Kind { STL, THREE_MF, OBJ, GCODE, CAD, UNKNOWN }

    fun kindOf(name: String): Kind {
        val n = name.lowercase()
        return when {
            n.endsWith(".gcode.3mf") || n.endsWith(".gcode") || n.endsWith(".gco") || n.endsWith(".g") -> Kind.GCODE
            n.endsWith(".stl") -> Kind.STL
            n.endsWith(".3mf") -> Kind.THREE_MF
            n.endsWith(".obj") || n.endsWith(".zip") -> Kind.OBJ
            n.endsWith(".step") || n.endsWith(".stp") || n.endsWith(".iges") || n.endsWith(".igs") -> Kind.CAD
            else -> Kind.UNKNOWN
        }
    }

    /** Everything but STEP/IGES (those need [CadBridge]). [toolColours] colours a G-code's filaments if known. */
    fun load(file: File, name: String, toolColours: List<Long?> = emptyList()): HoloModel = when (kindOf(name)) {
        Kind.STL -> {
            val tris = Stl.read(file.inputStream().buffered())
            onBed(HoloModel(name, file, listOf(HoloPart(name.substringBeforeLast('.'), tris, null)), modelFile = ModelReader.read(file, name)))
        }
        Kind.THREE_MF -> fromModelFile(file, name, ModelReader.read(file, name), 0)
        Kind.OBJ -> onBed(readObjFile(file, name))
        Kind.GCODE -> {
            val layers = file.inputStream().use { GcodeLayers.read(it) }
            val colours = toolColours.ifEmpty { gcodeColours(file) }
            HoloModel(name, file, emptyList(), toolpath = Toolpath(layers, colours))
        }
        Kind.CAD -> throw IllegalArgumentException("STEP and IGES open through the CAD reader")
        Kind.UNKNOWN -> throw IllegalArgumentException("The Holo Viewer opens STL, 3MF, OBJ, STEP, IGES and G-code files")
    }

    /** One plate of a 3MF (or the STL), each part in its filament's colour. */
    fun fromModelFile(file: File, name: String, model: ModelFile, plate: Int): HoloModel {
        val p = model.plates.getOrElse(plate) { model.plates.first() }
        val parts = ArrayList<HoloPart>()
        for (o in p.objects) for (part in o.parts) {
            val label = if (o.parts.size == 1) o.name else "${o.name} · ${part.name ?: "part"}"
            parts += HoloPart(label, o.world(part), p.filaments.getOrNull(part.filament)?.color, painted = part.painted)
        }
        return HoloModel(name, file, parts, model.plates.mapIndexed { i, pl -> pl.name.ifBlank { "Plate ${pl.number.takeIf { it > 0 } ?: (i + 1)}" } },
            plate.coerceIn(0, model.plates.size - 1), modelFile = model)
    }

    /** Moves the model onto the middle of the Q2C bed, lowest point at z = 0. */
    fun onBed(m: HoloModel): HoloModel {
        var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var y1 = -Float.MAX_VALUE; var z0 = Float.MAX_VALUE
        for (p in m.parts) {
            val t = p.tris
            var i = 0
            while (i < t.size) {
                if (t[i] < x0) x0 = t[i]; if (t[i] > x1) x1 = t[i]
                if (t[i + 1] < y0) y0 = t[i + 1]; if (t[i + 1] > y1) y1 = t[i + 1]
                if (t[i + 2] < z0) z0 = t[i + 2]
                i += 3
            }
        }
        if (x0 > x1) return m
        val dx = 135f - (x0 + x1) / 2; val dy = 135f - (y0 + y1) / 2; val dz = -z0
        val moved = m.parts.map { p ->
            val t = p.tris
            val o = FloatArray(t.size)
            var i = 0
            while (i < t.size) { o[i] = t[i] + dx; o[i + 1] = t[i + 1] + dy; o[i + 2] = t[i + 2] + dz; i += 3 }
            HoloPart(p.name, o, p.color, p.painted, p.tint)
        }
        return HoloModel(m.name, m.file, moved, m.plateNames, m.plate, m.toolpath, m.modelFile)
    }

    // ---- OBJ ----------------------------------------------------------------------

    private fun readObjFile(file: File, name: String): HoloModel {
        if (name.lowercase().endsWith(".zip")) {
            ZipFile(file).use { zip ->
                val entries = zip.entries().asSequence().toList()
                val objEntry = entries.firstOrNull { it.name.lowercase().endsWith(".obj") }
                    ?: throw IllegalArgumentException("No .obj inside this zip")
                val mtls = entries.filter { it.name.lowercase().endsWith(".mtl") }
                    .associate { it.name.substringAfterLast('/') to zip.getInputStream(it).use { s -> s.readBytes().toString(Charsets.UTF_8) } }
                return zip.getInputStream(objEntry).use { readObj(it, name, file) { lib -> mtls[lib.substringAfterLast('/')] ?: mtls.values.firstOrNull() } }
            }
        }
        // A loose .obj: its .mtl isn't reachable, so materials get colours of their own.
        return file.inputStream().use { readObj(it, name, file) { null } }
    }

    /** Distinct colours for materials whose .mtl we haven't got. */
    private val PALETTE = longArrayOf(0xFFFFCC66, 0xFF5B9BD5, 0xFFE06666, 0xFF93C47D, 0xFFB4A7D6, 0xFFF6B26B, 0xFF76D7EA, 0xFFD5A6BD)

    fun readObj(input: InputStream, name: String, file: File, mtl: (String) -> String?): HoloModel {
        val verts = FloatList()
        val vcol = IntList()
        var hasVcol = false
        val materials = HashMap<String, Long>()
        val groups = LinkedHashMap<String, Pair<FloatList, IntList?>>()
        var current = "Model"
        fun group(): Pair<FloatList, IntList?> = groups.getOrPut(current) { FloatList() to null }
        input.bufferedReader().forEachLine { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line[0] == '#') return@forEachLine
            val w = line.split(Regex("\\s+"))
            when (w[0]) {
                "v" -> {
                    verts.add(w[1].toFloat()); verts.add(w[2].toFloat()); verts.add(w[3].toFloat())
                    if (w.size >= 7) {
                        hasVcol = true
                        fun c(s: String) = (s.toFloat().let { if (it > 1f) it / 255f else it } * 255).toInt().coerceIn(0, 255)
                        vcol.add((0xFF shl 24) or (c(w[4]) shl 16) or (c(w[5]) shl 8) or c(w[6]))
                    } else vcol.add(0xFFFFCC66.toInt())
                }
                "mtllib" -> mtl(line.substringAfter("mtllib").trim())?.let { parseMtl(it, materials) }
                "usemtl" -> current = line.substringAfter("usemtl").trim().ifEmpty { "Model" }
                "f" -> {
                    val n = verts.size / 3
                    val idx = w.drop(1).map { tok ->
                        val i = tok.substringBefore('/').toInt()
                        if (i < 0) n + i else i - 1
                    }
                    val g = group()
                    val tint = if (hasVcol) (g.second ?: IntList().also { groups[current] = g.first to it }) else null
                    val vd = verts.data
                    for (k in 1 until idx.size - 1) {
                        for (v in intArrayOf(idx[0], idx[k], idx[k + 1])) {
                            g.first.add(vd[v * 3]); g.first.add(vd[v * 3 + 1]); g.first.add(vd[v * 3 + 2])
                        }
                        if (tint != null) {
                            // Face colour: the average of its corners.
                            val cd = vcol.data
                            val cs = intArrayOf(cd[idx[0]], cd[idx[k]], cd[idx[k + 1]])
                            val r = cs.sumOf { (it shr 16) and 0xFF } / 3; val gg = cs.sumOf { (it shr 8) and 0xFF } / 3; val b = cs.sumOf { it and 0xFF } / 3
                            tint.add((0xFF shl 24) or (r shl 16) or (gg shl 8) or b)
                        }
                    }
                }
            }
        }
        var pi = 0
        val parts = groups.entries.filter { it.value.first.size > 0 }.map { (mat, g) ->
            val t = g.first.toArray()
            val colour = materials[mat] ?: if (groups.size > 1) PALETTE[pi % PALETTE.size] else null
            pi++
            HoloPart(if (mat == "Model") name.substringBeforeLast('.') else mat, t, colour, tint = g.second?.toArray())
        }
        if (parts.isEmpty()) throw IllegalArgumentException("No faces in this OBJ")
        return HoloModel(name, file, parts)
    }

    private fun parseMtl(text: String, out: MutableMap<String, Long>) {
        var name: String? = null
        for (raw in text.lines()) {
            val w = raw.trim().split(Regex("\\s+"))
            when (w.getOrNull(0)) {
                "newmtl" -> name = raw.trim().substringAfter("newmtl").trim()
                "Kd" -> name?.let { n ->
                    val c = w.drop(1).take(3).map { (it.toFloatOrNull() ?: 0.8f).coerceIn(0f, 1f) }
                    if (c.size == 3) out[n] = 0xFF000000L or ((c[0] * 255).toLong() shl 16) or ((c[1] * 255).toLong() shl 8) or (c[2] * 255).toLong()
                }
            }
        }
    }

    // ---- G-code colours ---------------------------------------------------------------

    /**
     * Filament colours from a sliced file: a .gcode.3mf's slice_info, or the
     * "; filament_colour =" / "; extruder_colour =" line QIDI Studio, Orca and Bambu write
     * near the end of their G-code.
     */
    fun gcodeColours(file: File): List<Long?> = runCatching<List<Long?>> {
        val head = file.inputStream().use { readUpTo(it, 2) }
        if (head.size == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()) {
            ZipFile(file).use { zip ->
                val info = zip.getEntry("Metadata/slice_info.config")?.let { zip.getInputStream(it).use { s -> s.readBytes().toString(Charsets.UTF_8) } }
                if (info != null) {
                    val byId = Regex("<filament id=\"(\\d+)\"[^>]*color=\"(#[0-9A-Fa-f]{6})").findAll(info)
                        .associate { it.groupValues[1].toInt() to hex(it.groupValues[2]) }
                    if (byId.isNotEmpty()) return (1..byId.keys.max()).map<Int, Long?> { byId[it] }
                }
                val proj = zip.getEntry("Metadata/project_settings.config")?.let { zip.getInputStream(it).use { s -> s.readBytes().toString(Charsets.UTF_8) } }
                proj?.let { p -> Regex("\"filament_colour\"\\s*:\\s*\\[([^]]*)]").find(p)?.groupValues?.get(1) }
                    ?.let { list -> return Regex("#[0-9A-Fa-f]{6}").findAll(list).map { hex(it.value) }.toList() }
            }
            return emptyList()
        }
        // The settings block is at the end of the file (and Prusa/Cura put some at the top).
        val len = file.length()
        val tail = java.io.RandomAccessFile(file, "r").use { f ->
            val n = minOf(len, 256 * 1024L).toInt()
            f.seek(len - n); ByteArray(n).also { f.readFully(it) }
        }.toString(Charsets.ISO_8859_1)
        val headText = file.inputStream().use { readUpTo(it, 64 * 1024) }.toString(Charsets.ISO_8859_1)
        for (text in listOf(tail, headText)) for (key in listOf("filament_colour", "extruder_colour")) {
            Regex("^; $key = (.*)$", RegexOption.MULTILINE).find(text)?.groupValues?.get(1)?.let { line ->
                val cs = Regex("#[0-9A-Fa-f]{6}").findAll(line).map { hex(it.value) }.toList()
                if (cs.isNotEmpty()) return cs
            }
        }
        emptyList<Long?>()
    }.getOrDefault(emptyList())

    private fun readUpTo(input: InputStream, n: Int): ByteArray {
        val buf = ByteArray(n); var got = 0
        while (got < n) { val r = input.read(buf, got, n - got); if (r < 0) break; got += r }
        return buf.copyOf(got)
    }

    private fun hex(s: String): Long = 0xFF000000L or s.removePrefix("#").take(6).toLong(16)

    /** Growable lists without boxing. */
    class FloatList { var data = FloatArray(1024); var size = 0
        fun add(v: Float) { if (size == data.size) data = data.copyOf(size * 2); data[size++] = v }
        fun toArray() = data.copyOf(size) }
    class IntList { var data = IntArray(256); var size = 0
        fun add(v: Int) { if (size == data.size) data = data.copyOf(size * 2); data[size++] = v }
        fun toArray() = data.copyOf(size) }
}
