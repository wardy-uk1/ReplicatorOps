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
     * Rebuild the durable meter from Moonraker's complete job history. Replacing rather than
     * incrementing makes repeated syncs idempotent and prevents double-counting.
     */
    fun reconcileHistory(printerId: Long, jobs: List<HistoryJob>, syncedAtEpochMs: Long = System.currentTimeMillis()) {
        val seconds = jobs.asSequence()
            .filter { it.status.lowercase() in setOf("completed", "cancelled", "error") }
            .filter { it.startTime > 0.0 && it.printDuration > 0.0 }
            .distinctBy { jobKey(it) }
            .sumOf { it.printDuration }
        val old = load(printerId)
        save(printerId, old.copy(
            accumulatedPrintSeconds = seconds,
            lastHistorySyncEpochMs = syncedAtEpochMs,
        ))
    }

    /** Live Klipper print_duration is elapsed active-print time; paused time is not added. */
    fun updateLiveJob(printerId: Long, filename: String?, startEpochSeconds: Double?, printSeconds: Double) {
        val old = load(printerId)
        val key = if (filename != null && startEpochSeconds != null && startEpochSeconds > 0.0)
            "${filename.lowercase()}@${startEpochSeconds.toLong()}" else null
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
    private fun jobKey(job: HistoryJob) =
        "${job.filename.lowercase()}@${job.startTime}@${job.printDuration}"
}

val PrinterMaintenanceData.totalPrintSeconds: Double
    get() = accumulatedPrintSeconds + activeJobSeconds
