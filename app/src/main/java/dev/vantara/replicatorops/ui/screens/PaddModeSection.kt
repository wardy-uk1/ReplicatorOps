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
    val home = remember(tick) { PaddMode.isHomeApp(context) }
    val pinned = remember(tick) { activity?.let { PaddMode.isPinned(it) } == true }

    LcarsSectionHeader("PADD mode", color = s.nav[3])
    LcarsLabel(
        "For a tablet that lives by the printer. Replicator Ops becomes the home screen so it opens at boot, " +
            "the screen stays on, and the app is pinned. Hold Back + Overview to unpin.",
        color = s.hint, size = 12.sp, maxLines = 4,
    )
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LcarsChip("On", selected = on) { PaddMode.setOn(context, true); tick++ }
        LcarsChip("Off", selected = !on) { PaddMode.setOn(context, false); tick++ }
    }
    if (on && activity != null) {
        LcarsReadout("Home screen", if (home) "Replicator Ops" else "Not set", valueColor = if (home) s.text else s.alert)
        LcarsReadout("Pinned", if (pinned) "Yes" else "No")
        val entry = remember(tick) { PaddMode.homeEntryOn(context) }
        val listed = remember(tick) { PaddMode.homeCandidates(context) }
        LcarsReadout("Home entry", if (entry) "On" else "Off", valueColor = if (entry) s.text else s.alert)
        LcarsReadout("Home apps found", if (listed.contains(context.packageName)) "${listed.size} (includes this app)" else "${listed.size} (this app missing)")
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!home) LcarsButton("Set as home screen", color = s.nav[3], height = 34.dp) { PaddMode.chooseHome(activity) }
            if (!pinned) LcarsButton("Pin now", color = s.accent, height = 34.dp) { PaddMode.pinNow(activity); tick++ }
        }
        if (!home) LcarsLabel("Pick Replicator Ops and choose Always.", color = s.hint, size = 12.sp)
    }
}
