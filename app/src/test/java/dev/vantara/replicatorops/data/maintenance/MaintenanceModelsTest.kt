package dev.vantara.replicatorops.data.maintenance

import dev.vantara.replicatorops.data.HistoryJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaintenanceModelsTest {
    @Test
    fun taskBecomesDueSoonAtConfiguredWarningThreshold() {
        val data = PrinterMaintenanceData(
            accumulatedPrintSeconds = 8.5 * 3600.0,
            tasks = listOf(MaintenanceTask("plate", "Clean plate", 10.0, 2.0)),
        )
        val status = data.statuses().single()
        assertEquals(MaintenanceDueState.DUE_SOON, status.state)
        assertEquals(1.5, status.remainingHours, 0.0001)
    }

    @Test
    fun taskBecomesOverdueAfterInterval() {
        val data = PrinterMaintenanceData(
            accumulatedPrintSeconds = 12.0 * 3600.0,
            tasks = listOf(MaintenanceTask("plate", "Clean plate", 10.0, 2.0)),
        )
        assertEquals(MaintenanceDueState.OVERDUE, data.statuses().single().state)
    }

    @Test
    fun completingTaskResetsItsIntervalFromRecordedHourMeter() {
        val data = PrinterMaintenanceData(
            accumulatedPrintSeconds = 15.0 * 3600.0,
            tasks = listOf(MaintenanceTask("plate", "Clean plate", 10.0, 2.0)),
            records = listOf(MaintenanceRecord("r1", "plate", 12.0, 1L)),
        )
        val status = data.statuses().single()
        assertEquals(22.0, status.nextDueAtHours, 0.0001)
        assertEquals(MaintenanceDueState.OK, status.state)
        assertTrue(status.remainingHours > 0.0)
    }

    @Test
    fun activePrintTimeContributesToDueCalculation() {
        val data = PrinterMaintenanceData(
            accumulatedPrintSeconds = 9.0 * 3600.0,
            activeJobSeconds = 1.5 * 3600.0,
            tasks = listOf(MaintenanceTask("plate", "Clean plate", 10.0, 2.0)),
        )
        assertEquals(MaintenanceDueState.OVERDUE, data.statuses().single().state)
    }

    @Test
    fun repeatedHistorySyncDoesNotDoubleCountJobs() {
        val jobs = listOf(job("cube.gcode", 100.0, 3600.0), job("benchy.gcode", 200.0, 1800.0))
        val once = mergeMaintenanceHistory(PrinterMaintenanceData(), jobs, 1L)
        val twice = mergeMaintenanceHistory(once, jobs, 2L)
        assertEquals(5400.0, once.accumulatedPrintSeconds, 0.0001)
        assertEquals(5400.0, twice.accumulatedPrintSeconds, 0.0001)
    }

    @Test
    fun rollingHistoryWindowAddsNewJobsWithoutDroppingOldMeter() {
        val first = mergeMaintenanceHistory(
            PrinterMaintenanceData(),
            listOf(job("old.gcode", 100.0, 3600.0), job("newer.gcode", 200.0, 1800.0)),
            1L,
        )
        val nextWindow = mergeMaintenanceHistory(
            first,
            listOf(job("newer.gcode", 200.0, 1800.0), job("latest.gcode", 300.0, 900.0)),
            2L,
        )
        assertEquals(6300.0, nextWindow.accumulatedPrintSeconds, 0.0001)
        assertEquals(3, nextWindow.processedHistoryKeys.size)
    }

    @Test
    fun migrationDoesNotAddPreviouslyCountedLegacyHistoryTwice() {
        val legacy = PrinterMaintenanceData(accumulatedPrintSeconds = 5400.0)
        val migrated = mergeMaintenanceHistory(
            legacy,
            listOf(job("cube.gcode", 100.0, 3600.0), job("benchy.gcode", 200.0, 1800.0)),
            3L,
        )
        assertEquals(5400.0, migrated.accumulatedPrintSeconds, 0.0001)
        assertEquals(2, migrated.processedHistoryKeys.size)
    }

    private fun job(filename: String, start: Double, duration: Double) = HistoryJob(
        filename = filename,
        status = "completed",
        startTime = start,
        printDuration = duration,
        filamentUsedMm = 0.0,
        filamentType = null,
    )
}
