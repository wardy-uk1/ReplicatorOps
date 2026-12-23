package dev.vantara.replicatorops.ui

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import dev.vantara.replicatorops.data.Prefs
import java.lang.ref.WeakReference

/**
 * PADD mode turns a spare tablet into a dedicated Replicator console:
 *  - The screen stays on while the app is open.
 *  - The app pins itself (screen pinning) once each time it starts.
 *    Hold Back + Overview to unpin.
 */
object PaddMode {
    /** Pin is requested once per app start, so unpinning by hand sticks until the next start. */
    private var askedToPin = false
    private var current: WeakReference<Activity>? = null

    fun isOn(context: Context) = Prefs(context).paddMode

    fun setOn(context: Context, on: Boolean) {
        Prefs(context).paddMode = on
        if (on) askedToPin = false
        context.findActivity()?.let { apply(it) }
    }

    fun isPinned(activity: Activity): Boolean =
        activity.getSystemService(ActivityManager::class.java)?.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

    /** Called from MainActivity.onResume, and whenever the switch changes. */
    fun apply(activity: Activity) {
        current = WeakReference(activity)
        if (isOn(activity)) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (!askedToPin && !isPinned(activity)) {
                askedToPin = true
                runCatching { activity.startLockTask() }
            }
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (isPinned(activity)) runCatching { activity.stopLockTask() }
        }
    }

    /** Re-pins now (the "Pin now" button). */
    fun pinNow(activity: Activity) {
        askedToPin = true
        runCatching { activity.startLockTask() }
    }

    /**
     * A pinned app can't open Android's package installer, so Starbase Uplink unpins
     * first. The updated app re-pins itself when it next starts.
     */
    fun unpinForUpdate() {
        val a = current?.get() ?: return
        if (isPinned(a)) runCatching { a.stopLockTask() }
    }
}

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
