package com.fleetpoc.test

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager

/** Collects the facts we need for the Phase 1 phone inventory. Needs no special permissions. */
object DeviceInfo {

    fun lines(context: Context): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        out.add(Pair("Brand", Build.BRAND))
        out.add(Pair("Manufacturer", Build.MANUFACTURER))
        out.add(Pair("Model", Build.MODEL))
        out.add(Pair("Device code", Build.DEVICE))
        out.add(Pair("Android version", Build.VERSION.RELEASE))
        out.add(Pair("API level", Build.VERSION.SDK_INT.toString()))
        out.add(Pair("Security patch", Build.VERSION.SECURITY_PATCH ?: "unknown"))
        out.add(Pair("Build display", Build.DISPLAY))
        out.add(Pair("App version", appVersion(context)))
        out.add(Pair("Installed by", installedBy(context)))
        out.add(Pair("Developer options", settingOnOff(context, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)))
        out.add(Pair("USB debugging", settingOnOff(context, Settings.Global.ADB_ENABLED)))
        out.add(Pair("Active modems (SIMs)", activeModems(context)))
        out.add(Pair("Default SIM state", defaultSimState(context)))
        out.add(Pair("Network operator", networkOperator(context)))
        return out
    }

    @Suppress("DEPRECATION")
    fun appVersion(context: Context): String {
        return try {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            "${pi.versionName} (code ${pi.longVersionCode})"
        } catch (e: Exception) {
            "unknown"
        }
    }

    private fun installedBy(context: Context): String {
        return try {
            val info = context.packageManager.getInstallSourceInfo(context.packageName)
            info.installingPackageName ?: "none (adb install or unknown)"
        } catch (e: Exception) {
            "unknown"
        }
    }

    private fun settingOnOff(context: Context, name: String): String {
        return try {
            if (Settings.Global.getInt(context.contentResolver, name, 0) == 1) "ON" else "OFF"
        } catch (e: Exception) {
            "unknown"
        }
    }

    private fun telephony(context: Context): TelephonyManager? =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private fun activeModems(context: Context): String {
        return try {
            val tm = telephony(context) ?: return "unknown"
            "${tm.activeModemCount} active of ${tm.supportedModemCount} supported"
        } catch (e: Exception) {
            "unknown (${e.javaClass.simpleName})"
        }
    }

    private fun defaultSimState(context: Context): String {
        return try {
            val tm = telephony(context) ?: return "unknown"
            when (val s = tm.simState) {
                TelephonyManager.SIM_STATE_READY -> "READY"
                TelephonyManager.SIM_STATE_ABSENT -> "ABSENT (no SIM)"
                TelephonyManager.SIM_STATE_PIN_REQUIRED -> "PIN REQUIRED"
                TelephonyManager.SIM_STATE_PUK_REQUIRED -> "PUK REQUIRED"
                TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "NETWORK LOCKED"
                TelephonyManager.SIM_STATE_NOT_READY -> "NOT READY"
                TelephonyManager.SIM_STATE_UNKNOWN -> "UNKNOWN"
                else -> "OTHER ($s)"
            }
        } catch (e: Exception) {
            "unknown (${e.javaClass.simpleName})"
        }
    }

    private fun networkOperator(context: Context): String {
        return try {
            val name = telephony(context)?.networkOperatorName
            if (name.isNullOrBlank()) "(none reported)" else name
        } catch (e: Exception) {
            "unknown (${e.javaClass.simpleName})"
        }
    }
}
