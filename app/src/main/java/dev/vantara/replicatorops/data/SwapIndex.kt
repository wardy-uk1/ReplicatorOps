package dev.vantara.replicatorops.data

import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request

/** What the printer is doing during a filament swap. */
enum class SwapStep(val label: String) {
    STARTING("Moving to the chute"),
    CUTTING("Cutting the filament"),
    UNLOADING("Unloading"),
    LOADING("Loading"),
    PURGING("Purging the old colour"),
    FINISHING("Wiping and returning"),
}

/** One filament change in a print file, by byte offset in the file. */
data class Swap(
    /** 1-based number among the counted swaps, or 0 for the first load before printing. */
    val number: Int,
    val fromTool: Int?,
    val toTool: Int,
    /** 1-based layer it happens on, or 0 before the first layer. */
    val layer: Int,
    val start: Long,
    val end: Long,
    val steps: List<Pair<Long, SwapStep>>,
)

/** The swap the printer is in now, or the next one coming up. */
data class SwapStatus(
    /** The swap in progress, or null between swaps. */
    val current: Swap?,
    val step: SwapStep?,
    /** Swaps counted in the file. */
    val total: Int,
    /** The next swap after this point, or null if none are left. */
    val next: Swap?,
    /** Swaps still to come, not counting the current one. */
    val left: Int,
)

/**
 * Filament swaps found in a G-code file. QIDI's change_filament_gcode (QIDI Studio and
 * our own slicer) marks each one with TOOL_CHANGE_START F=from T=to, then CUT_FILAMENT,
 * UNLOAD_Tn, Tn, flush blocks and BUFFER_MONITORING ENABLE=1. Files without those use
 * plain Tn lines.
 */
class SwapIndex(val swaps: List<Swap>) {
    val total = swaps.count { it.number > 0 }

    /** Where the printer is in the file (virtual_sdcard.file_position). */
    fun status(position: Long): SwapStatus {
        val current = swaps.firstOrNull { position >= it.start && position < it.end }
        val step = current?.let { s -> s.steps.lastOrNull { it.first <= position }?.second ?: SwapStep.STARTING }
        val upcoming = swaps.filter { it.number > 0 && it.start > position }
        return SwapStatus(current, step, total, upcoming.firstOrNull(), upcoming.size)
    }

    companion object {
        private val TOOL_START = Regex("""^TOOL_CHANGE_START\b.*?\bF=(-?\d+).*?\bT=(\d+)""", RegexOption.IGNORE_CASE)
        private val TOOL = Regex("""^T(\d+)\b""")
        private const val MAX_SWAP = 256 * 1024L

        fun parse(input: InputStream): SwapIndex {
            val swaps = ArrayList<Swap>()
            var layer = 0
            var tool: Int? = null
            var pos = 0L
            // The swap being read.
            var open: Swap? = null
            var steps = ArrayList<Pair<Long, SwapStep>>()
            var number = 0

            fun close(at: Long) {
                val s = open ?: return
                swaps += s.copy(end = at, steps = steps.toList())
                open = null
                steps = ArrayList()
            }
            fun start(from: Int?, to: Int, at: Long, fromMarker: Boolean) {
                close(at)
                val counted = layer > 0 && from != null && from >= 0 && from != to
                if (counted) number++
                open = Swap(if (counted) number else 0, from?.takeIf { it >= 0 }, to, layer, at, at, emptyList())
                if (!fromMarker) steps += at to SwapStep.LOADING
            }

            val buf = ByteArray(64 * 1024)
            val line = StringBuilder()
            var lineStart = 0L
            fun handle(text: String, at: Long, next: Long) {
                val t = text.trim()
                if (t.isEmpty()) return
                val layerMark = t.startsWith(";LAYER_CHANGE") || t.startsWith(";LAYER:") || t.startsWith("; CHANGE_LAYER")
                if (layerMark) {
                    close(at)
                    layer++
                    return
                }
                val o = open
                if (o != null && (t.startsWith(";TYPE:") || t.startsWith("TOOL_CHANGE_END") || next - o.start > MAX_SWAP)) {
                    close(if (t.startsWith("TOOL_CHANGE_END")) next else at)
                }
                TOOL_START.find(t)?.let { m ->
                    val from = m.groupValues[1].toIntOrNull()
                    val to = m.groupValues[2].toInt()
                    start(from ?: tool, to, at, fromMarker = true)
                    tool = to
                    return
                }
                val inSwap = open != null
                val u = t.uppercase()
                when {
                    inSwap && u.startsWith("CUT_FILAMENT") -> steps += at to SwapStep.CUTTING
                    inSwap && (u.startsWith("UNLOAD_T") || u.startsWith("UNLOAD_FILAMENT")) -> steps += at to SwapStep.UNLOADING
                    inSwap && TOOL.containsMatchIn(t) -> steps += at to SwapStep.LOADING
                    inSwap && (t.startsWith("; FLUSH_START") || t.startsWith(";FLUSH_START")) ->
                        if (steps.lastOrNull()?.second != SwapStep.PURGING) steps += at to SwapStep.PURGING
                    inSwap && u.startsWith("BUFFER_MONITORING ENABLE=1") -> steps += at to SwapStep.FINISHING
                    !inSwap -> TOOL.find(t)?.let { m ->
                        val to = m.groupValues[1].toInt()
                        if (to != tool) start(tool, to, at, fromMarker = false)
                        tool = to
                    }
                }
            }

            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                for (i in 0 until n) {
                    val b = buf[i].toInt() and 0xFF
                    pos++
                    if (b == '\n'.code) {
                        handle(line.toString(), lineStart, pos)
                        line.setLength(0)
                        lineStart = pos
                    } else if (line.length < 200) {
                        line.append(b.toChar())
                    }
                }
            }
            if (line.isNotEmpty()) handle(line.toString(), lineStart, pos)
            close(pos)
            return SwapIndex(swaps)
        }
    }
}

/**
 * Builds a swap index for the file being printed, once per file, shared by everything
 * in the app (the screens, the notification and the widget all use the same one).
 */
object SwapIndexes {
    private val ready = ConcurrentHashMap<String, SwapIndex>()
    private val loading = ConcurrentHashMap.newKeySet<String>()

    fun get(key: String?): SwapIndex? = key?.let { ready[it] }

    /** Starts reading [path] from the printer if we haven't yet; [onReady] runs when done. */
    fun ensure(scope: CoroutineScope, http: OkHttpClient, ep: Endpoint, path: String, onReady: () -> Unit) {
        val key = ep.baseUrl + "|" + path
        if (ready.containsKey(key) || !loading.add(key)) return
        scope.launch(Dispatchers.IO) {
            val index = runCatching {
                val req = Request.Builder().url(ep.gcodeFileUrl(path)).apply { ep.apiKey?.let { header("X-Api-Key", it) } }.build()
                http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) null else r.body?.byteStream()?.use { SwapIndex.parse(it) }
                }
            }.getOrNull()
            if (index != null) {
                if (ready.size > 8) ready.clear()
                ready[key] = index
                onReady()
            }
            loading.remove(key)
        }
    }

    fun keyOf(ep: Endpoint?, path: String?): String? = if (ep == null || path.isNullOrBlank()) null else ep.baseUrl + "|" + path
}

/** Plain colour names for messages, from an ARGB colour. */
object ColourNames {
    private val NAMES = listOf(
        "Black" to 0x000000, "White" to 0xFFFFFF, "Grey" to 0x808080, "Silver" to 0xC0C0C0,
        "Red" to 0xD0202A, "Dark red" to 0x7A1010, "Orange" to 0xF07820, "Yellow" to 0xF5D020,
        "Gold" to 0xC8A040, "Green" to 0x30A040, "Dark green" to 0x1E5A2A, "Light green" to 0x90E070,
        "Blue" to 0x2050D0, "Navy" to 0x1A2A60, "Light blue" to 0x70B8F0, "Cyan" to 0x20C0D0,
        "Purple" to 0x7030A0, "Pink" to 0xF080B0, "Magenta" to 0xD020A0, "Brown" to 0x704020,
        "Beige" to 0xE0D0A8,
    )

    fun of(argb: Long?): String? {
        argb ?: return null
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return NAMES.minByOrNull { (_, c) ->
            val dr = r - (c shr 16 and 0xFF)
            val dg = g - (c shr 8 and 0xFF)
            val db = b - (c and 0xFF)
            2 * dr * dr + 4 * dg * dg + 3 * db * db
        }?.first
    }
}
