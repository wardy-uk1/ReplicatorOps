package dev.vantara.replicatorops.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.vantara.replicatorops.ui.PaddMode
import dev.vantara.replicatorops.ui.findActivity
import dev.vantara.replicatorops.ui.lcars.LcarsButton
import dev.vantara.replicatorops.ui.lcars.LcarsChip
import dev.vantara.replicatorops.ui.lcars.LcarsLabel
import dev.vantara.replicatorops.ui.lcars.LcarsReadout
import dev.vantara.replicatorops.ui.lcars.LcarsSectionHeader
import dev.vantara.replicatorops.ui.lcars.LocalLcars

/** Config > PADD mode: run Replicator Ops as a dedicated printer tablet. */
@Composable
fun PaddModeSection() {
    val s = LocalLcars.current
    val context = LocalContext.current
    val activity = context.findActivity()
    // Re-read state when we come back from Android's settings screens.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val on = remember(tick) { PaddMode.isOn(context) }
    val pinned = remember(tick) { activity?.let { PaddMode.isPinned(it) } == true }

    LcarsSectionHeader("PADD mode", color = s.nav[3])
    LcarsLabel(
        "For a tablet that lives by the printer. The screen stays on while Replicator Ops is open, " +
            "and the app is pinned. Hold Back + Overview to unpin.",
        color = s.hint, size = 12.sp, maxLines = 4,
    )
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LcarsChip("On", selected = on) { PaddMode.setOn(context, true); tick++ }
        LcarsChip("Off", selected = !on) { PaddMode.setOn(context, false); tick++ }
    }
    if (on && activity != null) {
        LcarsReadout("Pinned", if (pinned) "Yes" else "No")
        if (!pinned) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LcarsButton("Pin now", color = s.accent, height = 34.dp) { PaddMode.pinNow(activity); tick++ }
        }
    }
}
