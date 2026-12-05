package com.fleetpoc.test

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Phase 2: opens the Android settings page that fixes one Readiness item.
 * Android phones differ, so each item tries the most direct page first and falls back to a more general one.
 * open() returns the name of the page that really opened, so the log shows it.
 */
object SettingsLinks {

    fun open(activity: Activity, id: String): String {
        val pkg = Uri.parse("package:" + activity.packageName)

        val candidates: List<Pair<String, Intent>> = when (id) {
            ReadinessChecker.ID_NOTIF -> listOf(
                "App notification settings" to
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
            )
            ReadinessChecker.ID_ALARM -> listOf(
                "Alarms & reminders (this app)" to Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
            )
            ReadinessChecker.ID_BATTERY -> listOf(
                "Battery optimization dialog (this app)" to Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg),
                "Battery optimization list" to Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            )
            ReadinessChecker.ID_BGDATA -> listOf(
                "Unrestricted data usage (this app)" to Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, pkg)
            )
            ReadinessChecker.ID_USAGE -> listOf(
                "Usage access (this app)" to Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, pkg),
                "Usage access list" to Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            )
            ReadinessChecker.ID_OVERLAY -> listOf(
                "Display over other apps (this app)" to Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg),
                "Display over other apps list" to Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            )
            else -> emptyList()
        }

        for ((name, intent) in candidates) {
            if (start(activity, intent)) return name
        }
        // Last resort for every item (also used for the phone-call permissions): the app's own info page.
        val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        return if (start(activity, appInfo)) "App info page (fallback)" else "NOTHING OPENED (all intents failed)"
    }

    private fun start(activity: Activity, intent: Intent): Boolean {
        return try {
            activity.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }
}
