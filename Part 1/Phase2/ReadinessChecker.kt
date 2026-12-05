package com.fleetpoc.test

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** GREEN = the app can see the setting is OK. RED = the app can see it is NOT OK. */
enum class ReadyState { GREEN, RED }

/**
 * One line of the Readiness screen.
 * required = false means "fallback": we still try to turn it green, but see PHASE2_GUIDE.md for how it is judged.
 */
data class ReadinessItem(
    val id: String,
    val label: String,
    val state: ReadyState,
    val detail: String,
    val required: Boolean
)

/**
 * Phase 2: reads the current state of every permission/setting the final agent is expected to need.
 * Every check below is THEORETICAL until you test it on your phones (that is part of this phase).
 * Nothing here changes any setting. It only reads.
 */
object ReadinessChecker {

    const val ID_PHONE = "phone_calls"
    const val ID_NOTIF = "notifications"
    const val ID_ALARM = "exact_alarms"
    const val ID_BATTERY = "battery_unrestricted"
    const val ID_BGDATA = "background_data"
    const val ID_USAGE = "usage_access"
    const val ID_OVERLAY = "display_over_apps"

    val PHONE_PERMISSIONS: Array<String> = arrayOf(
        Manifest.permission.CALL_PHONE,
        Manifest.permission.ANSWER_PHONE_CALLS,
        Manifest.permission.READ_PHONE_STATE
    )

    fun check(context: Context): List<ReadinessItem> = listOf(
        phoneCalls(context),
        notifications(context),
        exactAlarms(context),
        batteryUnrestricted(context),
        backgroundData(context),
        usageAccess(context),
        displayOverApps(context)
    )

    private fun granted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun phoneCalls(context: Context): ReadinessItem {
        val parts = PHONE_PERMISSIONS.map {
            it.substringAfterLast('.') + "=" + if (granted(context, it)) "granted" else "DENIED"
        }
        val ok = PHONE_PERMISSIONS.all { granted(context, it) }
        return ReadinessItem(
            ID_PHONE, "Phone-call permissions",
            if (ok) ReadyState.GREEN else ReadyState.RED,
            parts.joinToString(", "), true
        )
    }

    private fun notifications(context: Context): ReadinessItem {
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val runtime = if (Build.VERSION.SDK_INT >= 33) {
            " (POST_NOTIFICATIONS " + (if (granted(context, Manifest.permission.POST_NOTIFICATIONS)) "granted" else "DENIED") + ")"
        } else ""
        return ReadinessItem(
            ID_NOTIF, "Notifications",
            if (enabled) ReadyState.GREEN else ReadyState.RED,
            "areNotificationsEnabled=$enabled$runtime", true
        )
    }

    private fun exactAlarms(context: Context): ReadinessItem {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val ok = am.canScheduleExactAlarms()
        return ReadinessItem(
            ID_ALARM, "Exact alarms (Alarms & reminders)",
            if (ok) ReadyState.GREEN else ReadyState.RED,
            "canScheduleExactAlarms=$ok", true
        )
    }

    private fun batteryUnrestricted(context: Context): ReadinessItem {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val ok = pm.isIgnoringBatteryOptimizations(context.packageName)
        return ReadinessItem(
            ID_BATTERY, "Battery unrestricted",
            if (ok) ReadyState.GREEN else ReadyState.RED,
            "isIgnoringBatteryOptimizations=$ok (brand-specific layers are NOT visible here)", true
        )
    }

    private fun backgroundData(context: Context): ReadinessItem {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val status = cm.restrictBackgroundStatus
        val (ok, text) = when (status) {
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED -> Pair(true, "Data Saver off")
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> Pair(true, "Data Saver on, this app is allowed")
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> Pair(false, "background data BLOCKED for this app")
            else -> Pair(false, "unknown status $status")
        }
        return ReadinessItem(
            ID_BGDATA, "Background data",
            if (ok) ReadyState.GREEN else ReadyState.RED,
            "restrictBackgroundStatus=$status ($text)", true
        )
    }

    private fun usageAccess(context: Context): ReadinessItem {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
        )
        val ok = mode == AppOpsManager.MODE_ALLOWED ||
            (mode == AppOpsManager.MODE_DEFAULT && granted(context, Manifest.permission.PACKAGE_USAGE_STATS))
        return ReadinessItem(
            ID_USAGE, "Usage access",
            if (ok) ReadyState.GREEN else ReadyState.RED,
            "appOpMode=$mode (0 = allowed)", true
        )
    }

    private fun displayOverApps(context: Context): ReadinessItem {
        val ok = Settings.canDrawOverlays(context)
        return ReadinessItem(
            ID_OVERLAY, "Display over other apps (fallback)",
            if (ok) ReadyState.GREEN else ReadyState.RED,
            "canDrawOverlays=$ok", false
        )
    }
}
