package dev.vantara.replicatorops.slicer

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/** Where the on-phone slicer is up to. */
sealed interface SliceState {
    data object Starting : SliceState
    data object Empty : SliceState
    data class Loading(val name: String) : SliceState
    data class Ready(val model: ModelFile, val plate: Plate) : SliceState
    data class Slicing(val model: ModelFile, val plate: Plate, val stage: String, val percent: Int) : SliceState
    data class Done(
        val model: ModelFile, val plate: Plate, val gcode: File,
        val layers: Int, val seconds: Double, val filamentMm: Double,
        /** 300 px PNG of the model, for the Files screen until the printer has read the file. */
        val thumbnail: File? = null,
        /** Filament used by each tool (T number → mm). */
        val toolMm: Map<Int, Double> = emptyMap(),
        /** 512 px PNG for the printer's screen (packed into the .gcode.3mf). */
        val picture: File? = null,
    ) : SliceState
    data class Failed(val message: String, val model: ModelFile?, val plate: Plate?) : SliceState
}

/**
 * Runs CuraEngine (bundled as libcuraengine.so, built from Ultimaker's source
 * in CI) as a separate process. The app works out every Cura setting itself ([CuraSettings]),
 * hands CuraEngine one JSON file of values plus the plate as an STL, then finishes the G-code
 * for the Q2C ([CuraGcode]). One instance lives as long as the app, so slicing carries on
 * when you change tabs.
 */
class SlicerEngine(context: Context) {
    private val app = context.applicationContext
    private val work = File(app.cacheDir, "slicer").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<SliceState>(SliceState.Empty)
    val state: StateFlow<SliceState> = _state.asStateFlow()

    private val table: CuraSettings by lazy {
        CuraSettings.load(app.assets.open("cura/settings.json").bufferedReader().use { it.readText() })
    }
    private val binary: File get() = File(app.applicationInfo.nativeLibraryDir, "libcuraengine.so")

    private var job: Job? = null
    @Volatile private var process: Process? = null

    /** Opens a model file and shows [plateIndex] (0-based) ready to slice. */
    fun open(model: ModelFile, plateIndex: Int = 0) {
        val plate = model.plates.getOrElse(plateIndex) { model.plates.first() }
        cancelRunning()
        _state.value = SliceState.Ready(model, plate)
    }

    /** Swaps the shown plate for a changed copy (turned or smoothed by the ship's computer). */
    fun replacePlate(plate: Plate) {
        val (model, _) = currentModel() ?: return
        cancelRunning()
        _state.value = SliceState.Ready(model, plate)
    }

    fun slice(settings: SliceSettings) {
        val (model, plate) = currentModel() ?: return
        cancelRunning()
        _state.value = SliceState.Slicing(model, plate, "Preparing", 0)
        job = scope.launch {
            val result = runCatching { run(model, plate, settings) }
            if (!isActive) return@launch
            result.onSuccess { _state.value = it }
                .onFailure { e -> _state.value = SliceState.Failed(e.message ?: "Slicing failed", model, plate) }
        }
    }

    private fun run(model: ModelFile, plate: Plate, settings: SliceSettings): SliceState {
        val bin = binary
        if (!bin.exists()) error("The slicing engine isn't available on this device (it needs a 64-bit ARM device).")
        work.listFiles()?.forEach { if (it.name.endsWith(".gcode") || it.name.endsWith(".png")) it.delete() }

        // Filaments the objects use. CuraEngine numbers them 0, 1, …; the file keeps the 3MF's tool numbers.
        val tools = plate.usedFilaments.ifEmpty { listOf(0) }
        val extruderOf = tools.withIndex().associate { (e, t) -> t to e }

        // Settings: every Cura value worked out from the screen's settings.
        progress(model, plate, "Preparing", 2)
        val values = table.resolve(settings.curaOverrides(tools.size))
        val json = File(work, "settings.json").apply { writeText(CuraSettings.toEngineJson(values, table).toString()) }

        // One STL per part, in Cura's coordinates (origin at the bed centre).
        val parts = ArrayList<Pair<File, Int>>()
        val painted = HashSet<File>()
        for (o in plate.objects) for (part in o.parts) {
            val stl = File(work, "part${parts.size}.stl")
            stl.outputStream().buffered().use { Stl.writeBinary(CuraGcode.toCura(o.world(part), 270f, 270f), it) }
            parts += stl to (extruderOf[part.filament] ?: 0)
            if (part.painted) painted += stl
        }
        val base = safeName(model.name, plate)
        val raw = File(work, "$base.raw.gcode")
        val args = CuraGcode.engineArgs(bin.path, json, tools.size, parts, raw, painted)
        val proc = ProcessBuilder(args)
            .directory(work)
            .redirectErrorStream(true)
            .start()
        process = proc
        val log = CuraGcode.EngineLog()
        proc.inputStream.bufferedReader().useLines { lines ->
            for (line in lines) {
                log.add(line)?.let { pct -> progress(model, plate, "Slicing", (5 + pct * 0.9).toInt().coerceAtMost(95)) }
            }
        }
        val exit = proc.waitFor()
        process = null
        work.listFiles()?.forEach { if (it.name.startsWith("part") && it.name.endsWith(".stl")) it.delete() }
        if (exit != 0 || !raw.exists() || raw.length() == 0L) {
            error(log.lastError ?: "The slicer stopped (code $exit)")
        }

        progress(model, plate, "Writing G-code", 96)
        val mesh = runCatching { MeshRenderer.forPlate(plate) }.getOrNull()
        val thumb = runCatching { mesh?.thumbnailBase64(300) }.getOrNull()
        val small = runCatching { mesh?.thumbnailBase64(96) }.getOrNull()
        val target = File(work, "$base.gcode")
        val tc = CuraGcode.ToolChange(
            tools = tools, temp = settings.nozzleTemp,
            feed = (settings.maxFlow / 2.405 * 60).toInt().coerceIn(200, 1200),
        )
        val info = CuraGcode.finish(raw, target, log.header, listOfNotNull(small?.let { 96 to it }, thumb?.let { 300 to it }), tc)
        raw.delete()
        val png = thumb?.let { b64 ->
            runCatching { File(work, "$base-thumb.png").also { it.writeBytes(Base64.decode(b64, Base64.DEFAULT)) } }.getOrNull()
        }
        val picture = runCatching {
            mesh?.thumbnailBase64(512)?.let { b64 -> File(work, "$base-plate.png").also { it.writeBytes(Base64.decode(b64, Base64.DEFAULT)) } }
        }.getOrNull()
        val toolMm = info.perExtruderMm.withIndex().associate { (e, mm) -> tools.getOrElse(e) { e } to mm }
        return SliceState.Done(
            model, plate, target, thumbnail = png,
            layers = info.layers,
            seconds = info.seconds ?: log.seconds ?: 0.0,
            filamentMm = info.filamentMm ?: 0.0,
            toolMm = toolMm,
            picture = picture,
        )
    }

    private fun progress(model: ModelFile, plate: Plate, stage: String, percent: Int) {
        if (_state.value is SliceState.Slicing) _state.value = SliceState.Slicing(model, plate, stage, percent)
    }

    private fun cancelRunning() {
        job?.cancel()
        job = null
        process?.destroyForcibly()
        process = null
    }

    fun cancel() {
        cancelRunning()
        val (model, plate) = currentModel() ?: return
        _state.value = SliceState.Ready(model, plate)
    }

    fun clear() {
        cancelRunning()
        _state.value = SliceState.Empty
    }

    /** Nothing to tidy up any more (the slicer used to live in a WebView). */
    fun detach() = Unit

    private fun currentModel(): Pair<ModelFile, Plate>? = when (val s = _state.value) {
        is SliceState.Ready -> s.model to s.plate
        is SliceState.Slicing -> s.model to s.plate
        is SliceState.Done -> s.model to s.plate
        is SliceState.Failed -> if (s.model != null && s.plate != null) s.model to s.plate else null
        else -> null
    }

    private fun safeName(name: String, plate: Plate): String {
        val base = name.substringBeforeLast('.').removeSuffix(".gcode").replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().ifEmpty { "pattern" }
        return if (plate.number > 1) "${base}_plate${plate.number}" else base
    }
}
