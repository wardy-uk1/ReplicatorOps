package dev.vantara.replicatorops.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.vantara.replicatorops.ui.AppViewModel
import dev.vantara.replicatorops.ui.lcars.Chirp
import dev.vantara.replicatorops.ui.lcars.LcarsButton
import dev.vantara.replicatorops.ui.lcars.LcarsChip
import dev.vantara.replicatorops.ui.lcars.LcarsLabel
import dev.vantara.replicatorops.ui.lcars.LcarsSectionHeader
import dev.vantara.replicatorops.ui.lcars.LocalLcars
import dev.vantara.replicatorops.ui.lcars.styleFor
import dev.vantara.replicatorops.wallpaper.DisplayMatrix
import dev.vantara.replicatorops.wallpaper.DisplayMatrixArt
import dev.vantara.replicatorops.wallpaper.MatrixKind
import dev.vantara.replicatorops.wallpaper.MatrixOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class MatrixTarget(val label: String) { HOME("Home screen set"), LOCK("Lock screen set"), BOTH("Home and lock screen set"), GALLERY("Saved to Pictures › Replicator Ops") }

/** Display Matrix: LCARS wallpaper and lock screen, drawn for this exact screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisplayMatrixScreen(vm: AppViewModel) {
    val s = LocalLcars.current
    val context = LocalContext.current
    val prefs = vm.prefs
    val appStyle by vm.style.collectAsState()
    val printer by vm.activePrinter.collectAsState()
    val scope = rememberCoroutineScope()

    var styleId by remember { mutableStateOf(prefs.matrixStyle ?: appStyle.id) }
    var grids by remember { mutableStateOf(prefs.matrixGrids) }
    var readouts by remember { mutableStateOf(prefs.matrixReadouts) }
    var showName by remember { mutableStateOf(prefs.matrixName) }
    var busy by remember { mutableStateOf(false) }

    val name = printer?.name?.takeIf { it.isNotBlank() }
    val options = MatrixOptions(grids, readouts, if (showName) name else null)
    val style = styleFor(styleId)
    val size = remember { DisplayMatrix.targetSize(context) }
    val typeface = remember { DisplayMatrix.typeface(context) }

    // Small previews, same shape as the screen.
    val previewW = 480
    val previewH = (previewW * size.second.toFloat() / size.first).toInt().coerceAtLeast(1)
    val home by produceState<Bitmap?>(null, styleId, options) {
        value = withContext(Dispatchers.Default) {
            DisplayMatrixArt.render(previewW, previewH, style, MatrixKind.HOME, options, typeface)
        }
    }
    val lock by produceState<Bitmap?>(null, styleId, options) {
        value = withContext(Dispatchers.Default) {
            DisplayMatrixArt.render(previewW, previewH, style, MatrixKind.LOCK, options, typeface)
        }
    }

    fun engage(target: MatrixTarget) {
        if (busy) return
        busy = true
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.Default) {
                    val (w, h) = size
                    val homeArt = if (target != MatrixTarget.LOCK) DisplayMatrixArt.render(w, h, style, MatrixKind.HOME, options, typeface) else null
                    val lockArt = if (target != MatrixTarget.HOME) DisplayMatrixArt.render(w, h, style, MatrixKind.LOCK, options, typeface) else null
                    withContext(Dispatchers.IO) {
                        if (target == MatrixTarget.GALLERY) {
                            val tag = "${style.name.lowercase().replace(' ', '-')}-${w}x$h"
                            homeArt?.let { DisplayMatrix.saveToGallery(context, it, "replicator-ops-wallpaper-$tag") }
                            lockArt?.let { DisplayMatrix.saveToGallery(context, it, "replicator-ops-lockscreen-$tag") }
                        } else {
                            DisplayMatrix.apply(context, homeArt, lockArt)
                        }
                    }
                    homeArt?.recycle()
                    lockArt?.recycle()
                }
            }
            busy = false
            result.onSuccess {
                Chirp.confirm()
                var msg = target.label
                if (target != MatrixTarget.HOME && target != MatrixTarget.GALLERY && DisplayMatrix.ownLockScreen) {
                    msg += ". If the lock screen didn't change, use Save to gallery"
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }.onFailure {
                Chirp.deny()
                Toast.makeText(context, "Unable to comply: ${it.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) engage(MatrixTarget.GALLERY)
        else Toast.makeText(context, "Storage permission is needed to save to the gallery", Toast.LENGTH_LONG).show()
    }
    fun saveToGallery() {
        val needs = DisplayMatrix.galleryNeedsPermission &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (needs) storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else engage(MatrixTarget.GALLERY)
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        LcarsSectionHeader("Display Matrix", color = s.nav[1])
        LcarsLabel(
            "LCARS wallpaper and lock screen, drawn for this screen (${size.first} × ${size.second}). " +
                "The lock screen keeps the top clear for the clock.",
            color = s.hint, size = 12.sp, maxLines = 3,
        )

        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        ) {
            Preview("Home screen", home, size, Modifier.weight(1f))
            Preview("Lock screen", lock, size, Modifier.weight(1f))
        }

        LcarsSectionHeader("Style", color = s.frameAlt)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("24" to "24th Century", "25" to "25th Century").forEach { (id, label) ->
                LcarsChip(label, selected = styleId == id) { styleId = id; prefs.matrixStyle = id }
            }
        }

        LcarsSectionHeader("Options", color = s.frameAlt)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LcarsChip("Number grids", selected = grids) { grids = !grids; prefs.matrixGrids = grids }
            LcarsChip("Readouts", selected = readouts) { readouts = !readouts; prefs.matrixReadouts = readouts }
            if (name != null) {
                LcarsChip("Printer name", selected = showName) { showName = !showName; prefs.matrixName = showName }
            }
        }
        if (name == null) LcarsLabel("Add a printer in Config to put its name on the wallpaper.", color = s.hint, size = 12.sp, maxLines = 2)

        LcarsSectionHeader("Engage", color = s.accent)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LcarsButton("Set home", color = s.nav[0], enabled = !busy) { engage(MatrixTarget.HOME) }
            LcarsButton("Set lock", color = s.nav[1], enabled = !busy) { engage(MatrixTarget.LOCK) }
            LcarsButton("Set both", color = s.accent, enabled = !busy) { engage(MatrixTarget.BOTH) }
            LcarsButton("Save to gallery", color = s.nav[3], enabled = !busy) { saveToGallery() }
        }
        Spacer(Modifier.height(6.dp))
        if (busy) LcarsLabel("Rendering…", color = s.accent, size = 13.sp)
        if (DisplayMatrix.ownLockScreen) {
            LcarsLabel(
                "Xiaomi phones can keep their own lock screen. If it doesn't change, use Save to gallery, " +
                    "then set it from the Themes app or Settings › Wallpaper.",
                color = s.hint, size = 12.sp, maxLines = 4,
            )
        }
        LcarsLabel(
            "The stardate on the wallpaper is the day you set it. Set it again any time to update it.",
            color = s.hint, size = 12.sp, maxLines = 3,
        )
    }
}

@Composable
private fun Preview(label: String, bitmap: Bitmap?, size: Pair<Int, Int>, modifier: Modifier) {
    val s = LocalLcars.current
    Column(modifier.widthIn(max = 260.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(size.first.toFloat() / size.second)
                .clip(RoundedCornerShape(10.dp))
                .border(2.dp, s.frameAlt, RoundedCornerShape(10.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), contentDescription = label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth())
            } else {
                LcarsLabel("Rendering…", color = s.hint, size = 12.sp)
            }
        }
        LcarsLabel(label, color = s.text, size = 13.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
