package dev.vantara.replicatorops.alert

import dev.vantara.replicatorops.data.PrinterState
import dev.vantara.replicatorops.data.SpeedMode
import dev.vantara.replicatorops.data.SwapText
import dev.vantara.replicatorops.ui.lcars.formatDuration

/** What a Red Alert notification says. */
data class Alert(val title: String, val text: String, val severe: Boolean)

/** What the ongoing (watch) notification shows. */
data class Watch(
    val title: String,
    val text: String,
    val percent: Int?,
    val paused: Boolean,
    val printing: Boolean,
    /** Speed factor in percent while busy, for the Slower / Faster buttons. */
    val speedPercent: Int? = null,
)

/** Pure logic for Red Alert, kept apart from Android so it can be unit tested. */
object RedAlerts {

    private val BUSY = setOf("printing", "paused")

    /**
     * Alert for a change of print state, or null. Only fires when the previous state is
     * known and the printer was busy (or, for pauses, printing), so connecting doesn't alert.
     */
    fun transition(prev: PrinterState?, now: PrinterState): Alert? {
        if (prev == null || !prev.ready || !now.ready) return null
        val from = prev.printState
        val to = now.printState
        if (from == to) return null
        val name = (now.filename ?: prev.filename)?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Print"
        return when {
            from == "printing" && to == "paused" -> Alert(
                "Red Alert: replication paused",
                (now.message?.let { "$it · " } ?: "") + "$name needs attention (filament runout or a pause).",
                severe = true,
            )
            from in BUSY && to == "complete" -> Alert(
                "Replication complete",
                "$name is ready · ${formatDuration(now.printDuration.takeIf { it > 0 } ?: prev.printDuration)}",
                severe = false,
            )
            from in BUSY && to == "error" -> Alert(
                "Red Alert: replication failed",
                (now.message ?: "Klipper reported an error") + " · $name",
                severe = true,
            )
            from in BUSY && to == "cancelled" -> Alert(
                "Replication cancelled",
                "$name was cancelled.",
                severe = false,
            )
            else -> null
        }
    }

    /**
     * True once a print is on its second layer: from the slicer's layer count when the
     * file reports it, otherwise when the nozzle has climbed past a first layer's height.
     */
    fun secondLayerStarted(p: PrinterState): Boolean {
        if (!p.ready || !p.isPrinting) return false
        p.currentLayer?.let { if (p.totalLayers != null || it > 0) return it in 2..3 }
        val z = p.position.getOrNull(2) ?: return false
        return p.progress > 0.01 && z >= 0.5 && z < 2.0
    }

    /** Next speed mode down (faster = false) or up from a speed in percent, or null at the end. */
    fun stepSpeed(percent: Int, faster: Boolean): SpeedMode? =
        if (faster) SpeedMode.entries.firstOrNull { it.percent > percent + 1 }
        else SpeedMode.entries.lastOrNull { it.percent < percent - 1 }

    /** Text for the ongoing notification. */
    fun watch(p: PrinterState, host: String): Watch {
        val name = p.filename?.substringAfterLast('/')?.substringBeforeLast('.')
        return when {
            !p.online -> Watch("Subspace link lost", "Trying to reach $host", null, false, false)
            p.klippy != "ready" -> Watch("Klipper ${p.klippy}", host, null, false, false)
            p.isBusy -> {
                val pct = (p.progress * 100).toInt().coerceIn(0, 100)
                val left = p.remainingSeconds?.let { " · ${formatDuration(it)} left" } ?: ""
                val verb = if (p.isPaused) "Paused" else "Replicating"
                val speed = (p.speedFactor * 100).toInt()
                val mode = SpeedMode.of(p.speedFactor)?.label ?: "$speed% speed"
                val swap = p.swap?.let { SwapText.short(it, p.box) }
                Watch("$verb $pct%$left", swap ?: "${name ?: host} · $mode", pct, p.isPaused, p.isPrinting, speed)
            }
            else -> Watch("Replicator standing by", "Monitoring subspace link to $host", null, false, false)
        }
    }
}
