package dev.vantara.replicatorops.data.maintenance

import dev.vantara.replicatorops.data.HistoryJob
import kotlinx.serialization.Serializable

/** User-editable maintenance interval. Intervals are guidance, not manufacturer service instructions. */
@Serializable
data class MaintenanceTask(
    val id: String,
    val title: String,
    val intervalHours: Double,
    val warningHours: Double = 2.0,
    val guidance: String = "",
    val enabled: Boolean = true,
)

/** A completed maintenance action, recorded against the printer's hour meter. */
@Serializable
data class MaintenanceRecord(
    val id: String,
    val taskId: String,
    val completedAtHours: Double,
    val completedAtEpochMs: Long,
    val notes: String = "",
)

/** Persistent data is isolated by fleet profile ID. */
@Serializable
data class PrinterMaintenanceData(
    val accumulatedPrintSeconds: Double = 0.0,
    val lastHistorySyncEpochMs: Long = 0L,
    val tasks: List<MaintenanceTask> = defaultMaintenanceTasks(),
    val records: List<MaintenanceRecord> = emptyList(),
    val activeJobKey: String? = null,
    val activeJobSeconds: Double = 0.0,
    /** Fingerprints already included in the durable meter, retained across rolling history windows. */
    val processedHistoryKeys: Set<String> = emptySet(),
)

fun defaultMaintenanceTasks() = listOf(
    MaintenanceTask("build_plate", "Clean build plate", 10.0, 2.0, "Clean using the plate manufacturer's recommended method."),
    MaintenanceTask("nozzle", "Inspect nozzle", 25.0, 3.0, "Check for wear, damage and residue."),
    MaintenanceTask("belts", "Inspect belts and tension", 100.0, 10.0, "Inspect for wear and check tension against model-specific guidance."),
    MaintenanceTask("hotend", "Inspect hotend and extruder", 150.0, 10.0, "Check for wear, looseness and filament debris."),
    MaintenanceTask("z_axis", "Check Z-axis and lubrication", 200.0, 15.0, "Follow the printer manufacturer's model-specific lubrication instructions."),
    MaintenanceTask("air_paths", "Inspect fans and air paths", 250.0, 20.0, "Check that fans and air paths are clear."),
    MaintenanceTask("general", "General printer inspection", 500.0, 25.0, "Inspect cables, fasteners and moving parts."),
)

enum class MaintenanceDueState { OK, DUE_SOON, DUE, OVERDUE }

data class MaintenanceTaskStatus(
    val task: MaintenanceTask,
    val lastCompletedAtHours: Double,
    val nextDueAtHours: Double,
    val remainingHours: Double,
    val state: MaintenanceDueState,
)

/**
 * Merge a Moonraker history window incrementally. A rolling/capped history response must never
 * replace the lifetime meter with a smaller partial sum. Fingerprints make overlapping pages
 * idempotent, including when old jobs fall out of Moonraker's retained history window.
 */
fun mergeMaintenanceHistory(old: PrinterMaintenanceData, jobs: List<HistoryJob>, syncedAtEpochMs: Long): PrinterMaintenanceData {
    val eligible = jobs.filter {
        it.status.lowercase() !in setOf("in_progress", "printing") &&
            it.startTime > 0.0 && it.printDuration > 0.0
    }
    val unique = eligible.distinctBy(::maintenanceHistoryKey)
    val incomingKeys = unique.map(::maintenanceHistoryKey).toSet()

    // Backward-compatible migration: existing installations may already have a non-zero
    // accumulated meter but no fingerprint set. Seed fingerprints without adding that history twice.
    if (old.processedHistoryKeys.isEmpty() && old.accumulatedPrintSeconds > 0.0) {
        val historyTotal = unique.sumOf { it.printDuration }
        return old.copy(
            accumulatedPrintSeconds = maxOf(old.accumulatedPrintSeconds, historyTotal),
            processedHistoryKeys = incomingKeys,
            lastHistorySyncEpochMs = syncedAtEpochMs,
        )
    }

    val unseen = unique.filter { maintenanceHistoryKey(it) !in old.processedHistoryKeys }
    return old.copy(
        accumulatedPrintSeconds = old.accumulatedPrintSeconds + unseen.sumOf { it.printDuration },
        processedHistoryKeys = old.processedHistoryKeys + incomingKeys,
        lastHistorySyncEpochMs = syncedAtEpochMs,
    )
}

private fun maintenanceHistoryKey(job: HistoryJob) =
    "${job.filename.lowercase()}@${job.startTime}@${job.printDuration}"

fun PrinterMaintenanceData.statuses(): List<MaintenanceTaskStatus> {
    val hours = totalPrintSeconds / 3600.0
    return tasks.filter { it.enabled }.map { task ->
        val last = records.filter { it.taskId == task.id }.maxOfOrNull { it.completedAtHours } ?: 0.0
        val due = last + task.intervalHours
        val remaining = due - hours
        val state = when {
            remaining < 0.0 -> MaintenanceDueState.OVERDUE
            remaining <= 0.0001 -> MaintenanceDueState.DUE
            remaining <= task.warningHours -> MaintenanceDueState.DUE_SOON
            else -> MaintenanceDueState.OK
        }
        MaintenanceTaskStatus(task, last, due, remaining, state)
    }
}
