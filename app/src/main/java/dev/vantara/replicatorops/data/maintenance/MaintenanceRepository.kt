package dev.vantara.replicatorops.data.maintenance

import android.content.Context
import dev.vantara.replicatorops.data.HistoryJob
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Small persistent store for maintenance state. The fleet profile ID is part of every key,
 * so switching printers never mixes hour meters or service records.
 */
class MaintenanceRepository(context: Context) {
    private val prefs = context.getSharedPreferences("replicatorops_maintenance", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun load(printerId: Long): PrinterMaintenanceData {
        val raw = prefs.getString(key(printerId), null) ?: return PrinterMaintenanceData()
        return runCatching { json.decodeFromString<PrinterMaintenanceData>(raw) }
            .getOrDefault(PrinterMaintenanceData())
    }

    fun save(printerId: Long, data: PrinterMaintenanceData) {
        prefs.edit().putString(key(printerId), json.encodeToString(data)).apply()
    }

    /**
     * Merge the current Moonraker history window. This is incremental and idempotent: jobs
     * already counted remain remembered even after Moonraker rotates them out of its history.
     */
    fun reconcileHistory(printerId: Long, jobs: List<HistoryJob>, syncedAtEpochMs: Long = System.currentTimeMillis()) {
        save(printerId, mergeMaintenanceHistory(load(printerId), jobs, syncedAtEpochMs))
    }

    /** Live Klipper print_duration is elapsed active-print time; paused time is not added. */
    fun updateLiveJob(printerId: Long, filename: String?, printSeconds: Double) {
        val old = load(printerId)
        val key = filename?.takeIf { it.isNotBlank() }?.lowercase()
        save(printerId, old.copy(
            activeJobKey = key,
            activeJobSeconds = if (key == null) 0.0 else printSeconds.coerceAtLeast(0.0),
        ))
    }

    fun clearLiveJob(printerId: Long) {
        val old = load(printerId)
        save(printerId, old.copy(activeJobKey = null, activeJobSeconds = 0.0))
    }

    fun completeTask(printerId: Long, taskId: String, notes: String = ""): MaintenanceRecord {
        val old = load(printerId)
        val record = MaintenanceRecord(
            id = UUID.randomUUID().toString(),
            taskId = taskId,
            completedAtHours = old.totalPrintSeconds / 3600.0,
            completedAtEpochMs = System.currentTimeMillis(),
            notes = notes.trim(),
        )
        save(printerId, old.copy(records = old.records + record))
        return record
    }

    fun updateTask(printerId: Long, task: MaintenanceTask) {
        val old = load(printerId)
        val updated = if (old.tasks.any { it.id == task.id }) {
            old.tasks.map { if (it.id == task.id) task else it }
        } else old.tasks + task
        save(printerId, old.copy(tasks = updated))
    }

    private fun key(printerId: Long) = "printer_$printerId"
}

val PrinterMaintenanceData.totalPrintSeconds: Double
    get() = accumulatedPrintSeconds + activeJobSeconds
