package dev.vantara.replicatorops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vantara.replicatorops.data.PrinterState
import dev.vantara.replicatorops.data.SwapStep
import dev.vantara.replicatorops.data.SwapText
import dev.vantara.replicatorops.ui.lcars.LcarsLabel
import dev.vantara.replicatorops.ui.lcars.LocalLcars

/**
 * During a filament swap: what it's doing, from which slot to which, and the steps.
 * Between swaps: how many are done and when the next one is.
 */
@Composable
fun SwapBanner(p: PrinterState, modifier: Modifier = Modifier) {
    val s = LocalLcars.current
    val st = p.swap ?: return
    val c = st.current
    if (c == null) {
        SwapText.upcoming(st)?.let { LcarsLabel(it, color = s.hint, size = 13.sp, modifier = modifier) }
        return
    }
    Column(
        modifier.fillMaxWidth()
            .border(2.dp, s.accent2, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LcarsLabel(SwapText.title(st) ?: "Changing filament", color = s.accent2, size = 18.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            c.fromTool?.let { from ->
                Dot(slotColour(p, from))
                LcarsLabel(SwapText.slot(from, p.box), color = s.text, size = 14.sp, maxLines = 1)
                LcarsLabel("→", color = s.accent2, size = 16.sp)
            }
            Dot(slotColour(p, c.toTool))
            LcarsLabel(SwapText.slot(c.toTool, p.box), color = s.text, size = 14.sp, maxLines = 1)
        }
        // The steps, with the current one lit and the finished ones dimmed.
        val steps = listOf(SwapStep.CUTTING, SwapStep.UNLOADING, SwapStep.LOADING, SwapStep.PURGING)
        val now = st.step
        val at = steps.indexOf(now).let { if (now == SwapStep.FINISHING) steps.size else it }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            steps.forEachIndexed { i, step ->
                val colour = when {
                    i == at -> s.accent2
                    i < at -> s.hint.copy(alpha = 0.6f)
                    else -> s.hint.copy(alpha = 0.3f)
                }
                Box(
                    Modifier.weight(1f).background(colour, RoundedCornerShape(10.dp)).padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LcarsLabel(SHORT[step] ?: step.label, color = Color.Black, size = 12.sp, maxLines = 1)
                }
            }
        }
        LcarsLabel(now?.label ?: "Moving to the chute", color = s.hint, size = 13.sp)
    }
}

private val SHORT = mapOf(
    SwapStep.CUTTING to "Cut",
    SwapStep.UNLOADING to "Unload",
    SwapStep.LOADING to "Load",
    SwapStep.PURGING to "Purge",
)

private fun slotColour(p: PrinterState, tool: Int): Color {
    val argb = p.box?.slots?.getOrNull(SwapText.slotOf(tool, p.box))?.color
    return argb?.let { Color(it.toInt()) } ?: Color.Gray
}

@Composable
private fun Dot(c: Color) {
    val s = LocalLcars.current
    Box(Modifier.size(16.dp).background(c, CircleShape).border(1.dp, s.hint, CircleShape))
}
