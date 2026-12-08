package dev.vantara.replicatorops.data.maintenance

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
}
