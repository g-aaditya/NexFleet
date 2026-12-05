package com.fleetpoc.test

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Phase 3: the 15-minute watchdog.
 *
 * What it tests: does Android run a periodic background job about every 15 minutes on these phones, and how late is it?
 * What it does on each run: writes one WATCHDOG row (expected time = previous run + 15 min, actual time, drift) and
 * counts how many planned alarms are overdue (planned time more than 2 minutes ago and never fired).
 * That count is what a real watchdog would use to notice missed alarms.
 *
 * Android does not promise exact timing for periodic work (15 minutes is the minimum; it can run late, especially in Doze).
 * This file is the only part of Phase 3 that needs the extra Gradle line (androidx.work). Not compiled. THEORETICAL.
 */
class WatchdogWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {

    companion object {
        const val UNIQUE_NAME = "fleetpoc_watchdog"
        private const val KEY_LAST = "wd_last"
        private const val KEY_RUNS = "wd_runs"
        private const val INTERVAL_MIN = 15L

        fun start(context: Context) {
            AlarmStore.prefs(context).edit().remove(KEY_LAST).putInt(KEY_RUNS, 0).apply()
            val request = PeriodicWorkRequest.Builder(WatchdogWorker::class.java, INTERVAL_MIN, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            AlarmStore.append(
                context,
                AlarmRow(type = "EVENT", batch = "WD", condition = "watchdog", actualMs = System.currentTimeMillis(),
                    state = AlarmStore.deviceState(context), note = "watchdog_start every ${INTERVAL_MIN}min")
            )
            LogStore.append(context, "WATCHDOG started (periodic work every $INTERVAL_MIN min; first run is expected soon)")
        }

        fun stop(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
            AlarmStore.append(
                context,
                AlarmRow(type = "EVENT", batch = "WD", condition = "watchdog", actualMs = System.currentTimeMillis(),
                    note = "watchdog_stop")
            )
            LogStore.append(context, "WATCHDOG stopped")
        }
    }

    override fun doWork(): Result {
        val context = applicationContext
        return try {
            val now = System.currentTimeMillis()
            val p = AlarmStore.prefs(context)
            val last = p.getLong(KEY_LAST, 0L)
            val runs = p.getInt(KEY_RUNS, 0) + 1
            val expected = if (last > 0L) last + INTERVAL_MIN * 60_000L else 0L
            val overdue = AlarmStore.overdueCount(context)
            val state = AlarmStore.deviceState(context)

            AlarmStore.append(
                context,
                AlarmRow(
                    type = "WATCHDOG", batch = "WD", condition = "watchdog", idx = runs,
                    plannedMs = expected, actualMs = now, state = state,
                    note = "overdue_alarms=$overdue"
                )
            )
            val drift = if (expected > 0L) String.format(Locale.US, "%+.1f", (now - expected) / 1000.0) + "s" else "n/a (first run)"
            LogStore.append(
                context,
                "WATCHDOG run #$runs drift=$drift overdue_alarms=$overdue screen=${state.screen} chg=${state.charging} bat=${state.batteryPct}%"
            )
            p.edit().putLong(KEY_LAST, now).putInt(KEY_RUNS, runs).apply()
            Result.success()
        } catch (e: Exception) {
            LogStore.append(context, "WATCHDOG error: ${e.javaClass.simpleName}: ${e.message}")
            Result.failure()
        }
    }
}
