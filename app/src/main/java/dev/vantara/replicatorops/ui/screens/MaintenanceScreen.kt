package dev.vantara.replicatorops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vantara.replicatorops.data.maintenance.MaintenanceDueState
import dev.vantara.replicatorops.data.maintenance.statuses
import dev.vantara.replicatorops.data.maintenance.totalPrintSeconds
import dev.vantara.replicatorops.ui.AppViewModel
import dev.vantara.replicatorops.ui.lcars.LcarsButton
import dev.vantara.replicatorops.ui.lcars.LcarsLabel
import dev.vantara.replicatorops.ui.lcars.LcarsSectionHeader
import dev.vantara.replicatorops.ui.lcars.LocalLcars

/** Print-hour based maintenance checklist and service history. */
@Composable
fun MaintenanceScreen(vm: AppViewModel) {
    val s = LocalLcars.current
    val data by vm.maintenance.collectAsState()
    var selectedTask by remember { mutableStateOf<String?>(null) }
    var editingTask by remember { mutableStateOf<String?>(null) }
    var intervalText by remember { mutableStateOf("") }
    var warningText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val hours = data.totalPrintSeconds / 3600.0
    val statuses = data.statuses()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
        BackLink("Status") { vm.back() }
        LcarsSectionHeader("Maintenance", color = s.nav[2])
        LcarsLabel("ACCUMULATED PRINT TIME", color = s.accent2, size = 12.sp)
        LcarsLabel("%.1f HOURS".format(hours), color = s.accent, size = 30.sp, bold = true)
        LcarsLabel("Meter is based on Moonraker print history and the current active print.", color = s.hint, size = 12.sp, maxLines = 3)

        LcarsSectionHeader("Service checklist", color = s.frame)
        statuses.forEach { item ->
            val colour = when (item.state) {
                MaintenanceDueState.OK -> s.accent
                MaintenanceDueState.DUE_SOON -> s.nav[2]
                MaintenanceDueState.DUE -> s.accent2
                MaintenanceDueState.OVERDUE -> s.alert
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LcarsLabel(item.task.title, color = s.text, size = 15.sp, modifier = Modifier.weight(1f))
                    LcarsLabel(item.state.name.replace('_', ' '), color = colour, size = 11.sp, bold = true)
                }
                LcarsLabel(
                    if (item.remainingHours >= 0) "%.1f h remaining · every %.0f h".format(item.remainingHours, item.task.intervalHours)
                    else "%.1f h overdue · every %.0f h".format(-item.remainingHours, item.task.intervalHours),
                    color = s.accent2, size = 12.sp,
                )
                if (item.task.guidance.isNotBlank()) LcarsLabel(item.task.guidance, color = s.hint, size = 11.sp, maxLines = 3)
                Spacer(Modifier.height(5.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LcarsButton("Mark complete", color = colour, modifier = Modifier.weight(1f), height = 34.dp) {
                        selectedTask = item.task.id
                        notes = ""
                    }
                    LcarsButton("Edit interval", color = s.frameAlt, modifier = Modifier.weight(1f), height = 34.dp) {
                        editingTask = item.task.id
                        intervalText = item.task.intervalHours.toString()
                        warningText = item.task.warningHours.toString()
                    }
                }
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(s.dim))
        }

        LcarsSectionHeader("Service history", color = s.frame)
        if (data.records.isEmpty()) LcarsLabel("No maintenance recorded yet.", color = s.hint, size = 13.sp)
        data.records.sortedByDescending { it.completedAtEpochMs }.forEach { record ->
            val title = data.tasks.firstOrNull { it.id == record.taskId }?.title ?: record.taskId
            LcarsLabel(title, color = s.text, size = 14.sp)
            LcarsLabel("%.1f print hours · %s".format(record.completedAtHours, java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale.UK).format(java.util.Date(record.completedAtEpochMs))), color = s.accent2, size = 11.sp)
            if (record.notes.isNotBlank()) LcarsLabel(record.notes, color = s.hint, size = 12.sp, maxLines = 3)
            Spacer(Modifier.height(8.dp))
        }
        LcarsLabel("Intervals are editable guidance, not official QIDI service intervals. Follow model-specific manufacturer instructions.", color = s.hint, size = 11.sp, maxLines = 4)
    }

    val editing = data.tasks.firstOrNull { it.id == editingTask }
    if (editing != null) {
        val interval = intervalText.toDoubleOrNull()
        val warning = warningText.toDoubleOrNull()
        val valid = interval != null && interval > 0.0 && warning != null && warning >= 0.0 && warning <= interval
        AlertDialog(
            onDismissRequest = { editingTask = null },
            containerColor = Color.Black,
            title = { LcarsLabel("Maintenance interval", color = s.nav[2], size = 20.sp, bold = true) },
            text = {
                Column {
                    LcarsLabel(editing.title, color = s.text, size = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = intervalText,
                        onValueChange = { intervalText = it },
                        label = { LcarsLabel("Repeat every (print hours)", color = s.accent2, size = 12.sp) },
                        singleLine = true,
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = warningText,
                        onValueChange = { warningText = it },
                        label = { LcarsLabel("Warn this many hours before", color = s.accent2, size = 12.sp) },
                        singleLine = true,
                    )
                    if (!valid) LcarsLabel("Enter a positive interval and a warning between zero and the interval.", color = s.alert, size = 11.sp, maxLines = 3)
                }
            },
            confirmButton = {
                LcarsButton("Save", color = s.accent, enabled = valid) {
                    vm.updateMaintenanceTask(editing.copy(intervalHours = interval!!, warningHours = warning!!))
                    editingTask = null
                }
            },
            dismissButton = { LcarsButton("Cancel", color = s.frameAlt) { editingTask = null } },
        )
    }

    val task = data.tasks.firstOrNull { it.id == selectedTask }
    if (task != null) {
        AlertDialog(
            onDismissRequest = { selectedTask = null },
            containerColor = Color.Black,
            title = { LcarsLabel("Confirm maintenance", color = s.nav[2], size = 20.sp, bold = true) },
            text = {
                Column {
                    LcarsLabel("Record “${task.title}” as completed at %.1f print hours?".format(hours), color = s.text, size = 14.sp, maxLines = 4)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { LcarsLabel("Notes (optional)", color = s.accent2, size = 12.sp) })
                }
            },
            confirmButton = { LcarsButton("Confirm", color = s.accent) { vm.completeMaintenanceTask(task.id, notes); selectedTask = null } },
            dismissButton = { LcarsButton("Cancel", color = s.frameAlt) { selectedTask = null } },
        )
    }
}
