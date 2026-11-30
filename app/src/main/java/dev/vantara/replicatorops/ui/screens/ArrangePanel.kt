package dev.vantara.replicatorops.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vantara.replicatorops.slicer.Geometry
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import dev.vantara.replicatorops.slicer.Arrange
import dev.vantara.replicatorops.slicer.PlacedObject
import dev.vantara.replicatorops.slicer.Plate
import dev.vantara.replicatorops.ui.AppViewModel
import dev.vantara.replicatorops.ui.lcars.Chirp
import dev.vantara.replicatorops.ui.lcars.LcarsButton
import dev.vantara.replicatorops.ui.lcars.LcarsChip
import dev.vantara.replicatorops.ui.lcars.LcarsLabel
import dev.vantara.replicatorops.ui.lcars.LocalLcars
import kotlin.math.roundToInt

private const val BED = 270f

/** Colour for filament [i] of [plate] (the 3MF's colour, or an LCARS colour). */
@Composable
private fun filamentColour(plate: Plate, i: Int): Color {
    val s = LocalLcars.current
    return plate.filaments.getOrNull(i)?.color?.let { Color(it) } ?: s.nav[i % s.nav.size]
}

/**
 * Arrange on the bed: a top-down view of the Q2C's bed. Tap an object to pick it, drag to
 * move it; buttons turn, scale, copy and remove it, or arrange/centre everything.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArrangePanel(vm: AppViewModel, plate: Plate, enabled: Boolean) {
    val s = LocalLcars.current
    var selected by remember(plate.number) { mutableStateOf<Int?>(null) }
    val sel = plate.objects.firstOrNull { it.id == selected } ?: plate.objects.singleOrNull()
    // Where the dragged object is while your finger is down (committed on release).
    var drag by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    val colours = plate.objects.associate { o -> o.id to filamentColour(plate, o.parts.firstOrNull()?.filament ?: 0) }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Canvas(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp)).background(Color(0xFF0B0B0B))
                .pointerInput(plate, enabled) {
                    detectTapGestures { p ->
                        val scale = size.width / BED
                        val bx = p.x / scale; val by = BED - p.y / scale
                        selected = plate.objects.lastOrNull { Geometry.inside(it.worldHull(), bx, by) }?.id
                    }
                }
                .pointerInput(plate, enabled) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { p ->
                            val scale = size.width / BED
                            val bx = p.x / scale; val by = BED - p.y / scale
                            val hit = plate.objects.lastOrNull { Geometry.inside(it.worldHull(), bx, by) }
                            if (hit != null) { selected = hit.id; drag = hit.id to Offset.Zero }
                        },
                        onDrag = { change, amount ->
                            val d = drag ?: return@detectDragGestures
                            change.consume()
                            val scale = size.width / BED
                            drag = d.first to (d.second + Offset(amount.x / scale, -amount.y / scale))
                        },
                        onDragEnd = {
                            drag?.let { (id, off) ->
                                plate.objects.firstOrNull { it.id == id }?.let { o -> vm.moveObject(id, o.x + off.x, o.y + off.y) }
                            }
                            drag = null
                        },
                        onDragCancel = { drag = null },
                    )
                },
        ) {
            val k = size.width / BED
            fun pt(x: Float, y: Float) = Offset(x * k, (BED - y) * k)
            // Bed grid every 30 mm, border, and the front edge marked.
            for (g in 0..9) {
                val v = g * 30f
                drawLine(Color(0xFF262626), pt(v, 0f), pt(v, BED), 1f)
                drawLine(Color(0xFF262626), pt(0f, v), pt(BED, v), 1f)
            }
            drawRect(s.frameAlt, style = Stroke(2.dp.toPx()))
            drawLine(s.accent, pt(0f, 0f), pt(BED, 0f), 4.dp.toPx())
            for (o in plate.objects) {
                val d = drag?.takeIf { it.first == o.id }?.second ?: Offset.Zero
                val h = o.worldHull()
                if (h.size < 6) continue
                val path = Path()
                for (i in 0 until h.size / 2) {
                    val p = pt(h[i * 2] + d.x, h[i * 2 + 1] + d.y)
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                path.close()
                val c = colours[o.id] ?: s.accent
                val isSel = o.id == sel?.id
                drawPath(path, c.copy(alpha = if (isSel) 0.85f else 0.5f))
                drawPath(path, if (isSel) Color.White else c, style = Stroke((if (isSel) 2.5f else 1.5f).dp.toPx()))
                // Off the bed: outline in red.
                val b = o.bounds()
                if (b[0] + d.x < 0 || b[1] + d.y < 0 || b[2] + d.x > BED || b[3] + d.y > BED) {
                    drawPath(path, s.alert, style = Stroke(3.dp.toPx()))
                }
            }
        }
    }
    LcarsLabel("Front of the bed at the bottom (orange edge). Tap to pick, drag to move.", color = s.hint, size = 11.sp,
        maxLines = 2, modifier = Modifier.padding(top = 4.dp))

    if (sel != null) {
        Spacer(Modifier.height(6.dp))
        val (w, d, h) = sel.size
        LcarsLabel(sel.name + " · %.0f° · %d%%".format(sel.rotation, (sel.scale * 100).roundToInt()) + (if (sel.stretched) " · stretched" else ""),
            color = s.accent, size = 15.sp, bold = true)
        LcarsLabel("%.1f × %.1f × %.1f mm".format(w, d, h), color = s.text, size = 13.sp)
        FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LcarsButton("⟲ 15°", color = s.nav[1], height = 34.dp, enabled = enabled) { vm.turnObject(sel.id, 15f) }
            LcarsButton("⟳ 15°", color = s.nav[1], height = 34.dp, enabled = enabled) { vm.turnObject(sel.id, -15f) }
            LcarsButton("90°", color = s.nav[1], height = 34.dp, enabled = enabled) { vm.turnObject(sel.id, 90f) }
            LcarsButton("Copy", color = s.accent, height = 34.dp, enabled = enabled) { vm.copyObject(sel.id) }
            LcarsButton("Remove", color = s.alert, height = 34.dp, enabled = enabled && plate.objects.size > 1) { vm.deleteObject(sel.id); selected = null }
        }
        ResizePanel(vm, sel, enabled)
        FillPanel(vm, sel, enabled)
        // Filament for a one-part object (multi-colour parts keep theirs).
        if (sel.parts.size == 1) {
            val f = sel.parts[0].filament
            LcarsLabel("Filament", color = s.accent2, size = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until maxOf(4, plate.filaments.size)) {
                    FilamentDot(i + 1, filamentColour(plate, i), selected = i == f) { if (enabled) vm.setObjectFilament(sel.id, i) }
                }
            }
        } else {
            LcarsLabel("Multi-colour object: each part keeps the filament from the 3MF.", color = s.hint, size = 11.sp, maxLines = 2,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LcarsButton("Arrange all", color = s.accent, height = 36.dp, enabled = enabled) { vm.arrangeAll() }
        LcarsButton("Centre", color = s.frameAlt, height = 36.dp, enabled = enabled) { vm.centreAll() }
    }
}

@Composable
private fun FilamentDot(number: Int, colour: Color, selected: Boolean, onClick: () -> Unit) {
    val s = LocalLcars.current
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(colour)
            .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color(0xFF555555), CircleShape)
            .clickable { Chirp.tap(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        LcarsLabel("$number", color = if (colour.luminance() > 0.5f) Color.Black else Color.White, size = 14.sp, bold = true)
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/**
 * Filaments the plate uses, each matched to a QIDI Box slot (closest type and colour);
 * tap a slot to change it. The choice is sent to the printer with the file.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilamentsPanel(vm: AppViewModel, plate: Plate) {
    val s = LocalLcars.current
    val p by vm.printer.collectAsState()
    val choice by vm.slotChoice.collectAsState()
    val custom by vm.customFilament.collectAsState()
    var editing by remember { mutableStateOf<Int?>(null) }
    val box = p.box
    LaunchedEffect(plate, box?.slots) { vm.suggestSlots(plate) }
    val needs = vm.filamentNeeds(plate)
    for (n in needs) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            FilamentDot(n.tool + 1, filamentColour(plate, n.tool), selected = false) {}
            Spacer(Modifier.width(10.dp))
            val mine = custom[n.tool]
            Column(Modifier.weight(1f)) {
                LcarsLabel(mine?.type ?: n.type ?: "PLA", color = s.text, size = 15.sp)
                FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    box?.slots?.forEach { slot ->
                            val on = mine == null && choice[n.tool] == slot.index
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(slot.color?.let { Color(it) } ?: Color(0xFF222222))
                                    .border(if (on) 3.dp else 1.dp, if (on) Color.White else Color(0xFF555555), CircleShape)
                                    .clickable(enabled = slot.loaded) { Chirp.tap(); vm.chooseSlot(n.tool, slot.index) },
                                contentAlignment = Alignment.Center,
                            ) {
                                LcarsLabel(slotName(slot.index), color = if (slot.loaded) Color.Black else s.hint, size = 11.sp, bold = true)
                            }
                    }
                    // Custom: a colour and type for a spool you'll load later.
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .background(mine?.let { Color(it.color) } ?: Color.Black)
                            .border(if (mine != null) 3.dp else 1.dp, if (mine != null) Color.White else s.accent, CircleShape)
                            .clickable { Chirp.tap(); editing = n.tool },
                        contentAlignment = Alignment.Center,
                    ) {
                        LcarsLabel(if (mine != null) "✎" else "+", color = if (mine != null) contrastOn(mine.color) else s.accent, size = 16.sp, bold = true)
                    }
                }
                if (box == null && mine == null) LcarsLabel("No QIDI Box connected · tap + for a custom colour", color = s.hint, size = 12.sp, maxLines = 2)
                if (mine != null) LcarsLabel("Custom · %s · %s · matched on the printer at print time".format(mine.type, hexOf(mine.color)),
                    color = s.accent2, size = 11.sp, maxLines = 2)
            }
        }
    }
    LcarsLabel(
        if (needs.size > 1) "Each filament change cuts, flushes and loads in the Box like QIDI Studio's prints. + sets a custom colour." else
            "Tap a slot to choose where the filament comes from, or + for a custom colour and type.",
        color = s.hint, size = 11.sp, maxLines = 2,
    )
    editing?.let { tool ->
        val need = needs.firstOrNull { it.tool == tool }
        val start = custom[tool]
        CustomFilamentDialog(
            initialType = start?.type ?: need?.type ?: "PLA",
            initialColor = start?.color ?: need?.color ?: 0xFFFFFFFFL,
            hasCustom = start != null,
            onUse = { type, colour -> vm.setCustomFilament(tool, type, colour); editing = null },
            onClear = { vm.clearCustomFilament(tool); editing = null },
            onDismiss = { editing = null },
        )
    }
}

/** Box slot 0-3 → "1A".."1D", 4-7 → "2A".. */
private fun slotName(i: Int) = "${i / 4 + 1}${'A' + i % 4}"

/** Number box for the resizer: shows [value], hands back what you type when you press Done or leave it. */
@Composable
private fun NumberBox(label: String, value: Float, decimals: Int, enabled: Boolean, modifier: Modifier = Modifier, onSet: (Float) -> Unit) {
    val s = LocalLcars.current
    val shown = "%.${decimals}f".format(value)
    var text by remember(shown) { mutableStateOf(shown) }
    var focused by remember { mutableStateOf(false) }
    fun commit() { text.replace(',', '.').toFloatOrNull()?.takeIf { it > 0f && "%.${decimals}f".format(it) != shown }?.let(onSet) }
    androidx.compose.material3.OutlinedTextField(
        value = text, onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(7) },
        singleLine = true, enabled = enabled,
        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = dev.vantara.replicatorops.ui.lcars.LcarsFont, fontSize = 16.sp, color = s.text),
        label = { LcarsLabel(label, color = s.accent2, size = 11.sp) },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { commit() }),
        modifier = modifier.onFocusChanged { f -> if (focused && !f.isFocused) commit(); focused = f.isFocused },
    )
}

/** Resizer: percentage, slider, exact mm (locked together or one axis at a time), reset and apply to all. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResizePanel(vm: AppViewModel, sel: PlacedObject, enabled: Boolean) {
    val s = LocalLcars.current
    var locked by remember { mutableStateOf(true) }
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, s.nav[2], RoundedCornerShape(12.dp)).padding(8.dp)
    ) {
        LcarsLabel("Resize", color = s.nav[2], size = 14.sp, bold = true)
        // Slider: 10 % … 400 %, applied when you let go.
        var pct by remember(sel.id, sel.scale) { mutableFloatStateOf(sel.scale * 100f) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            NumberBox("Scale %", sel.scale * 100f, 0, enabled, Modifier.width(110.dp)) { vm.scaleObject(sel.id, it / 100f) }
            Spacer(Modifier.width(8.dp))
            Slider(
                value = pct.coerceIn(10f, 400f), onValueChange = { pct = it }, onValueChangeFinished = { vm.scaleObject(sel.id, pct / 100f) },
                valueRange = 10f..400f, enabled = enabled, modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = s.nav[2], activeTrackColor = s.nav[2], inactiveTrackColor = s.dim),
            )
            LcarsLabel("${pct.roundToInt()}%", color = s.text, size = 13.sp, modifier = Modifier.widthIn(min = 44.dp))
        }
        val (w, d, h) = sel.size
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberBox("Width mm", w, 1, enabled, Modifier.weight(1f)) { vm.setObjectSize(sel.id, 0, it, locked) }
            NumberBox("Depth mm", d, 1, enabled, Modifier.weight(1f)) { vm.setObjectSize(sel.id, 1, it, locked) }
            NumberBox("Height mm", h, 1, enabled, Modifier.weight(1f)) { vm.setObjectSize(sel.id, 2, it, locked) }
        }
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LcarsChip(if (locked) "🔒 Keep shape" else "🔓 Stretch one axis", selected = locked) { locked = !locked }
            LcarsButton("− 5%", color = s.nav[2], height = 32.dp, enabled = enabled) { vm.scaleObject(sel.id, sel.scale - 0.05f) }
            LcarsButton("+ 5%", color = s.nav[2], height = 32.dp, enabled = enabled) { vm.scaleObject(sel.id, sel.scale + 0.05f) }
            LcarsButton("Reset", color = s.frameAlt, height = 32.dp, enabled = enabled && (sel.scale != 1f || sel.stretched)) { vm.resetObjectSize(sel.id) }
            LcarsButton("Same size for all", color = s.accent2, height = 32.dp, enabled = enabled) { vm.applySizeToAll(sel.id) }
        }
        LcarsLabel(
            if (locked) "Changing one size changes the others to keep its shape." else "Each size changes on its own: stretch it taller, wider or deeper.",
            color = s.hint, size = 11.sp, maxLines = 2, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Fill plate: as many copies as fit, or a set number. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FillPanel(vm: AppViewModel, sel: PlacedObject, enabled: Boolean) {
    val s = LocalLcars.current
    var copies by remember(sel.id) { mutableStateOf(4) }
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, s.accent, RoundedCornerShape(12.dp)).padding(8.dp)
    ) {
        LcarsLabel("Fill plate", color = s.accent, size = 14.sp, bold = true)
        FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LcarsButton("Fill the bed", color = s.accent, height = 34.dp, enabled = enabled) { vm.fillPlate(sel.id) }
            LcarsButton("−", color = s.nav[1], height = 34.dp, enabled = enabled && copies > 1, centred = true, textSize = 24.sp) { copies-- }
            LcarsLabel("$copies", color = s.text, size = 20.sp, bold = true, modifier = Modifier.widthIn(min = 32.dp).padding(top = 4.dp))
            LcarsButton("+", color = s.nav[1], height = 34.dp, enabled = enabled && copies < Arrange.MAX_COPIES, centred = true, textSize = 24.sp) { copies++ }
            LcarsButton("Replicate ×$copies", color = s.nav[1], height = 34.dp, enabled = enabled) { vm.fillPlate(sel.id, copies) }
        }
        LcarsLabel("Fill the bed with copies of the selected object, or choose how many you want on the plate and tap Replicate. Spaced like Arrange all; other objects are re-arranged to make room.",
            color = s.hint, size = 11.sp, maxLines = 3, modifier = Modifier.padding(top = 4.dp))
    }
}

private fun hexOf(c: Long) = "#%06X".format(c and 0xFFFFFF)

private fun contrastOn(c: Long): Color {
    val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
    return if (0.3 * r + 0.59 * g + 0.11 * b > 140) Color.Black else Color.White
}

/** Common filament colours for the custom picker. */
private val SWATCHES = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFF8E9089, 0xFFD1D3D5, 0xFFC12E1F, 0xFFF55A74, 0xFFFF6A13, 0xFFF4EE2A,
    0xFFFEC600, 0xFF00AE42, 0xFF164B35, 0xFF0A2989, 0xFF0086D6, 0xFF5E43B7, 0xFF8A5A3C, 0xFFE8C9A3,
    0xFFC0C0C0, 0xFFD4AF37, 0xFFB87333, 0xFF00FFFF,
)

private val CUSTOM_TYPES = listOf("PLA", "PLA Silk", "PLA Matte", "PETG", "ABS", "ASA", "TPU", "PLA-CF", "PETG-CF", "PA", "PC")

/** Custom filament: a colour (swatches or #RRGGBB) and type, for a spool that isn't loaded yet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomFilamentDialog(
    initialType: String, initialColor: Long, hasCustom: Boolean,
    onUse: (String, Long) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit,
) {
    val s = LocalLcars.current
    var type by remember { mutableStateOf(initialType) }
    var colour by remember { mutableStateOf(initialColor or 0xFF000000L) }
    var hex by remember { mutableStateOf(hexOf(initialColor).removePrefix("#")) }
    fun parseHex(t: String): Long? = t.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { it or 0xFF000000L }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.Black,
        modifier = Modifier.border(2.dp, s.accent, RoundedCornerShape(24.dp)),
        title = { LcarsLabel("Custom filament", color = s.accent, size = 20.sp, bold = true) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                LcarsLabel("For a spool you'll load later. The printer's Match filament screen pairs it with the spool when the print starts.",
                    color = s.hint, size = 12.sp, maxLines = 3)
                LcarsLabel("Type", color = s.accent2, size = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CUSTOM_TYPES.forEach { t -> LcarsChip(t, selected = type == t) { type = t } }
                }
                LcarsLabel("Colour", color = s.accent2, size = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SWATCHES.forEach { c ->
                        val on = (c and 0xFFFFFF) == (colour and 0xFFFFFF)
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(Color(c))
                                .border(if (on) 3.dp else 1.dp, if (on) s.accent else Color(0xFF555555), CircleShape)
                                .clickable { Chirp.tap(); colour = c; hex = hexOf(c).removePrefix("#") }
                        )
                    }
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.OutlinedTextField(
                        value = hex,
                        onValueChange = { t ->
                            hex = t.filter { it.isLetterOrDigit() }.uppercase().take(6)
                            parseHex(hex)?.let { colour = it }
                        },
                        singleLine = true,
                        prefix = { LcarsLabel("#", color = s.text, size = 16.sp) },
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = dev.vantara.replicatorops.ui.lcars.LcarsFont, fontSize = 16.sp, color = s.text),
                        label = { LcarsLabel("Hex colour", color = s.accent2, size = 11.sp) },
                        isError = parseHex(hex) == null,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(44.dp).clip(CircleShape).background(Color(colour)).border(2.dp, Color.White, CircleShape))
                }
            }
        },
        confirmButton = { LcarsButton("Use", color = s.accent, enabled = parseHex(hex) != null) { onUse(type, colour) } },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasCustom) LcarsButton("Use Box", color = s.nav[2]) { onClear() }
                LcarsButton("Cancel", color = s.frameAlt) { onDismiss() }
            }
        },
    )
}
