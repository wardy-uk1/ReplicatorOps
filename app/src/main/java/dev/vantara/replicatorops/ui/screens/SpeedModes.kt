package dev.vantara.replicatorops.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import dev.vantara.replicatorops.data.PrinterState
import dev.vantara.replicatorops.data.SpeedMode
import dev.vantara.replicatorops.ui.AppViewModel
import dev.vantara.replicatorops.ui.lcars.LcarsChip
import dev.vantara.replicatorops.ui.lcars.LcarsLabel
import dev.vantara.replicatorops.ui.lcars.LocalLcars
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Quiet / Normal / Fast / Speedy, with the printer's current mode lit. */
@Composable
fun SpeedModeRow(vm: AppViewModel, p: PrinterState, modifier: Modifier = Modifier) {
    val s = LocalLcars.current
    val current = SpeedMode.of(p.speedFactor)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(androidx.compose.ui.unit.Dp(6f))) {
        SpeedMode.entries.forEach { m ->
            LcarsChip(m.label, selected = m == current, modifier = Modifier.weight(1f)) {
                if (p.ready && m != current) vm.setSpeedMode(m)
            }
        }
    }
    if (current == null) {
        LcarsLabel("Custom speed ${(p.speedFactor * 100).toInt()}%", color = s.hint, size = 12.sp)
    }
}


/** "Finishes 21:40", or "Finishes tomorrow 02:15". */
fun finishText(secondsLeft: Double?): String? {
    val left = secondsLeft?.takeIf { it > 0 } ?: return null
    val now = LocalDateTime.now()
    val end = now.plusSeconds(left.toLong())
    val time = end.format(DateTimeFormatter.ofPattern("HH:mm"))
    val days = java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), end.toLocalDate())
    return when (days) {
        0L -> "Finishes $time"
        1L -> "Finishes tomorrow $time"
        else -> "Finishes ${end.format(DateTimeFormatter.ofPattern("EEE"))} $time"
    }
}
