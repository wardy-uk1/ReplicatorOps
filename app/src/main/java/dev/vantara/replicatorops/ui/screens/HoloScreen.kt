package dev.vantara.replicatorops.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vantara.replicatorops.holo.HoloLoader
import dev.vantara.replicatorops.holo.HoloModel
import dev.vantara.replicatorops.holo.ToolpathRenderer
import dev.vantara.replicatorops.slicer.Geometry
import dev.vantara.replicatorops.slicer.MeshRenderer
import dev.vantara.replicatorops.ui.AppViewModel
import dev.vantara.replicatorops.ui.HoloState
import dev.vantara.replicatorops.ui.lcars.Chirp
import dev.vantara.replicatorops.ui.lcars.LcarsButton
import dev.vantara.replicatorops.ui.lcars.LcarsLabel
import dev.vantara.replicatorops.ui.lcars.LocalLcars
import kotlin.math.roundToInt

/**
 * Holo Viewer: look at STL, 3MF, OBJ, STEP/IGES and G-code files in their colours, from the
 * device or the printer. Drag to turn, two fingers to move and zoom, double-tap to reset.
 * Parts and filaments can be hidden; meshes can go on to the Slicer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HoloScreen(vm: AppViewModel) {
    val s = LocalLcars.current
    val state by vm.holo.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.openHolo(it) } }
    var choosingPrinterFile by remember { mutableStateOf(false) }
    val model = (state as? HoloState.Ready)?.model
    // Parts (or filaments, for G-code) the user has hidden.
    var hidden by remember(model) { mutableStateOf(emptySet<Int>()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LcarsLabel(model?.name ?: "Holo Viewer", color = s.accent, size = 18.sp, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(6.dp))
            LcarsButton("Device", color = s.accent, height = 36.dp) { picker.launch(arrayOf("*/*")) }
            Spacer(Modifier.width(6.dp))
            LcarsButton("Printer", color = s.nav[1], height = 36.dp) { vm.refreshFiles(); choosingPrinterFile = true }
        }
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val h = (maxWidth * 1.0f).coerceIn(220.dp, 460.dp)
            Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(14.dp)).border(2.dp, s.frameAlt, RoundedCornerShape(14.dp))) {
                when (val st = state) {
                    is HoloState.Ready -> HoloView(st.model, hidden, Modifier.fillMaxSize())
                    is HoloState.Loading -> Box(Modifier.fillMaxSize().background(Color.Black)) { Viewscreen(st.message, true, Modifier.align(Alignment.Center)) }
                    is HoloState.Failed -> Box(Modifier.fillMaxSize().background(Color.Black)) {
                        Column(Modifier.align(Alignment.Center).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Viewscreen("Pattern unreadable", false, Modifier)
                            Spacer(Modifier.height(8.dp))
                            LcarsLabel(st.message, color = s.alert, size = 13.sp, maxLines = 4)
                        }
                    }
                    HoloState.Idle -> Box(Modifier.fillMaxSize().background(Color.Black)) { Viewscreen("Holo emitters ready", false, Modifier.align(Alignment.Center)) }
                }
            }
        }
        LcarsLabel(
            if (model?.isToolpath == true) "Drag to turn · two fingers to move and zoom · double-tap to reset · slider: layers"
            else "Drag to turn · two fingers to move and zoom · double-tap to reset",
            color = s.hint, size = 11.sp, maxLines = 2, modifier = Modifier.padding(top = 4.dp),
        )

        if (model != null) {
            // Size and triangles.
            val (w, d, hh) = model.size(if (model.isToolpath) emptySet() else hidden)
            Spacer(Modifier.height(8.dp))
            LcarsLabel("%.1f × %.1f × %.1f mm".format(w, d, hh), color = s.text, size = 17.sp, bold = true)
            LcarsLabel(
                if (model.isToolpath) "${model.toolpath!!.layers.layers.size} layers · ${"%,d".format(model.toolpath.layers.segmentCount)} lines"
                else "${"%,d".format(model.parts.withIndex().filter { it.index !in hidden }.sumOf { it.value.triangleCount })} triangles · ${model.parts.size} part${if (model.parts.size == 1) "" else "s"}",
                color = s.accent2, size = 13.sp,
            )
            if (w > 270f || d > 270f || hh > 256f) LcarsLabel("Bigger than the Q2C's build volume (270 × 270 × 256 mm)", color = s.alert, size = 12.sp, maxLines = 2)

            // 3MF plates.
            if (model.plateNames.size > 1) {
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    model.plateNames.forEachIndexed { i, n ->
                        dev.vantara.replicatorops.ui.lcars.LcarsChip(n, selected = i == model.plate) { vm.holoPlate(i) }
                    }
                }
            }

            // Show / hide parts or filaments.
            Spacer(Modifier.height(10.dp))
            LcarsLabel(if (model.isToolpath) "Filaments" else "Parts and colours", color = s.accent2, size = 14.sp)
            LcarsLabel("Tap to hide or show.", color = s.hint, size = 11.sp)
            Spacer(Modifier.height(4.dp))
            val keys: List<Int> = remember(model) {
                if (model.isToolpath) model.toolpath!!.layers.layers.flatMap { l -> l.tools.map { it.toInt() }.distinct() }.distinct().sorted()
                else model.parts.indices.toList()
            }
            val items: List<Pair<String, Long?>> =
                if (model.isToolpath) keys.map { "Filament ${it + 1}" to model.toolpath!!.colours.getOrNull(it) }
                else model.parts.map { (it.name + if (it.painted) " (painted)" else "") to it.color }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEachIndexed { i, (label, colour) ->
                    val key = keys[i]
                    val off = key in hidden
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).border(1.dp, if (off) s.dim else s.frameAlt, RoundedCornerShape(50))
                            .clickable { Chirp.tap(); hidden = if (off) hidden - key else hidden + key }
                            .alpha(if (off) 0.45f else 1f).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(16.dp).clip(CircleShape).background(colour?.let { Color(it) } ?: Color(0xFFFFCC66)))
                        Spacer(Modifier.width(6.dp))
                        LcarsLabel(label, color = s.text, size = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hidden.isNotEmpty()) LcarsButton("Show all", color = s.frameAlt, height = 36.dp) { hidden = emptySet() }
                if (!model.isToolpath) LcarsButton("Send to Slicer", color = s.accent, height = 36.dp, enabled = hidden.size < model.parts.size) {
                    vm.holoToSlicer(hidden)
                }
                LcarsButton("Close", color = s.nav[2], height = 36.dp) { vm.closeHolo() }
            }
        } else {
            Spacer(Modifier.height(10.dp))
            LcarsLabel("Opens STL, 3MF, OBJ (with its .mtl in a .zip), STEP, IGES and G-code, in their colours.",
                color = s.hint, size = 12.sp, maxLines = 3)
        }
    }

    if (choosingPrinterFile) PrinterFileDialog(vm, onPick = { choosingPrinterFile = false; vm.openHoloPrinterFile(it) }) { choosingPrinterFile = false }
}

/** The 3D view: meshes shaded in their colours, or a print's path in its filament colours. */
@Composable
private fun HoloView(model: HoloModel, hidden: Set<Int>, modifier: Modifier) {
    val s = LocalLcars.current
    val mesh = remember(model) {
        if (model.isToolpath) null else {
            val tris = Geometry.concat(model.parts.map { it.tris })
            val n = tris.size / 9
            val tint = IntArray(n); val front = BooleanArray(n)
            var t = 0
            for (p in model.parts) {
                val c = MeshRenderer.visible(p.color?.toInt() ?: MeshRenderer.GOLD)
                for (i in 0 until p.triangleCount) {
                    tint[t] = p.tint?.getOrNull(i)?.let { MeshRenderer.visible(it) } ?: c
                    front[t] = p.painted
                    t++
                }
            }
            MeshRenderer(tris, tint, front)
        }
    }
    val hiddenTris = remember(model, hidden) {
        if (model.isToolpath || hidden.isEmpty()) null else BooleanArray(model.triangleCount).also { a ->
            var t = 0
            model.parts.forEachIndexed { pi, p -> if (pi in hidden) a.fill(true, t, t + p.triangleCount); t += p.triangleCount }
        }
    }
    val path = remember(model) { model.toolpath?.let { ToolpathRenderer(it) } }
    var turn by remember(model) { mutableFloatStateOf(-0.6f) }
    var tilt by remember(model) { mutableFloatStateOf(0.95f) }
    var zoom by remember(model) { mutableFloatStateOf(1f) }
    var panX by remember(model) { mutableFloatStateOf(0f) }
    var panY by remember(model) { mutableFloatStateOf(0f) }
    var upTo by remember(model) { mutableIntStateOf((path?.layerCount ?: 1) - 1) }

    Column(modifier.background(Color.Black)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val density = LocalDensity.current
            val wPx = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
            val hPx = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1)
            val k = (900f / maxOf(wPx, hPx)).coerceAtMost(1f)
            val bw = (wPx * k).toInt().coerceAtLeast(1)
            val bh = (hPx * k).toInt().coerceAtLeast(1)
            val bitmap = remember(bw, bh) { Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888) }
            val image = remember(mesh, path, bitmap, turn, tilt, zoom, panX, panY, hiddenTris, hidden, upTo) {
                val c = Canvas(bitmap)
                if (path != null) path.draw(c, bw, bh, turn, tilt, zoom, panX * k, panY * k, upTo, hidden)
                else mesh?.draw(c, bw, bh, turn, tilt, zoom, MeshRenderer.GOLD, panX = panX * k, panY = panY * k, hidden = hiddenTris)
                bitmap.asImageBitmap()
            }
            Image(
                image, contentDescription = "Holo Viewer. Drag to turn, two fingers to move and zoom, double-tap to reset.",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
                    .pointerInput(model) {
                        // One finger turns and tilts; two move and zoom.
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val e = awaitPointerEvent()
                                val fingers = e.changes.count { it.pressed }
                                val pan = e.calculatePan()
                                if (fingers >= 2) {
                                    panX += pan.x; panY += pan.y
                                    zoom = (zoom * e.calculateZoom()).coerceIn(0.2f, 20f)
                                } else if (fingers == 1) {
                                    turn += pan.x / 220f
                                    tilt = (tilt - pan.y / 260f).coerceIn(0.05f, 1.55f)
                                }
                                e.changes.forEach { if (it.positionChanged()) it.consume() }
                            } while (e.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(model) {
                        detectTapGestures(onDoubleTap = { turn = -0.6f; tilt = 0.95f; zoom = 1f; panX = 0f; panY = 0f })
                    },
            )
        }
        if (path != null && path.layerCount > 1) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                LcarsLabel("Layer ${upTo + 1}/${path.layerCount} · %.2f mm".format(path.layerZ(upTo)), color = s.accent2, size = 12.sp, modifier = Modifier.width(150.dp))
                Slider(
                    value = upTo.toFloat(), onValueChange = { upTo = it.roundToInt() },
                    valueRange = 0f..(path.layerCount - 1).toFloat(), modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = s.accent, activeTrackColor = s.accent, inactiveTrackColor = s.dim),
                )
            }
        }
    }
}

/** Pick a file that's on the printer to view. */
@Composable
private fun PrinterFileDialog(vm: AppViewModel, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val s = LocalLcars.current
    val files by vm.files.collectAsState()
    val viewable = files.filter { HoloLoader.kindOf(it.name) != HoloLoader.Kind.UNKNOWN }.sortedByDescending { it.modified }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.Black,
        modifier = Modifier.border(2.dp, s.nav[1], RoundedCornerShape(24.dp)),
        title = { LcarsLabel("Printer files", color = s.nav[1], size = 20.sp, bold = true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (viewable.isEmpty()) LcarsLabel("No viewable files on the printer (or not connected).", color = s.hint, size = 13.sp, maxLines = 2)
                viewable.forEach { f ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { Chirp.tap(); onPick(f.path) }.padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LcarsLabel(f.name.removeSuffix(".3mf").removeSuffix(".gcode"), color = s.text, size = 14.sp, modifier = Modifier.weight(1f))
                        LcarsLabel("%.1f MB".format(f.size / 1_048_576.0), color = s.accent2, size = 12.sp)
                    }
                }
            }
        },
        confirmButton = { LcarsButton("Close", color = s.frameAlt) { onDismiss() } },
    )
}
