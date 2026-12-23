package dev.vantara.replicatorops.slicer

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Checks the Cura pipeline the app runs on the phone. Needs CI's build outputs:
 *  - CURA_SETTINGS: settings.json from compile_defs.py (the app asset)
 *  - CURA_ENGINE:   a CuraEngine built for this machine (for the slicing test)
 * Writes build/cura-check/ for CI to compare against Cura's own Python formulas.
 */
class CuraSlicingTest {
    private val settingsFile = System.getenv("CURA_SETTINGS")?.let(::File)
    private val engine = System.getenv("CURA_ENGINE")?.let(::File)
    private val out = File("build/cura-check").apply { mkdirs() }

    private val variants = mapOf(
        "defaults" to SliceSettings(),
        "tree" to SliceSettings(supports = true, treeSupports = true, brim = 5.0, layerHeight = 0.24, walls = 3, infill = 20, xyOffset = 0.1),
        "ironing" to SliceSettings(ironing = true, infillPattern = "gyroid", seam = "back", infill = 0, topLayers = 4, fuzzySkin = true, adaptiveLayers = true),
        "solid" to SliceSettings(infill = 100, fan = 0, zHop = 0.0, retraction = 0.0, layerHeight = 0.12, firstLayerHeight = 0.16,
            supports = true, treeSupports = false, supportAngle = 45, infillPattern = "lightning"),
    )

    private fun table(): CuraSettings {
        assumeTrue("CURA_SETTINGS not set", settingsFile?.exists() == true)
        return CuraSettings.load(settingsFile!!.readText())
    }

    private fun js(v: Any?): JsonElement = when (v) {
        null -> JsonNull
        is Boolean -> JsonPrimitive(v)
        is Number -> JsonPrimitive(v)
        is String -> JsonPrimitive(v)
        is List<*> -> JsonArray(v.map { js(it) })
        else -> JsonPrimitive(v.toString())
    }

    @Test fun resolvesEverySetting() {
        val t = table()
        for ((name, s) in variants) {
            val over = s.curaOverrides()
            val values = t.resolve(over)
            assertEquals(t.keys.size, values.size)
            File(out, "$name.overrides.json").writeText(JsonObject(over.mapValues { js(it.value) }).toString())
            File(out, "$name.kotlin.json").writeText(JsonObject(values.mapValues { js(it.value) }).toString())
            // Formulas that matter for this screen's settings.
            assertEquals(s.layerHeight, values["layer_height"] as Double, 1e-9)
            assertEquals(s.walls.toLong(), values["wall_line_count"])
            assertTrue((values["infill_line_distance"] as Double) >= 0.0)
            if (s.infill in 1..99) assertTrue((values["infill_line_distance"] as Double) > 0.0)
        }
    }

    /** Slices like the phone: one STL per part, filaments mapped to CuraEngine extruders. */
    private fun slice(tag: String, s: SliceSettings, plate: Plate): Pair<CuraGcode.Info, String> {
        val t = table()
        val tools = plate.usedFilaments.ifEmpty { listOf(0) }
        val extruderOf = tools.withIndex().associate { (e, tl) -> tl to e }
        val json = File(out, "$tag.engine.json").apply { writeText(CuraSettings.toEngineJson(t.resolve(s.curaOverrides(tools.size)), t).toString()) }
        val parts = ArrayList<Pair<File, Int>>()
        val painted = HashSet<File>()
        for (o in plate.objects) for (part in o.parts) {
            val stl = File(out, "$tag-${parts.size}.stl").apply { outputStream().use { Stl.writeBinary(CuraGcode.toCura(o.world(part), 270f, 270f), it) } }
            parts += stl to (extruderOf[part.filament] ?: 0)
            if (part.painted) painted += stl
        }
        val raw = File(out, "$tag.raw.gcode")
        val proc = ProcessBuilder(CuraGcode.engineArgs(engine!!.path, json, tools.size, parts, raw, painted)).redirectErrorStream(true).start()
        val log = CuraGcode.EngineLog()
        proc.inputStream.bufferedReader().useLines { lines -> lines.forEach { l -> log.add(l) } }
        val exit = proc.waitFor()
        assertEquals("$tag: ${log.lastError}", 0, exit)
        val gcode = File(out, "$tag.gcode")
        val info = CuraGcode.finish(raw, gcode, log.header, listOf(96 to "QUJD"), CuraGcode.ToolChange(tools = tools, temp = s.nozzleTemp))
        return info to gcode.readText()
    }

    private fun plate(vararg objects: Pair<FloatArray, Int>) =
        Plate(1, "", objects.mapIndexed { i, (t, f) -> Geometry.place(i + 1, "o$i", listOf(t to f)) }, null)

    @Test fun slicesWithCuraEngine() {
        table()
        assumeTrue("CURA_ENGINE not set", engine?.canExecute() == true)
        val models = mapOf("cube" to plate(box(listOf(floatArrayOf(125f, 125f, 0f, 145f, 145f, 20f))) to 0),
            "overhang" to plate(box(listOf(floatArrayOf(130f, 130f, 0f, 140f, 140f, 30f), floatArrayOf(105f, 130f, 30f, 165f, 140f, 36f))) to 0))
        for ((vName, s) in variants) for ((mName, pl) in models) {
            val tag = "$vName-$mName"
            val (info, text) = slice(tag, s, pl)
            println("$tag: layers=${info.layers} seconds=${info.seconds} filament=${info.filamentMm} bytes=${text.length}")
            assertTrue(tag, info.layers > 10)
            assertTrue(tag, (info.seconds ?: 0.0) > 0)
            assertTrue(tag, (info.filamentMm ?: 0.0) > 0)
            assertTrue(tag, text.startsWith(";FLAVOR:Marlin"))
            assertTrue(tag, text.contains(";Generated with Cura_SteamEngine"))
            assertTrue(tag, text.contains("; thumbnail begin 96x96 4"))
            assertTrue(tag, text.contains("PRINT_START BED=60 HOTEND=220"))
            assertTrue(tag, text.contains("SET_PRINT_STATS_INFO TOTAL_LAYER=${info.layers}"))
            assertTrue(tag, text.contains("SET_PRINT_STATS_INFO CURRENT_LAYER=1\n"))
            assertTrue(tag, !text.contains("{layers}") && !text.contains(";TIME:6666") && !text.contains("ROPS_"))
            assertTrue(tag, text.contains("\nT0\n") && !text.contains("CUT_FILAMENT"))
            assertTrue(tag, text.contains("UNLOAD_FILAMENT T=0"))
            assertTrue(tag, text.contains("M83"))
            Regex("G[01] .*X([-\\d.]+) Y([-\\d.]+)").findAll(text).forEach { m ->
                val x = m.groupValues[1].toDouble(); val y = m.groupValues[2].toDouble()
                assertTrue("$tag: $x,$y", x in -1.0..271.0 && y in -1.0..271.0)
            }
        }
    }

    /** Two objects on filaments 1 and 3: QIDI Box changes between T0 and T2, nothing else. */
    @Test fun multiColourUsesTheBox() {
        table()
        assumeTrue("CURA_ENGINE not set", engine?.canExecute() == true)
        val pl = plate(box(listOf(floatArrayOf(100f, 120f, 0f, 120f, 140f, 6f))) to 0, box(listOf(floatArrayOf(150f, 120f, 0f, 170f, 140f, 6f))) to 2)
        val (info, text) = slice("multi", SliceSettings(), pl)
        val changes = Regex("CUT_FILAMENT T=(\\d)").findAll(text).map { it.groupValues[1] }.toList()
        println("multi: layers=${info.layers} changes=${changes.size} seconds=${info.seconds}")
        assertTrue(changes.toString(), changes.size >= info.layers - 1)
        assertTrue(text.contains("UNLOAD_T0\nT2\n") && text.contains("UNLOAD_T2\nT0\n"))
        assertTrue(!Regex("^T1\\b", RegexOption.MULTILINE).containsMatchIn(text))
        assertTrue(!Regex("^M10[49] .*T\\d", RegexOption.MULTILINE).containsMatchIn(text))
        assertTrue(!text.contains("ROPS_"))
        // After every change the nozzle comes back down to the layer before printing.
        assertTrue(text.contains("TOOL_CHANGE_END"))
    }

    @Test fun paintDecodesLikePrusaSlicer() {
        val t = floatArrayOf(0f, 0f, 0f, 10f, 0f, 0f, 0f, 10f, 0f)
        // One hex digit: a whole triangle in filament 1 ("4") or 2 ("8"); "0C" is filament 3.
        assertEquals(setOf(1), Paint.decode("4", t).keys)
        assertEquals(setOf(2), Paint.decode("8", t).keys)
        assertEquals(setOf(3), Paint.decode("0C", t).keys)
        assertTrue(Paint.decode("0", t).isEmpty())
        // Split in two across v1-v2 (read from the end: split, then child 1, then child 0).
        val two = Paint.decode("481", t)
        val a = two[1]!!.toArray(); val b = two[2]!!.toArray()
        assertEquals(listOf(0f, 0f, 0f, 10f, 0f, 0f, 5f, 5f, 0f), a.toList())
        assertEquals(listOf(5f, 5f, 0f, 0f, 10f, 0f, 0f, 0f, 0f), b.toList())
        // Rubbish is ignored rather than crashing.
        assertTrue(Paint.decode("3", t).isEmpty())
    }

    @Test fun paintShellIsClosed() {
        val cube = box(listOf(floatArrayOf(0f, 0f, 0f, 20f, 20f, 20f)))
        val top = (0 until cube.size / 9).filter { f -> (0 until 3).all { k -> cube[f * 9 + k * 3 + 2] == 20f } }
            .flatMap { f -> cube.copyOfRange(f * 9, f * 9 + 9).toList() }.toFloatArray()
        val shell = Paint.shell(top)
        // Every edge is used once each way.
        val edges = HashMap<String, Int>()
        for (f in 0 until shell.size / 9) for (k in 0 until 3) {
            fun p(i: Int) = "%.3f,%.3f,%.3f".format(shell[f * 9 + i * 3], shell[f * 9 + i * 3 + 1], shell[f * 9 + i * 3 + 2])
            val e = p(k) + ">" + p((k + 1) % 3)
            edges.merge(e, 1, Int::plus)
        }
        for ((e, n) in edges) {
            val (x, y) = e.split(">")
            assertEquals(e, n, edges["$y>$x"] ?: 0)
        }
        val zs = (2 until shell.size step 3).map { shell[it] }
        assertEquals(19f, zs.min(), 0.001f)
        assertEquals(20f, zs.max(), 0.001f)
    }

    @Test fun paintStaysInsideThinWalls() {
        // A 0.8 mm plate painted on top: the colour goes under half-way, not through to the bottom.
        val plate = box(listOf(floatArrayOf(0f, 0f, 0f, 20f, 20f, 0.8f)))
        val top = (0 until plate.size / 9).filter { f -> (0 until 3).all { k -> plate[f * 9 + k * 3 + 2] == 0.8f } }
            .flatMap { f -> plate.copyOfRange(f * 9, f * 9 + 9).toList() }.toFloatArray()
        val shell = Paint.shell(top, solid = Paint.Thickness(plate))
        val low = (2 until shell.size step 3).minOf { shell[it] }
        assertTrue("$low", low > 0.4f && low < 0.5f)
    }

    @Test fun paintedTopPrintsInItsOwnFilament() {
        table()
        assumeTrue("CURA_ENGINE not set", engine?.canExecute() == true)
        val cube = box(listOf(floatArrayOf(125f, 125f, 0f, 145f, 145f, 10f)))
        val top = (0 until cube.size / 9).filter { f -> (0 until 3).all { k -> cube[f * 9 + k * 3 + 2] == 10f } }
            .flatMap { f -> cube.copyOfRange(f * 9, f * 9 + 9).toList() }.toFloatArray()
        val o = Geometry.placeParts(1, "cube", listOf(Part(cube, 0), Part(Paint.shell(top), 1, painted = true)))
        val (info, text) = slice("painted", SliceSettings(), Plate(1, "", listOf(o), null))
        val changes = Regex("CUT_FILAMENT T=(\\d)").findAll(text).count()
        println("painted: layers=${info.layers} changes=$changes")
        // The top millimetre is the painted filament: one change up, nothing changing back below it.
        assertTrue(text, text.contains("UNLOAD_T0\nT1\n"))
        val firstChange = text.indexOf("UNLOAD_T0\nT1\n")
        val layerAt = Regex(";LAYER:(\\d+)").findAll(text.substring(0, firstChange)).last().groupValues[1].toInt()
        assertTrue("first change at layer $layerAt of ${info.layers}", layerAt >= info.layers - 7)
    }

    @Test fun readsPaintedColoursFromA3mf() {
        val cube = box(listOf(floatArrayOf(0f, 0f, 0f, 20f, 20f, 20f)))
        val f = File(out, "painted.3mf")
        java.util.zip.ZipOutputStream(f.outputStream()).use { z ->
            val sb = StringBuilder("<?xml version=\"1.0\"?><model unit=\"millimeter\" xmlns=\"http://schemas.microsoft.com/3dmanufacturing/core/2015/02\"><resources><object id=\"1\" type=\"model\"><mesh><vertices>")
            for (i in 0 until cube.size / 3) sb.append("<vertex x=\"${cube[i * 3]}\" y=\"${cube[i * 3 + 1]}\" z=\"${cube[i * 3 + 2]}\"/>")
            sb.append("</vertices><triangles>")
            for (t in 0 until cube.size / 9) {
                val isTop = (0 until 3).all { k -> cube[t * 9 + k * 3 + 2] == 20f }
                sb.append("<triangle v1=\"${t * 3}\" v2=\"${t * 3 + 1}\" v3=\"${t * 3 + 2}\"" + (if (isTop) " paint_color=\"8\"" else "") + "/>")
            }
            sb.append("</triangles></mesh></object></resources><build><item objectid=\"1\"/></build></model>")
            z.putNextEntry(java.util.zip.ZipEntry("3D/3dmodel.model")); z.write(sb.toString().toByteArray()); z.closeEntry()
        }
        val m = ModelReader.read(f)
        val o = m.plates[0].objects[0]
        assertEquals(2, o.parts.size)
        assertTrue(o.parts[1].painted)
        assertEquals(1, o.parts[1].filament)
        assertEquals(listOf(0, 1), m.plates[0].usedFilaments)
        assertEquals(20f, o.height, 0.01f)
    }

    @Test fun arrangeKeepsEverythingOnTheBed() {
        val o = Geometry.place(1, "bar", listOf(box(listOf(floatArrayOf(0f, 0f, 0f, 60f, 20f, 10f))) to 0))
        var objs = listOf(o)
        repeat(11) { objs = objs + (Arrange.findRoom(objs, o.copy(id = objs.size + 1)) ?: return@repeat) }
        val arranged = Arrange.auto(objs)
        val p = Plate(1, "", arranged, null)
        assertTrue(p.fits())
        assertTrue(arranged.size >= 10)
        val turned = Arrange.keepOnBed(o.copy(x = 2f, y = 2f, rotation = 45f))
        assertTrue(Plate(1, "", listOf(turned), null).fits())
    }

    @Test fun fillPlateAndStretch() {
        val o = Geometry.place(1, "cube", listOf(box(listOf(floatArrayOf(0f, 0f, 0f, 20f, 20f, 20f))) to 0))
        // 20 mm cubes with a 6 mm gap: 10 per row and 10 rows on a 270 mm bed.
        val full = Arrange.fill(listOf(o), o)
        assertTrue("${full.size}", full.size in 90..110)
        assertTrue(Plate(1, "", full, null).fits())
        assertEquals(full.size, full.map { it.id }.distinct().size)
        val five = Arrange.fill(listOf(o), o, 5)
        assertEquals(5, five.size)
        // Too many asked for: only what fits.
        assertEquals(full.size, Arrange.fill(listOf(o), o, 500).size)
        // Stretch along the height only.
        val tall = o.copy(sz = 2f)
        assertEquals(40f, tall.height, 0.01f)
        assertEquals(20f, tall.size.first, 0.01f)
        val wide = o.copy(sx = 1.5f, scale = 2f)
        assertEquals(60f, wide.size.first, 0.01f)
        assertEquals(40f, wide.size.second, 0.01f)
        val b = wide.bounds()
        assertEquals(60f, b[2] - b[0], 0.01f)
    }

    @Test fun autoOrientLaysPlatesFlatAndCapsDown() {
        // A 100 × 3 × 80 mm lid standing on its edge should be laid flat.
        val lid = box(listOf(floatArrayOf(0f, 0f, 0f, 100f, 3f, 80f)))
        val d = Orient.best(lid)
        assertTrue(d.joinToString(), kotlin.math.abs(d[1]) > 0.99)
        val flat = Orient.layOn(lid, d)
        val zs = (2 until flat.size step 3).map { flat[it] }
        assertEquals(0f, zs.min(), 0.001f)
        assertEquals(3f, zs.max(), 0.01f)
        // A mushroom (thin stem, wide cap on top) should be flipped onto its cap.
        val mush = box(listOf(floatArrayOf(0f, 0f, 0f, 10f, 10f, 30f), floatArrayOf(-20f, -20f, 30f, 30f, 30f, 35f)))
        val m = Orient.best(mush)
        assertTrue(m.joinToString(), m[2] > 0.99)
        // Already the best way up: nothing to do.
        val brick = box(listOf(floatArrayOf(0f, 0f, 0f, 60f, 40f, 10f)))
        assertTrue(Orient.alreadyDown(Orient.best(brick)))
        // Lay on a chosen face: the 60 × 10 side.
        val side = Orient.layOn(brick, doubleArrayOf(0.0, -1.0, 0.0))
        assertEquals(40f, (2 until side.size step 3).maxOf { side[it] }, 0.01f)
    }

    private fun box(boxes: List<FloatArray>): FloatArray {
        val tri = ArrayList<Float>()
        for ((x0, y0, z0, x1, y1, z1) in boxes.map { listOf(it[0], it[1], it[2], it[3], it[4], it[5]) }) {
            val p = arrayOf(floatArrayOf(x0, y0, z0), floatArrayOf(x1, y0, z0), floatArrayOf(x1, y1, z0), floatArrayOf(x0, y1, z0),
                floatArrayOf(x0, y0, z1), floatArrayOf(x1, y0, z1), floatArrayOf(x1, y1, z1), floatArrayOf(x0, y1, z1))
            fun quad(a: Int, b: Int, c: Int, d: Int) = listOf(a, b, c, a, c, d).forEach { i -> p[i].forEach { tri += it } }
            quad(0, 3, 2, 1); quad(4, 5, 6, 7); quad(0, 1, 5, 4); quad(1, 2, 6, 5); quad(2, 3, 7, 6); quad(3, 0, 4, 7)
        }
        return tri.toFloatArray()
    }

    private operator fun <T> List<T>.component6() = this[5]
}
