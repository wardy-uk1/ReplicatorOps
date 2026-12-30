package dev.vantara.replicatorops.data

import kotlin.math.abs

/** The printer's speed modes, as on its screen. Each is a speed factor (M220). */
enum class SpeedMode(val label: String, val percent: Int, val spoken: String) {
    QUIET("Quiet", 50, "quiet"),
    NORMAL("Normal", 100, "normal"),
    FAST("Fast", 124, "fast"),
    SPEEDY("Speedy", 166, "speedy");

    companion object {
        /** The mode matching a speed factor (1.0 = 100%), or null for a custom speed. */
        fun of(factor: Double): SpeedMode? = entries.firstOrNull { abs(factor * 100 - it.percent) < 1.5 }
    }
}
