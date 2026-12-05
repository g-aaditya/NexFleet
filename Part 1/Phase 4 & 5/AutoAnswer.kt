package com.fleetpoc.test

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.PowerManager
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import java.util.Locale

/**
 * Phase 5 (Phone B): decides whether to answer a ringing call, answers it after about 3 seconds, and arms a safety hang-up.
 *
 * Answer ONLY if all of these hold:
 *  1. the phone was IDLE when the call started ringing (not already on a call: call waiting is never auto-answered);
 *  2. an "expected call" window is open (ExpectedCalls);
 *  3. it is still ringing after about 3 seconds (the caller did not hang up first);
 *  4. the number rule passes: if the caller's number is readable it must equal the peer; if it is NOT readable,
 *     the policy decides (window_only answers, number_required does not).
 * Every decision, answer or not, is one row in the CSV (type ANSWER or IGNORE) with the reason.
 *
 * SAFETY: when WE answered, the call is ended by an exact alarm at (answer time + expected length + 30 s).
 * A call that a person answered by hand is never touched.
 *
 * A short PARTIAL wake lock (10 s, released after the decision) keeps the 3-second timer from being delayed by CPU sleep.
 * This is the only wake lock in Phase 4/5 and it is logged. Not compiled. THEORETICAL.
 */
class AutoAnswer(private val context: Context, private val handler: Handler) {

    companion object {
        const val DELAY_MS = 3000L
        const val SAFETY_EXTRA_SEC = 30
        private const val LOCK_MS = 10_000L
    }

    private var answeredByUs = false
    private var wakeLock: PowerManager.WakeLock? = null

    /** Called by CallWatcher the moment the phone starts ringing. numberProvider returns the latest number seen, or null. */
    fun onRinging(prev: Int, run: String, ringAtMs: Long, numberProvider: () -> String?) {
        if (prev != TelephonyManager.CALL_STATE_IDLE) {
            ignore(run, "ignore_busy_call_waiting", "ringing while state was ${CallPlacer.stateName(prev)}", ringAtMs, "")
            return
        }
        if (!ExpectedCalls.isOpen(context, System.currentTimeMillis())) {
            ignore(run, "ignore_outside_window", ExpectedCalls.describe(context), ringAtMs, "")
            return
        }
        holdLock()
        handler.postDelayed({ decide(run, ringAtMs, numberProvider) }, DELAY_MS)
    }

    private fun decide(run: String, ringAtMs: Long, numberProvider: () -> String?) {
        try {
            val now = System.currentTimeMillis()
            val state = CallPlacer.callStateNow(context)
            if (state != TelephonyManager.CALL_STATE_RINGING) {
                ignore(run, "ignore_no_longer_ringing", "state_at_decision=${CallPlacer.stateName(state)}", ringAtMs, "")
                return
            }
            if (!ExpectedCalls.isOpen(context, now)) {
                ignore(run, "ignore_outside_window", ExpectedCalls.describe(context), ringAtMs, "")
                return
            }
            val number = numberProvider()
            val peer = AllowList.peer(context)
            val policy = ExpectedCalls.policy(context)
            val seen = if (number.isNullOrBlank()) "" else AllowList.mask(number)
            val numberNote: String
            if (!number.isNullOrBlank()) {
                if (AllowList.key(number) != AllowList.key(peer)) {
                    ignore(run, "ignore_number_mismatch", "seen $seen peer ${AllowList.mask(peer)}", ringAtMs, seen)
                    return
                }
                numberNote = "number_matches_peer"
            } else {
                if (policy == ExpectedCalls.POLICY_NUMBER_REQUIRED) {
                    ignore(run, "ignore_number_unreadable_policy_refuse", "policy=$policy", ringAtMs, "")
                    return
                }
                numberNote = "number_UNREADABLE_answered_on_window_only"
            }
            val result = accept()
            answeredByUs = result.startsWith("accept_issued")
            CallStore.append(
                context,
                CallRow(type = "ANSWER", run = run, event = "accept_ringing_call", plannedMs = ringAtMs + DELAY_MS, actualMs = now,
                    callState = CallPlacer.stateName(state), numberSeen = seen,
                    numberSrc = if (seen.isEmpty()) "" else "kept", wl = "decision10s",
                    note = "result=$result ring_to_accept_s=" + String.format(Locale.US, "%.1f", (now - ringAtMs) / 1000.0) +
                        " $numberNote policy=$policy")
            )
            LogStore.append(context, "AUTOANSWER run=$run $result $numberNote")
        } catch (e: Exception) {
            LogStore.append(context, "AUTOANSWER decide error: ${e.javaClass.simpleName}: ${e.message}")
        } finally {
            releaseLock()
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun accept(): String {
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            tm.acceptRingingCall()
            "accept_issued"
        } catch (e: Exception) {
            "ERROR " + e.javaClass.simpleName + ": " + e.message
        }
    }

    private fun ignore(run: String, event: String, detail: String, ringAtMs: Long, seen: String) {
        CallStore.append(
            context,
            CallRow(type = "IGNORE", run = run, event = event, plannedMs = ringAtMs, actualMs = System.currentTimeMillis(),
                callState = CallPlacer.stateName(CallPlacer.callStateNow(context)), numberSeen = seen, note = detail)
        )
        LogStore.append(context, "AUTOANSWER run=$run $event: $detail")
    }

    /** CallWatcher: the phone went from RINGING to OFFHOOK. If we answered, arm the safety hang-up. */
    fun onOffhook(run: String, nowMs: Long) {
        if (!answeredByUs) return
        val at = nowMs + (ExpectedCalls.lengthSec(context) + SAFETY_EXTRA_SEC) * 1000L
        val error = CallPlacer.scheduleSafety(context, run, at)
        CallStore.append(
            context,
            CallRow(type = "HANGUP", run = run, event = "safety_plan", plannedMs = at, actualMs = nowMs,
                note = if (error == null) "armed length=${ExpectedCalls.lengthSec(context)}s+${SAFETY_EXTRA_SEC}s" else "ERROR $error")
        )
    }

    /** CallWatcher: the call ended. The safety timer is no longer needed. */
    fun onIdle(run: String, nowMs: Long) {
        if (answeredByUs) {
            val cancelled = CallPlacer.cancelSafety(context)
            CallStore.append(
                context,
                CallRow(type = "HANGUP", run = run, event = "safety_cancelled_call_ended", actualMs = nowMs,
                    note = "safety_timer_was_pending=$cancelled")
            )
        }
        answeredByUs = false
    }

    // ----- short wake lock for the 3-second timer -----

    private fun holdLock() {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val lock = wakeLock ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FleetPoC:aa").also {
                it.setReferenceCounted(false)
                wakeLock = it
            }
            lock.acquire(LOCK_MS)
        } catch (e: Exception) {
            LogStore.append(context, "AUTOANSWER wake lock FAILED: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun releaseLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (e: Exception) {
            LogStore.append(context, "AUTOANSWER wake lock release error: ${e.javaClass.simpleName}: ${e.message}")
        }
    }
}
