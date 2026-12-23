package dev.vantara.replicatorops.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vantara.replicatorops.data.NozzleClearCommands
import dev.vantara.replicatorops.data.NozzleClearCommands.Mode
import dev.vantara.replicatorops.ui.AppViewModel
import dev.vantara.replicatorops.ui.lcars.Chirp
import dev.vantara.replicatorops.ui.lcars.LcarsButton
import dev.vantara.replicatorops.ui.lcars.LcarsChip
import dev.vantara.replicatorops.ui.lcars.LcarsConfirm
import dev.vantara.replicatorops.ui.lcars.LcarsLabel
import dev.vantara.replicatorops.ui.lcars.LcarsProgress
import dev.vantara.replicatorops.ui.lcars.LcarsSectionHeader
import dev.vantara.replicatorops.ui.lcars.LocalLcars

private const val AUTO = "AUTO"

/**
 * Nozzle clear on the Control screen: pushes filament through the nozzle with the printer's
 * NOZZLE_CLEAR macro (set amount, until stopped, or push/pull-back pulses). The head parks
 * in the middle of the bed first.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NozzleClearSection(vm: AppViewModel) {
    val s = LocalLcars.current
    val p by vm.printer.collectAsState()
    val slotInfo by vm.slotInfo.collectAsState()
    var mode by remember { mutableStateOf(Mode.SET) }
    var length by remember { mutableIntStateOf(100) }
    var cycles by remember { mutableIntStateOf(10) }
    var material by remember { mutableStateOf(AUTO) }
    var confirm by remember { mutableStateOf(false) }

    LcarsSectionHeader("Conduit flush · nozzle clear", color = s.nav[2])

    if (!p.hasNozzleClear) {
        LcarsLabel(
            "Needs nozzle_clear.cfg on the printer (add it in Fluidd and include it in printer.cfg).",
            color = s.hint, size = 13.sp, maxLines = 3,
        )
        return
    }

    val nc = p.nozzleClear
    if (nc != null && nc.running) {
        val text = when (nc.mode) {
            "PULSE" -> "Pulsing · ${nc.cyclesLeft} left · %.0f mm pushed".format(nc.pushed)
            "CONTINUOUS" -> "Flushing until stop · %.0f mm (cap %.0f)".format(nc.pushed, nc.target)
            else -> "Flushing · %.0f / %.0f mm".format(nc.pushed, nc.target)
        }
        LcarsLabel(text, color = s.accent, size = 16.sp)
        Spacer(Modifier.height(6.dp))
        if (nc.mode != "PULSE" && nc.target > 0) {
            LcarsProgress(nc.pushed / nc.target)
            Spacer(Modifier.height(8.dp))
        }
        LcarsButton("Stop flush", color = s.alert, sound = Chirp::alert, height = 56.dp, modifier = Modifier.fillMaxWidth()) {
            vm.nozzleClearStop()
        }
        return
    }

    val canStart = p.ready && !p.isBusy
    // Re-read when the Box or slot settings change.
    val auto = remember(p.box?.activeSlot, p.box?.slots, slotInfo) { vm.nozzleClearAutoMaterial() }

    LcarsLabel("Mode", color = s.accent2, size = 14.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Mode.entries.forEach { m -> LcarsChip(m.label, selected = mode == m) { mode = m } }
    }
    Spacer(Modifier.height(6.dp))
    when (mode) {
        Mode.SET -> {
            LcarsLabel("Amount", color = s.accent2, size = 14.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(50, 100, 200, 300).forEach { mm -> LcarsChip("$mm mm", selected = length == mm) { length = mm } }
            }
        }
        Mode.PULSE -> {
            LcarsLabel("Pulses (push 15 mm, pull back 5 mm)", color = s.accent2, size = 14.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 20).forEach { n -> LcarsChip("$n", selected = cycles == n) { cycles = n } }
            }
        }
        Mode.CONTINUOUS -> LcarsLabel(
            "Pushes until you tap Stop flush. Stops by itself at 300 mm.",
            color = s.hint, size = 13.sp, maxLines = 2,
        )
    }

    Spacer(Modifier.height(6.dp))
    LcarsLabel("Material (sets the temperature)", color = s.accent2, size = 14.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val autoLabel = auto?.let { (slot, key) -> "Auto · slot ${slot + 1} $key" } ?: "Auto"
        LcarsChip(autoLabel, selected = material == AUTO) { material = AUTO }
        listOf("PLA", "PETG", "ABS", "ASA", "TPU", "PA", "PC").forEach { m ->
            LcarsChip(m, selected = material == m) { material = m }
        }
    }
    if (material == AUTO && auto == null) {
        LcarsLabel("No known material in the active slot: uses the nozzle's set temperature, or PLA (220°).", color = s.hint, size = 13.sp, maxLines = 3)
    }

    Spacer(Modifier.height(8.dp))
    LcarsButton("Flush conduit", color = s.nav[2], enabled = canStart, height = 52.dp, modifier = Modifier.fillMaxWidth()) {
        confirm = true
    }
    LcarsLabel(
        "Parks the head over the middle of the bed and pushes filament through. Clear the bed off afterwards.",
        color = s.hint, size = 13.sp, maxLines = 3, modifier = Modifier.padding(top = 4.dp),
    )

    if (confirm) {
        val chosen = if (material == AUTO) auto?.second else material
        val amount = when (mode) {
            Mode.SET -> length
            Mode.PULSE -> cycles
            Mode.CONTINUOUS -> 300
        }
        LcarsConfirm(
            title = "Flush conduit?",
            text = "The head will home if needed, move to the middle of the bed and heat to ${chosen?.let { "$it temperature" } ?: "the set temperature (or 220°)"}. " +
                "Make sure the bed is clear.",
            confirmLabel = "Flush",
            color = s.nav[2],
            onConfirm = { confirm = false; vm.nozzleClear(mode, amount, chosen) },
            onDismiss = { confirm = false },
        )
    }
}
