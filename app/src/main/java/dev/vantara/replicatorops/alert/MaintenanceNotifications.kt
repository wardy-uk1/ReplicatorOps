package dev.vantara.replicatorops.alert

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.vantara.replicatorops.MainActivity
import dev.vantara.replicatorops.data.NotificationIcon
import dev.vantara.replicatorops.data.Prefs
import dev.vantara.replicatorops.data.maintenance.MaintenanceDueState
import dev.vantara.replicatorops.data.maintenance.PrinterMaintenanceData
import dev.vantara.replicatorops.data.maintenance.statuses

/** Posts one reminder when a task enters a new due state for a given printer. */
class MaintenanceNotifications(private val context: Context) {
    private val statePrefs = context.getSharedPreferences("maintenance_notification_states", Context.MODE_PRIVATE)

    fun update(printerId: Long, data: PrinterMaintenanceData) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Printer maintenance", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Print-hour based maintenance reminders"
                }
            )
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val activeKeys = mutableSetOf<String>()
        data.statuses().forEach { status ->
            val key = "$printerId:${status.task.id}"
            val state = status.state
            val previous = statePrefs.getString(key, MaintenanceDueState.OK.name)
            if (state == MaintenanceDueState.OK) {
                statePrefs.edit().putString(key, state.name).apply()
                NotificationManagerCompat.from(context).cancel(notificationId(key))
                return@forEach
            }
            activeKeys += key
            if (previous != state.name) {
                val remaining = status.remainingHours
                val message = when (state) {
                    MaintenanceDueState.DUE_SOON -> "%.1f print hours until maintenance is due".format(remaining)
                    MaintenanceDueState.DUE -> "Maintenance is due now"
                    MaintenanceDueState.OVERDUE -> "%.1f print hours overdue".format(-remaining)
                    MaintenanceDueState.OK -> ""
                }
                val open = PendingIntent.getActivity(
                    context,
                    notificationId(key),
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val title = when (state) {
                    MaintenanceDueState.DUE_SOON -> "Maintenance coming up: ${status.task.title}"
                    MaintenanceDueState.DUE -> "Maintenance due: ${status.task.title}"
                    MaintenanceDueState.OVERDUE -> "Maintenance overdue: ${status.task.title}"
                    MaintenanceDueState.OK -> return@forEach
                }
                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(NotificationIcon.of(Prefs(context).notificationIcon).res)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText("$message. Open Replicator Ops to view the checklist and record the service."))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .build()
                NotificationManagerCompat.from(context).notify(notificationId(key), notification)
                statePrefs.edit().putString(key, state.name).apply()
            }
        }
    }

    private fun notificationId(key: String): Int = key.hashCode().let { if (it == Int.MIN_VALUE) 1 else kotlin.math.abs(it) }
    companion object { private const val CHANNEL_ID = "printer_maintenance" }
}
