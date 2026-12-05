package com.fleetpoc.test

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase 5 (Phone B): the "expect a call" window.
 *   peer number  = the allow-list peer (AllowList.peer)
 *   window       = from the moment you tap "Open window" until that many minutes later
 *   length       = how long the call is expected to last; the safety timer hangs up at length + 30 s (ESTIMATE from the plan)
 *   policy       = what to do when the caller's number cannot be read:
 *                    window_only     answer anything that rings inside the window (this is the plan's "is the window alone enough?" test)
 *                    number_required answer only if the number is readable AND equals the peer
 * No window open = nothing is ever answered.
 * Not compiled. THEORETICAL.
 */
object ExpectedCalls {

    const val POLICY_WINDOW_ONLY = "window_only"
    const val POLICY_NUMBER_REQUIRED = "number_required"
    val POLICIES = listOf(POLICY_WINDOW_ONLY, POLICY_NUMBER_REQUIRED)

    private const val KEY_START = "exp_start_ms"
    private const val KEY_END = "exp_end_ms"
    private const val KEY_LEN = "exp_length_s"
    private const val KEY_POLICY = "exp_policy"

    private fun clock(ms: Long) = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(ms))

    /** Opens the window now. Returns text for a toast. */
    fun open(context: Context, windowMin: Int, lengthSec: Int, policy: String): String {
        if (AllowList.peer(context).isEmpty()) return "NOT OPENED: save the peer number first."
        if (windowMin < 1 || windowMin > 240 || lengthSec < 5 || lengthSec > 600) {
            return "NOT OPENED: window 1-240 minutes, expected length 5-600 seconds."
        }
        val now = System.currentTimeMillis()
        val end = now + windowMin * 60_000L
        CallStore.prefs(context).edit()
            .putLong(KEY_START, now).putLong(KEY_END, end).putInt(KEY_LEN, lengthSec).putString(KEY_POLICY, policy).apply()
        CallStore.append(
            context,
            CallRow(type = "EVENT", event = "window_open", actualMs = now, numberSeen = AllowList.mask(AllowList.peer(context)),
                note = "window=${clock(now)}-${clock(end)} (${windowMin}min) expected_length=${lengthSec}s safety_at=${lengthSec + AutoAnswer.SAFETY_EXTRA_SEC}s policy=$policy")
        )
        LogStore.append(context, "AUTOANSWER window open ${clock(now)}-${clock(end)} length=${lengthSec}s policy=$policy peer=${AllowList.mask(AllowList.peer(context))}")
        return "Window open until ${clock(end)}. Expected length ${lengthSec}s, safety hang-up at ${lengthSec + AutoAnswer.SAFETY_EXTRA_SEC}s, policy $policy."
    }

    fun close(context: Context): String {
        val now = System.currentTimeMillis()
        CallStore.prefs(context).edit().putLong(KEY_START, 0L).putLong(KEY_END, 0L).apply()
        CallStore.append(context, CallRow(type = "EVENT", event = "window_closed_by_user", actualMs = now, note = "closed"))
        LogStore.append(context, "AUTOANSWER window closed by user")
        return "Window closed. Nothing will be auto-answered."
    }

    fun isOpen(context: Context, nowMs: Long): Boolean {
        val p = CallStore.prefs(context)
        val start = p.getLong(KEY_START, 0L)
        val end = p.getLong(KEY_END, 0L)
        return start > 0L && nowMs >= start && nowMs <= end
    }

    fun lengthSec(context: Context): Int = CallStore.prefs(context).getInt(KEY_LEN, 30)

    fun policy(context: Context): String =
        CallStore.prefs(context).getString(KEY_POLICY, POLICY_WINDOW_ONLY) ?: POLICY_WINDOW_ONLY

    fun describe(context: Context): String {
        val p = CallStore.prefs(context)
        val start = p.getLong(KEY_START, 0L)
        val end = p.getLong(KEY_END, 0L)
        val now = System.currentTimeMillis()
        return when {
            start == 0L -> "no window set"
            isOpen(context, now) -> "OPEN ${clock(start)}-${clock(end)}, length ${lengthSec(context)}s, policy ${policy(context)}"
            else -> "window ${clock(start)}-${clock(end)} is over"
        }
    }
}
