package com.fleetpoc.test

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import java.util.Locale

/**
 * Phase 4 / 5: runs when one of the call alarms fires (a scheduled call, the hang-up timer, or Phone B's safety timer).
 *
 *  ACTION_PLACE   a scheduled call is due: write the alarm row (planned vs actual), then ask CallPlacer for the call.
 *  ACTION_HANGUP  the call length is over: end the call, then 3 seconds later write what the phone's call state is.
 *  ACTION_SAFETY  Phone B only: the auto-answered call lasted longer than expected length + 30 s: end it.
 *
 * The clocks are read first, before anything else runs.
 * Phase 3's AlarmReceiver is not touched.
 */
class CallAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val nowWall = System.currentTimeMillis()
        val run = intent.getStringExtra(CallPlacer.EXTRA_RUN) ?: ""
        val test = intent.getStringExtra(CallPlacer.EXTRA_TEST) ?: ""
        val idx = intent.getIntExtra(CallPlacer.EXTRA_IDX, 0)
        val planned = intent.getLongExtra(CallPlacer.EXTRA_PLANNED, 0L)
        try {
            when (intent.action) {
                CallPlacer.ACTION_PLACE -> onPlace(context, intent, nowWall, run, test, idx, planned)
                CallPlacer.ACTION_HANGUP -> onHangup(context, "hangup_timer", run, test, planned)
                CallPlacer.ACTION_SAFETY -> onHangup(context, "safety_timer", run, test, planned)
                else -> {}
            }
        } catch (e: Exception) {
            LogStore.append(context, "CALL receiver error: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun onPlace(context: Context, intent: Intent, nowWall: Long, run: String, test: String, idx: Int, planned: Long) {
        val total = intent.getIntExtra(CallPlacer.EXTRA_TOTAL, 0)
        val number = intent.getStringExtra(CallPlacer.EXTRA_NUMBER) ?: ""
        val sim = intent.getIntExtra(CallPlacer.EXTRA_SIM, 0)
        val method = intent.getStringExtra(CallPlacer.EXTRA_METHOD) ?: CallPlacer.M_DIRECT
        val length = intent.getIntExtra(CallPlacer.EXTRA_LENGTH, 0)

        val state = AlarmStore.deviceState(context)
        CallStore.append(
            context,
            CallRow(type = "DIAL", run = run, test = test, idx = idx, total = total, event = "alarm_fired",
                plannedMs = planned, actualMs = nowWall, method = method, state = state,
                note = "drift_s=" + String.format(Locale.US, "%+.1f", (nowWall - planned) / 1000.0))
        )
        LogStore.append(
            context,
            "CALL alarm fired run=$run #$idx/$total drift=" + String.format(Locale.US, "%+.1f", (nowWall - planned) / 1000.0) +
                "s screen=${state.screen} locked=${state.locked} bat=${state.batteryPct}%"
        )
        CallStore.forgetActive(context, CallPlacer.PLACE_BASE + (run.drop(1).toIntOrNull() ?: 0) * 100 + idx)

        val text = CallPlacer.requestCall(context, run, test, idx, total, number, sim, method, length, "alarm", planned)
        LogStore.append(context, "CALL $text")
    }

    private fun onHangup(context: Context, reason: String, run: String, test: String, planned: Long) {
        CallStore.forgetActive(context, CallPlacer.HANGUP_CODE)
        CallPlacer.endCallNow(context, reason, run, test, planned)

        // Keep the broadcast alive for 3 seconds, then record whether the phone is really idle.
        val pending = goAsync()
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                CallPlacer.logPostHangup(context, reason, run, test)
            } catch (e: Exception) {
                LogStore.append(context, "CALL post-hangup check error: ${e.javaClass.simpleName}: ${e.message}")
            } finally {
                pending.finish()
            }
        }, 3000L)
    }
}
