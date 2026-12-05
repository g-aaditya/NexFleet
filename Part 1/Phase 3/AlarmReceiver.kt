package com.fleetpoc.test

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import java.util.Locale

/**
 * Phase 3: runs when an alarm fires. It does only three things, quickly:
 *  1. writes one FIRE row (planned time, actual time, drift, clock gaps, phone state) to phase3-results.csv and one line to the log;
 *  2. for K3 only: holds a 20-second PARTIAL wake lock on every 5th slot (a stand-in for "doing work");
 *  3. for K1 / K3 chains: arms the next slot.
 *
 * Note for reading K1 / K3 rows: the app holds no wake lock between alarms, so the CPU is EXPECTED to sleep between them.
 * A large gap_elapsed_s minus gap_uptime_s is normal there. What matters is drift_ms (actual minus planned).
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Take the clocks first: nothing below may delay these readings.
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowUptime = SystemClock.uptimeMillis()
        try {
            if (intent.action != AlarmScheduler.ACTION_FIRE) return

            val batch = intent.getStringExtra(AlarmScheduler.EXTRA_BATCH) ?: "?"
            val cond = intent.getStringExtra(AlarmScheduler.EXTRA_COND) ?: "?"
            val mode = intent.getStringExtra(AlarmScheduler.EXTRA_MODE) ?: AlarmScheduler.MODE_BATCH
            val api = intent.getStringExtra(AlarmScheduler.EXTRA_API) ?: ""
            val idx = intent.getIntExtra(AlarmScheduler.EXTRA_IDX, 0)
            val total = intent.getIntExtra(AlarmScheduler.EXTRA_TOTAL, 0)
            val planned = intent.getLongExtra(AlarmScheduler.EXTRA_PLANNED, 0L)

            val (gapE, gapU) = AlarmStore.gapSince(context, batch, nowElapsed, nowUptime)
            val state = AlarmStore.deviceState(context)

            // K3 stand-in for "work": a PARTIAL wake lock that releases itself after 20 s.
            var wl = "none"
            if (mode == AlarmScheduler.MODE_K3 && idx % 5 == 0) {
                try {
                    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                    val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FleetPoC:k3work")
                    lock.setReferenceCounted(false)
                    lock.acquire(20_000L)
                    wl = "work20s"
                } catch (e: Exception) {
                    wl = "FAILED(${e.javaClass.simpleName})"
                }
            }

            AlarmStore.append(
                context,
                AlarmRow(
                    type = "FIRE", batch = batch, condition = cond, idx = idx, total = total, api = api,
                    plannedMs = planned, actualMs = nowWall,
                    gapElapsedS = gapE, gapUptimeS = gapU,
                    state = state, wl = wl,
                    note = if (mode == AlarmScheduler.MODE_BATCH) "" else "mode=$mode"
                )
            )
            val drift = if (planned > 0L) (nowWall - planned) / 1000.0 else 0.0
            LogStore.append(
                context,
                "ALARM fired batch=$batch [$cond] #$idx/$total drift=" + String.format(Locale.US, "%+.1f", drift) +
                    "s screen=${state.screen} chg=${state.charging} bat=${state.batteryPct}% wl=$wl"
            )

            if (mode == AlarmScheduler.MODE_BATCH) {
                // A one-off alarm: it is no longer pending. (The chain's request code is reused, so it is handled below.)
                AlarmStore.forgetActive(context, batch.removePrefix("B").toIntOrNull()?.let { it * 1000 + idx } ?: -1)
            } else {
                armNextSlot(context, intent, batch, mode, api, idx, nowWall)
            }
        } catch (e: Exception) {
            LogStore.append(context, "ALARM receiver error: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun armNextSlot(
        context: Context,
        intent: Intent,
        batch: String,
        mode: String,
        api: String,
        slot: Int,
        nowWall: Long
    ) {
        val start = intent.getLongExtra(AlarmScheduler.EXTRA_START, 0L)
        val step = intent.getLongExtra(AlarmScheduler.EXTRA_STEP, 0L)
        if (start == 0L || step == 0L) {
            AlarmStore.append(
                context,
                AlarmRow(type = "EVENT", batch = batch, condition = mode, actualMs = nowWall, note = "chain_error missing start/step")
            )
            return
        }
        var next = slot + 1
        // Slots whose planned time has already passed are skipped, not fired late in a burst. They stay without a FIRE row = MISSING.
        while (next <= AlarmScheduler.CHAIN_SLOTS && start + next * step <= nowWall) {
            AlarmStore.append(
                context,
                AlarmRow(type = "EVENT", batch = batch, condition = mode, idx = next, actualMs = nowWall,
                    note = "slot_skipped (planned time already passed when slot $slot ran)")
            )
            next++
        }
        if (next > AlarmScheduler.CHAIN_SLOTS) {
            AlarmStore.append(
                context,
                AlarmRow(type = "EVENT", batch = batch, condition = mode, actualMs = System.currentTimeMillis(), note = "chain_end")
            )
            AlarmStore.forgetActive(context, AlarmScheduler.CHAIN_CODE)
            LogStore.append(context, "ALARM chain $batch finished its ${AlarmScheduler.CHAIN_SLOTS} slots")
            return
        }
        val error = AlarmScheduler.scheduleChainSlot(context, batch, mode, api, start, step, next)
        if (error != null) {
            AlarmStore.append(
                context,
                AlarmRow(type = "EVENT", batch = batch, condition = mode, idx = next, actualMs = System.currentTimeMillis(),
                    note = "schedule_error $error")
            )
            LogStore.append(context, "ALARM chain $batch could not arm slot $next: $error")
        }
    }
}
