package dev.vantara.replicatorops.ui

import android.app.Activity
import android.app.ActivityManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import dev.vantara.replicatorops.data.Prefs
import java.lang.ref.WeakReference

/**
 * PADD mode turns a spare tablet into a dedicated Replicator console:
 *  - Replicator Ops can be chosen as the home screen, so it opens when the tablet boots
 *    and the Home button always comes back to it (the PaddHome alias in the manifest,
 *    which stays disabled unless PADD mode is on, so phones are never affected).
 *  - The screen stays on while the app is open.
 *  - Once it is the home screen, the app pins itself (screen pinning) once each time it starts.
 *    Hold Back + Overview to unpin.
 */
object PaddMode {
    private const val ALIAS = "dev.vantara.replicatorops.PaddHome"

    /** Pin is requested once per app start, so unpinning by hand sticks until the next boot. */
    private var askedToPin = false
    private var current: WeakReference<Activity>? = null

    private fun alias(context: Context) = ComponentName(context.packageName, ALIAS)

    fun isOn(context: Context) = Prefs(context).paddMode

    fun setOn(context: Context, on: Boolean) {
        Prefs(context).paddMode = on
        syncAlias(context, on)
        if (on) askedToPin = false
        context.findActivity()?.let { apply(it) }
    }

    /** Makes the home-screen entry match the switch (and repairs it if Android reset it). */
    fun syncAlias(context: Context, on: Boolean) {
        val want = if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val pm = context.packageManager
        if (pm.getComponentEnabledSetting(alias(context)) != want)
            runCatching { pm.setComponentEnabledSetting(alias(context), want, PackageManager.DONT_KILL_APP) }
    }

    /** For the Config readout: is the home entry switched on, and which apps can be home. */
    fun homeEntryOn(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(alias(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    fun homeCandidates(context: Context): List<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.queryIntentActivities(home, 0).map { it.activityInfo.packageName }.distinct()
    }

    /** True when Android will open Replicator Ops for the Home button and at boot. */
    fun isHomeApp(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == context.packageName
    }

    /** Opens Android's "choose home app" prompt, or the Default apps screen as a fallback. */
    fun chooseHome(activity: Activity) {
        if (isPinned(activity)) runCatching { activity.stopLockTask() }
        val role = if (Build.VERSION.SDK_INT >= 29) activity.getSystemService(RoleManager::class.java) else null
        val intent = if (role != null && role.isRoleAvailable(RoleManager.ROLE_HOME))
            role.createRequestRoleIntent(RoleManager.ROLE_HOME)
        else Intent(Settings.ACTION_HOME_SETTINGS)
        runCatching { activity.startActivity(intent) }
            .onFailure { runCatching { activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } }
    }

    fun isPinned(activity: Activity): Boolean =
        activity.getSystemService(ActivityManager::class.java)?.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

    /** Called from MainActivity.onResume, and whenever the switch changes. */
    fun apply(activity: Activity) {
        current = WeakReference(activity)
        val on = isOn(activity)
        syncAlias(activity, on)
        if (on) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            // Only pin once we're the home screen: a pinned app can't open the home-app chooser.
            if (!askedToPin && !isPinned(activity) && isHomeApp(activity)) {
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
