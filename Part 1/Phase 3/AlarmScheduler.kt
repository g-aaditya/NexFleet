package com.fleetpoc.test

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * Phase 3: schedules exact alarms.
 *
 * Two shapes:
 *  - BATCH: N independent alarms, all scheduled up front (grid rows a-f, overnight, close spacing, force stop).
 *    Each alarm is its own request, so one lost alarm does not stop the others.
 *  - CHAIN (K1 / K3): one alarm at a time. Each fired alarm schedules the next slot, the way a real
 *    agent would keep a schedule going. Slot k is planned at start + k * 60 s (anchored, so lateness does not accumulate).
 *
 * Alarm API (field "Alarm API" on screen):
 *  - exact_idle  = AlarmManager.setExactAndAllowWhileIdle(RTC_WAKEUP)  (the plan's default)
 *  - alarm_clock = AlarmManager.setAlarmClock(...)  (NOT required by the plan; only use it if the guide tells you to)
 *
 * Everything here is THEORETICAL until you run it on the phones. It has not been compiled.
 */
object AlarmScheduler {

    const val ACTION_FIRE = "com.fleetpoc.test.ALARM_FIRE"
    const val EXTRA_BATCH = "batch"
    const val EXTRA_COND = "cond"
    const val EXTRA_IDX = "idx"
    const val EXTRA_TOTAL = "total"
    const val EXTRA_PLANNED = "planned"
    const val EXTRA_API = "api"
    const val EXTRA_MODE = "mode"
    const val EXTRA_START = "start"
    const val EXTRA_STEP = "step"

    const val MODE_BATCH = "BATCH"
    const val MODE_K1 = "K1"
    const val MODE_K3 = "K3"

    const val API_EXACT_IDLE = "exact_idle"
    const val API_ALARM_CLOCK = "alarm_clock"

    const val CHAIN_SLOTS = 60
    const val CHAIN_STEP_SEC = 60
    const val CHAIN_CODE = 900_000

    fun canSchedule(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    /** Schedules one alarm. Returns null on success, or the error text. */
    private fun schedule(
        context: Context,
        requestCode: Int,
        plannedMs: Long,
        api: String,
        extras: Intent.() -> Unit
    ): String? {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_FIRE).apply(extras)
        val pi = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return try {
            if (api == API_ALARM_CLOCK) {
                val show = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(plannedMs, show), pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, plannedMs, pi)
            }
            null
        } catch (e: Exception) {
            e.javaClass.simpleName + ": " + e.message
        }
    }

    /** Grid rows, overnight, close spacing, force stop: N independent alarms. */
    fun startBatch(
        context: Context,
        condition: String,
        count: Int,
        firstDelaySec: Int,
        intervalSec: Int,
        api: String
    ): String {
        if (!canSchedule(context)) {
            return "NOT SCHEDULED: exact alarms are not allowed for this app (Readiness item 3 is RED). Use Fix first."
        }
        val number = AlarmStore.nextBatchNumber(context)
        val batch = "B$number"
        val now = System.currentTimeMillis()

        AlarmStore.append(
            context,
            AlarmRow(
                type = "EVENT", batch = batch, condition = condition, total = count, api = api,
                actualMs = now, state = AlarmStore.deviceState(context),
                note = "batch_start count=$count first=${firstDelaySec}s interval=${intervalSec}s"
            )
        )

        var failures = 0
        for (i in 1..count) {
            val planned = now + firstDelaySec * 1000L + (i - 1) * intervalSec * 1000L
            AlarmStore.append(
                context,
                AlarmRow(type = "PLAN", batch = batch, condition = condition, idx = i, total = count, api = api, plannedMs = planned)
            )
            val code = number * 1000 + i
            val error = schedule(context, code, planned, api) {
                putExtra(EXTRA_BATCH, batch)
                putExtra(EXTRA_COND, condition)
                putExtra(EXTRA_IDX, i)
                putExtra(EXTRA_TOTAL, count)
                putExtra(EXTRA_PLANNED, planned)
                putExtra(EXTRA_API, api)
                putExtra(EXTRA_MODE, MODE_BATCH)
            }
            if (error == null) {
                AlarmStore.rememberActive(context, code, batch)
            } else {
                failures++
                AlarmStore.append(
                    context,
                    AlarmRow(type = "EVENT", batch = batch, condition = condition, idx = i, actualMs = System.currentTimeMillis(),
                        note = "schedule_error $error")
                )
            }
        }
        val text = "Batch $batch [$condition]: $count alarms, first in ${firstDelaySec}s, then every ${intervalSec}s" +
            (if (failures > 0) " - $failures could NOT be scheduled (see log)" else "")
        LogStore.append(context, "ALARM $text")
        return text
    }

    /** K1 (alarm chain) and K3 (alarm chain plus a 20 s work lock every 5th slot). 60 slots, one per minute. */
    fun startChain(context: Context, mode: String, api: String): String {
        if (!canSchedule(context)) {
            return "NOT STARTED: exact alarms are not allowed for this app (Readiness item 3 is RED). Use Fix first."
        }
        val number = AlarmStore.nextBatchNumber(context)
        val batch = "$mode-$number"
        val start = System.currentTimeMillis()
        val stepMs = CHAIN_STEP_SEC * 1000L

        AlarmStore.append(
            context,
            AlarmRow(
                type = "EVENT", batch = batch, condition = mode, total = CHAIN_SLOTS, api = api,
                actualMs = start, state = AlarmStore.deviceState(context),
                note = "chain_start slots=$CHAIN_SLOTS step=${CHAIN_STEP_SEC}s"
            )
        )
        for (k in 1..CHAIN_SLOTS) {
            AlarmStore.append(
                context,
                AlarmRow(type = "PLAN", batch = batch, condition = mode, idx = k, total = CHAIN_SLOTS, api = api,
                    plannedMs = start + k * stepMs)
            )
        }
        val error = scheduleChainSlot(context, batch, mode, api, start, stepMs, 1)
        if (error != null) {
            AlarmStore.append(
                context,
                AlarmRow(type = "EVENT", batch = batch, condition = mode, actualMs = System.currentTimeMillis(),
                    note = "schedule_error slot=1 $error")
            )
            return "Chain $batch could NOT be started: $error"
        }
        val text = "Chain $batch ($mode) started: $CHAIN_SLOTS slots, one per ${CHAIN_STEP_SEC}s, no service" +
            (if (mode == MODE_K3) ", 20 s work lock every 5th slot" else ", no wake lock")
        LogStore.append(context, "ALARM $text")
        return text
    }

    /** Used by AlarmReceiver to arm the next slot. Returns null on success, or the error text. */
    fun scheduleChainSlot(
        context: Context,
        batch: String,
        mode: String,
        api: String,
        startMs: Long,
        stepMs: Long,
        slot: Int
    ): String? {
        val planned = startMs + slot * stepMs
        val error = schedule(context, CHAIN_CODE, planned, api) {
            putExtra(EXTRA_BATCH, batch)
            putExtra(EXTRA_COND, mode)
            putExtra(EXTRA_IDX, slot)
            putExtra(EXTRA_TOTAL, CHAIN_SLOTS)
            putExtra(EXTRA_PLANNED, planned)
            putExtra(EXTRA_API, api)
            putExtra(EXTRA_MODE, mode)
            putExtra(EXTRA_START, startMs)
            putExtra(EXTRA_STEP, stepMs)
        }
        if (error == null) AlarmStore.rememberActive(context, CHAIN_CODE, batch)
        return error
    }

    /** Cancels every alarm this app still has pending. Already-fired alarms are not affected. */
    fun cancelAll(context: Context): String {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val entries = AlarmStore.activeEntries(context)
        val batches = LinkedHashSet<String>()
        var cancelled = 0
        for ((code, batch) in entries) {
            val pi = PendingIntent.getBroadcast(
                context, code,
                Intent(context, AlarmReceiver::class.java).setAction(ACTION_FIRE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
                cancelled++
            }
            batches.add(batch)
        }
        val now = System.currentTimeMillis()
        for (b in batches) {
            AlarmStore.append(
                context,
                AlarmRow(type = "CANCEL", batch = b, condition = "", actualMs = now, note = "cancel_all by user")
            )
        }
        AlarmStore.clearActive(context)
        val text = "Cancelled $cancelled pending alarm(s) in ${batches.size} batch(es)."
        LogStore.append(context, "ALARM $text")
        return text
    }
}
