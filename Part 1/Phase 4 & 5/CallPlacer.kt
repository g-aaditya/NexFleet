package com.fleetpoc.test

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Phase 4: places a call and ends it by itself.
 *
 * Everything funnels through requestCall(), which (1) asks the allow-list, (2) writes the DIAL row, (3) arms the hang-up alarm,
 * (4) places the call with the chosen METHOD:
 *   direct_telecom : TelecomManager.placeCall() straight from the alarm receiver (the default, tried first)
 *   via_fgs        : the receiver starts a short foreground service that places the call   (plan step 9, variant 1)
 *   via_fullscreen : the receiver posts a full-screen-intent notification that opens CallActivity (variant 2)
 *   via_overlay    : the receiver starts CallActivity directly; needs "Display over other apps" (variant 3)
 * Use the variants only if direct_telecom fails from the background (plan step 9).
 *
 * LENGTH. The app can see a call start (OFFHOOK) and end (IDLE) but, as a normal (non-default-dialer) app, very probably CANNOT see
 * the moment the other side answers (UNVERIFIED: the logs will show). So the hang-up alarm is anchored at the DIAL REQUEST:
 * hang-up time = request time + length. "Call length" in the analysis = dial request to IDLE on this phone.
 *
 * Not compiled. THEORETICAL until you run it.
 */
object CallPlacer {

    const val ACTION_PLACE = "com.fleetpoc.test.CALL_PLACE"
    const val ACTION_HANGUP = "com.fleetpoc.test.CALL_HANGUP"
    const val ACTION_SAFETY = "com.fleetpoc.test.CALL_SAFETY"

    const val EXTRA_RUN = "run"
    const val EXTRA_TEST = "test"
    const val EXTRA_IDX = "idx"
    const val EXTRA_TOTAL = "total"
    const val EXTRA_NUMBER = "number"
    const val EXTRA_SIM = "sim"
    const val EXTRA_METHOD = "method"
    const val EXTRA_LENGTH = "length"
    const val EXTRA_PLANNED = "planned"

    const val M_DIRECT = "direct_telecom"
    const val M_FGS = "via_fgs"
    const val M_FULLSCREEN = "via_fullscreen"
    const val M_OVERLAY = "via_overlay"
    val METHODS = listOf(M_DIRECT, M_FGS, M_FULLSCREEN, M_OVERLAY)

    // Request codes. Phase 3 used 1..~99,999 (batches) and 900,000 (chain): these are well above that.
    const val PLACE_BASE = 2_000_000
    const val HANGUP_CODE = 2_500_001
    const val SAFETY_CODE = 2_900_001
    private const val FULLSCREEN_CODE = 2_950_001
    private const val FULLSCREEN_NOTIFICATION_ID = 2003
    private const val CALL_CHANNEL = "fleetpoc_call_test"

    private fun alarmManager(context: Context) = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    // ----- SIM choice -----

    /** Index 0 = "default"; index n (1, 2, ...) = the n-th call-capable phone account. */
    @SuppressLint("MissingPermission")
    fun simLabels(context: Context): List<String> {
        val out = mutableListOf("0: default SIM (Android decides)")
        try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            for ((i, h) in tm.callCapablePhoneAccounts.withIndex()) {
                val label = try { tm.getPhoneAccount(h)?.label?.toString() ?: "?" } catch (e: Exception) { "?" }
                out.add("${i + 1}: phone account \"$label\"")
            }
        } catch (e: Exception) {
            out.add("(could not list SIMs: ${e.javaClass.simpleName})")
        }
        return out
    }

    private fun simName(context: Context, choice: Int): String =
        simLabels(context).getOrNull(choice)?.substringBefore(':')?.let { "sim$it" } ?: "sim$choice"

    // ----- the one door every call goes through -----

    /**
     * Asks for a call. Returns text for a toast. source = "ui" (Call now button) or "alarm" (scheduled).
     * plannedMs = the planned dial time for scheduled calls, 0 for the button.
     */
    fun requestCall(
        context: Context,
        run: String,
        test: String,
        idx: Int,
        total: Int,
        number: String,
        simChoice: Int,
        method: String,
        lengthSec: Int,
        source: String,
        plannedMs: Long
    ): String {
        val now = System.currentTimeMillis()
        val refusal = AllowList.check(context, number)
        if (refusal != null) {
            CallStore.append(
                context,
                CallRow(type = "REFUSED", run = run, test = test, idx = idx, total = total, event = "refused_$source",
                    plannedMs = plannedMs, actualMs = now, numberSeen = AllowList.mask(number), method = method, note = refusal)
            )
            LogStore.append(context, "CALL REFUSED ($source) ${AllowList.mask(number)}: $refusal")
            return "REFUSED: $refusal"
        }

        CallStore.noteDial(context, run, now)
        CallStore.append(
            context,
            CallRow(type = "DIAL", run = run, test = test, idx = idx, total = total, event = "dial_request",
                plannedMs = plannedMs, actualMs = now, numberSeen = AllowList.mask(number), sim = simName(context, simChoice),
                method = method, note = "source=$source length=${lengthSec}s")
        )
        LogStore.append(context, "CALL request run=$run #$idx/$total ($source) to ${AllowList.mask(number)} method=$method length=${lengthSec}s")

        // Arm the hang-up first, so it exists even if the process dies right after dialing.
        if (lengthSec > 0) {
            val e = scheduleHangup(context, run, test, idx, now + lengthSec * 1000L)
            if (e != null) LogStore.append(context, "CALL hang-up alarm could not be armed: $e")
        }

        val error: String? = when (method) {
            M_FGS -> {
                CallPlaceService.start(context, run, test, idx, total, number, simChoice, lengthSec)
                null
            }
            M_FULLSCREEN -> postFullScreen(context, run, test, idx, total, number, simChoice, lengthSec)
            M_OVERLAY -> startCallActivity(context, run, test, idx, total, number, simChoice, lengthSec, "overlay")
            else -> telecomPlace(context, number, simChoice)
        }

        if (method == M_DIRECT || error != null) {
            logDialResult(context, run, test, idx, total, number, simChoice, method, "receiver", error)
        }
        if (error != null && lengthSec > 0) cancelHangup(context)
        return if (error == null) "Call requested ($method) to ${AllowList.mask(number)}" else "CALL NOT PLACED: $error"
    }

    /** Called by CallActivity and CallPlaceService, which place the call themselves. Allow-list is checked again. */
    fun placeFromComponent(
        context: Context,
        run: String,
        test: String,
        idx: Int,
        total: Int,
        number: String,
        simChoice: Int,
        method: String,
        via: String
    ) {
        val refusal = AllowList.check(context, number)
        if (refusal != null) {
            CallStore.append(
                context,
                CallRow(type = "REFUSED", run = run, test = test, idx = idx, total = total, event = "refused_$via",
                    numberSeen = AllowList.mask(number), method = method, note = refusal)
            )
            return
        }
        val error = telecomPlace(context, number, simChoice)
        logDialResult(context, run, test, idx, total, number, simChoice, method, via, error)
    }

    private fun logDialResult(
        context: Context, run: String, test: String, idx: Int, total: Int, number: String,
        simChoice: Int, method: String, via: String, error: String?
    ) {
        val now = System.currentTimeMillis()
        CallStore.append(
            context,
            CallRow(type = "DIAL", run = run, test = test, idx = idx, total = total, event = "dial_result",
                actualMs = now, sinceDialS = CallStore.sinceDialS(context, now), numberSeen = AllowList.mask(number),
                sim = simName(context, simChoice), method = method,
                note = "via=$via " + (if (error == null) "placeCall_returned_without_error" else "ERROR $error"))
        )
        LogStore.append(context, "CALL dial result run=$run via=$via: " + (error ?: "placeCall returned without error"))
    }

    /** Returns null when placeCall() returned without throwing. That is NOT proof that the call started (the state rows show that). */
    @SuppressLint("MissingPermission")
    fun telecomPlace(context: Context, number: String, simChoice: Int): String? {
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            val extras = Bundle()
            if (simChoice > 0) {
                val accounts = tm.callCapablePhoneAccounts
                val handle = accounts.getOrNull(simChoice - 1)
                    ?: return "SIM choice $simChoice not available (${accounts.size} call-capable accounts)"
                extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
            }
            val clean = number.filter { it.isDigit() || it == '+' }
            tm.placeCall(Uri.fromParts("tel", clean, null), extras)
            null
        } catch (e: Exception) {
            e.javaClass.simpleName + ": " + e.message
        }
    }

    // ----- variants 2 and 3: CallActivity -----

    private fun fillExtras(
        intent: Intent, run: String, test: String, idx: Int, total: Int, number: String, simChoice: Int, lengthSec: Int, method: String
    ): Intent = intent
        .putExtra(EXTRA_RUN, run).putExtra(EXTRA_TEST, test).putExtra(EXTRA_IDX, idx).putExtra(EXTRA_TOTAL, total)
        .putExtra(EXTRA_NUMBER, number).putExtra(EXTRA_SIM, simChoice).putExtra(EXTRA_LENGTH, lengthSec)
        .putExtra(EXTRA_METHOD, method)

    private fun startCallActivity(
        context: Context, run: String, test: String, idx: Int, total: Int, number: String, simChoice: Int, lengthSec: Int, via: String
    ): String? {
        return try {
            val intent = fillExtras(Intent(context, CallActivity::class.java), run, test, idx, total, number, simChoice, lengthSec,
                if (via == "overlay") M_OVERLAY else M_FULLSCREEN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            context.startActivity(intent)
            null
        } catch (e: Exception) {
            e.javaClass.simpleName + ": " + e.message
        }
    }

    private fun postFullScreen(
        context: Context, run: String, test: String, idx: Int, total: Int, number: String, simChoice: Int, lengthSec: Int
    ): String? {
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CALL_CHANNEL, "FleetPoC call test", NotificationManager.IMPORTANCE_HIGH)
            )
            val canFull = if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent().toString() else "n/a"
            CallStore.append(context, CallRow(type = "EVENT", run = run, test = test, event = "fullscreen_check", note = "canUseFullScreenIntent=$canFull"))
            val intent = fillExtras(Intent(context, CallActivity::class.java), run, test, idx, total, number, simChoice, lengthSec, M_FULLSCREEN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(
                context, FULLSCREEN_CODE, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification: Notification = Notification.Builder(context, CALL_CHANNEL)
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setContentTitle("FleetPoC call test")
                .setContentText("Placing a test call to the peer")
                .setCategory(Notification.CATEGORY_CALL)
                .setFullScreenIntent(pi, true)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(FULLSCREEN_NOTIFICATION_ID, notification)
            null
        } catch (e: Exception) {
            e.javaClass.simpleName + ": " + e.message
        }
    }

    // ----- hang-up -----

    fun scheduleHangup(context: Context, run: String, test: String, idx: Int, atMs: Long): String? {
        return try {
            val intent = Intent(context, CallAlarmReceiver::class.java).setAction(ACTION_HANGUP)
                .putExtra(EXTRA_RUN, run).putExtra(EXTRA_TEST, test).putExtra(EXTRA_IDX, idx).putExtra(EXTRA_PLANNED, atMs)
            val pi = PendingIntent.getBroadcast(
                context, HANGUP_CODE, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            alarmManager(context).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
            CallStore.rememberActive(context, HANGUP_CODE, ACTION_HANGUP)
            CallStore.append(
                context,
                CallRow(type = "HANGUP", run = run, test = test, idx = idx, event = "hangup_plan", plannedMs = atMs,
                    actualMs = System.currentTimeMillis(), note = "armed")
            )
            null
        } catch (e: Exception) {
            e.javaClass.simpleName + ": " + e.message
        }
    }

    fun cancelHangup(context: Context) {
        cancelByCode(context, HANGUP_CODE, ACTION_HANGUP)
        CallStore.forgetActive(context, HANGUP_CODE)
    }

    private fun cancelByCode(context: Context, code: Int, action: String): Boolean {
        val pi = PendingIntent.getBroadcast(
            context, code, Intent(context, CallAlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        )
        if (pi != null) {
            alarmManager(context).cancel(pi)
            pi.cancel()
            return true
        }
        return false
    }

    /** Arms the receiver-side safety hang-up (used by AutoAnswer on Phone B). Not part of "Cancel all". */
    fun scheduleSafety(context: Context, run: String, atMs: Long): String? {
        return try {
            val intent = Intent(context, CallAlarmReceiver::class.java).setAction(ACTION_SAFETY)
                .putExtra(EXTRA_RUN, run).putExtra(EXTRA_PLANNED, atMs)
            val pi = PendingIntent.getBroadcast(
                context, SAFETY_CODE, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            alarmManager(context).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
            null
        } catch (e: Exception) {
            e.javaClass.simpleName + ": " + e.message
        }
    }

    fun cancelSafety(context: Context): Boolean = cancelByCode(context, SAFETY_CODE, ACTION_SAFETY)

    /** Reads the phone-wide call state: 0 idle, 1 ringing, 2 off-hook. -1 when it cannot be read. */
    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun callStateNow(context: Context): Int {
        return try {
            (context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager).callState
        } catch (e: Exception) {
            -1
        }
    }

    fun stateName(state: Int): String = when (state) {
        TelephonyManager.CALL_STATE_IDLE -> "IDLE"
        TelephonyManager.CALL_STATE_RINGING -> "RINGING"
        TelephonyManager.CALL_STATE_OFFHOOK -> "OFFHOOK"
        else -> "UNKNOWN($state)"
    }

    /** Ends the current call. reason = hangup_timer / safety_timer / button. Writes one HANGUP row. */
    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun endCallNow(context: Context, reason: String, run: String, test: String, plannedMs: Long): String {
        val now = System.currentTimeMillis()
        val before = callStateNow(context)
        var result: String
        try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            result = "endCall_returned_" + tm.endCall()
        } catch (e: Exception) {
            result = "ERROR " + e.javaClass.simpleName + ": " + e.message
        }
        CallStore.append(
            context,
            CallRow(type = "HANGUP", run = run, test = test, event = reason, plannedMs = plannedMs, actualMs = now,
                sinceDialS = CallStore.sinceDialS(context, now), callState = stateName(before),
                note = "state_before=" + stateName(before) + " " + result)
        )
        LogStore.append(context, "CALL hang-up ($reason) run=$run state_before=${stateName(before)} $result")
        return result
    }

    /** Written about 3 seconds after a hang-up: did the phone really go idle? */
    fun logPostHangup(context: Context, reason: String, run: String, test: String) {
        val s = callStateNow(context)
        CallStore.append(
            context,
            CallRow(type = "HANGUP", run = run, test = test, event = "post_${reason}_check", callState = stateName(s),
                sinceDialS = CallStore.sinceDialS(context, System.currentTimeMillis()), note = "state_3s_after=" + stateName(s))
        )
    }

    // ----- scheduling a batch of calls -----

    /** clockText "HH:mm:ss" (optional): the FIRST call is at that clock time today. Empty = now + firstSec. */
    fun startBatch(
        context: Context,
        test: String,
        count: Int,
        firstSec: Int,
        intervalSec: Int,
        lengthSec: Int,
        number: String,
        simChoice: Int,
        method: String,
        clockText: String
    ): String {
        val refusal = AllowList.check(context, number)
        if (refusal != null) {
            CallStore.append(
                context,
                CallRow(type = "REFUSED", test = test, event = "refused_schedule", numberSeen = AllowList.mask(number),
                    method = method, note = refusal)
            )
            LogStore.append(context, "CALL REFUSED (schedule) ${AllowList.mask(number)}: $refusal")
            return "REFUSED: $refusal. Nothing was scheduled."
        }
        if (!AlarmScheduler.canSchedule(context)) {
            return "NOT SCHEDULED: exact alarms are not allowed for this app (Readiness item 3 is RED). Use Fix first."
        }
        if (count < 1 || count > 50) return "Check the numbers: count 1-50."
        if (lengthSec > 0 && intervalSec < lengthSec + 20) {
            return "NOT SCHEDULED: seconds between calls must be at least the call length + 20 s (otherwise two calls overlap)."
        }

        val now = System.currentTimeMillis()
        var base = now + firstSec * 1000L
        if (clockText.isNotBlank()) {
            val parts = clockText.trim().split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()
            val m = parts.getOrNull(1)?.toIntOrNull()
            val s = parts.getOrNull(2)?.toIntOrNull()
            if (parts.size != 3 || h == null || m == null || s == null) {
                return "NOT SCHEDULED: clock time must look like 14:35:00 (hours:minutes:seconds, 24-hour)."
            }
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, h)
            cal.set(Calendar.MINUTE, m)
            cal.set(Calendar.SECOND, s)
            cal.set(Calendar.MILLISECOND, 0)
            base = cal.timeInMillis
            if (base < now + 5_000L) return "NOT SCHEDULED: that clock time is less than 5 seconds from now or already passed."
        } else if (firstSec < 5) {
            return "NOT SCHEDULED: first call must be at least 5 s from now."
        }

        val run = CallStore.nextRunId(context)
        val runNum = run.drop(1).toIntOrNull() ?: 0
        CallStore.append(
            context,
            CallRow(type = "EVENT", run = run, test = test, total = count, event = "batch_start", actualMs = now,
                numberSeen = AllowList.mask(number), sim = simName(context, simChoice), method = method,
                note = "count=$count first=" + SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(base)) +
                    " interval=${intervalSec}s length=${lengthSec}s")
        )
        var failures = 0
        for (i in 1..count) {
            val planned = base + (i - 1) * intervalSec * 1000L
            CallStore.append(
                context,
                CallRow(type = "PLAN", run = run, test = test, idx = i, total = count, event = "plan_call", plannedMs = planned,
                    actualMs = now, method = method)
            )
            val code = PLACE_BASE + runNum * 100 + i
            try {
                val intent = Intent(context, CallAlarmReceiver::class.java).setAction(ACTION_PLACE)
                    .putExtra(EXTRA_RUN, run).putExtra(EXTRA_TEST, test).putExtra(EXTRA_IDX, i).putExtra(EXTRA_TOTAL, count)
                    .putExtra(EXTRA_NUMBER, number).putExtra(EXTRA_SIM, simChoice).putExtra(EXTRA_METHOD, method)
                    .putExtra(EXTRA_LENGTH, lengthSec).putExtra(EXTRA_PLANNED, planned)
                val pi = PendingIntent.getBroadcast(
                    context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                alarmManager(context).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, planned, pi)
                CallStore.rememberActive(context, code, ACTION_PLACE)
            } catch (e: Exception) {
                failures++
                CallStore.append(
                    context,
                    CallRow(type = "EVENT", run = run, test = test, idx = i, event = "schedule_error",
                        note = e.javaClass.simpleName + ": " + e.message)
                )
            }
        }
        val text = "Call batch $run [$test]: $count calls to ${AllowList.mask(number)}, first at " +
            SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(base)) + ", every ${intervalSec}s, length ${lengthSec}s, method $method" +
            (if (failures > 0) " - $failures could NOT be scheduled (see log)" else "")
        LogStore.append(context, "CALL $text")
        return text
    }

    /** Cancels pending call alarms (scheduled calls and the hang-up). The Phone B safety timer is not touched. */
    fun cancelAll(context: Context): String {
        var cancelled = 0
        for ((code, action) in CallStore.activeEntries(context)) {
            if (cancelByCode(context, code, action)) cancelled++
        }
        CallStore.clearActive(context)
        CallStore.append(context, CallRow(type = "CANCEL", event = "cancel_all", note = "cancelled=$cancelled"))
        val text = "Cancelled $cancelled pending call alarm(s)."
        LogStore.append(context, "CALL $text")
        return text
    }
}
