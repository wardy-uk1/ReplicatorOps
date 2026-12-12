package dev.vantara.replicatorops.data

/**
 * Nozzle clear (plasma conduit flush): drives the NOZZLE_CLEAR / NOZZLE_CLEAR_STOP Klipper macros
 * from docs/klipper/nozzle_clear.cfg. The macro reports its progress through its variables
 * (running, mode, pushed, target, cycles_left), which the app subscribes to.
 */
data class NozzleClear(
    val running: Boolean,
    /** SET, CONTINUOUS or PULSE. */
    val mode: String,
    /** Filament pushed so far (mm, net for PULSE). */
    val pushed: Double,
    /** Length to push (SET) or the safety cap (CONTINUOUS); 0 for PULSE. */
    val target: Double,
    val cyclesLeft: Int,
)

object NozzleClearCommands {
    const val MACRO = "NOZZLE_CLEAR"
    const val STOP = "NOZZLE_CLEAR_STOP"

    enum class Mode(val key: String, val label: String) {
        SET("SET", "Set amount"),
        CONTINUOUS("CONTINUOUS", "Until stop"),
        PULSE("PULSE", "Pulse"),
    }

    /** Materials the macro has a temperature for. */
    val MATERIALS = listOf("PLA", "PLA-CF", "PETG", "PETG-CF", "TPU", "ABS", "ASA", "PA", "PA-CF", "PC")

    /**
     * Turns a Box / spool material name ("PLA Matte", "PETG-CF", "PA12-CF", "QIDI ABS-GF") into the
     * macro's MATERIAL key, or null when we don't recognise it (the macro then uses the nozzle's
     * current target, or 220°).
     */
    fun materialKey(name: String?): String? {
        if (name.isNullOrBlank()) return null
        val tokens = name.uppercase().split(Regex("[^A-Z0-9]+")).filter { it.isNotEmpty() }
        val cf = tokens.any { it == "CF" || it == "GF" }
        fun has(vararg t: String) = tokens.any { tok -> t.any { tok == it } }
        return when {
            has("PETG", "PCTG") -> if (cf) "PETG-CF" else "PETG"
            has("PLA") -> if (cf) "PLA-CF" else "PLA"
            has("TPU", "TPE") -> "TPU"
            has("ASA") -> "ASA"
            has("ABS") -> "ABS"
            has("PA", "PA6", "PA12", "PAHT", "NYLON") -> if (cf) "PA-CF" else "PA"
            has("PC") -> "PC"
            else -> null
        }
    }

    /** The G-code line to start a purge. [amount] is mm for SET, cycles for PULSE, the cap for CONTINUOUS. */
    fun start(mode: Mode, amount: Int, material: String?): String = buildString {
        append("$MACRO MODE=${mode.key}")
        when (mode) {
            Mode.SET -> append(" LENGTH=${amount.coerceIn(10, 500)}")
            Mode.PULSE -> append(" CYCLES=${amount.coerceIn(1, 50)}")
            Mode.CONTINUOUS -> append(" MAX=${amount.coerceIn(50, 1000)}")
        }
        if (material != null && material in MATERIALS) append(" MATERIAL=$material")
    }
}
