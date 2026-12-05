package com.fleetpoc.test

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase 3, test K2: foreground service + Handler tick + a PARTIAL wake lock that is RENEWED.
 *
 *  - Slot k is planned at start + k * 60 s (anchored: lateness does not accumulate). Slots 1..60 are written as PLAN rows.
 *  - The wake lock is acquired with a 10-minute timeout and re-acquired every 8 minutes. This is the pattern a real agent
 *    would need (a lock without a timeout is a battery risk; a lock with a timeout needs renewing). Each renewal is logged.
 *  - Every tick writes one KTICK row (planned, actual, drift, elapsed and uptime gaps, phone state, lock state).
 *  - On Stop the lock is released and the log says whether it was held.
 *
 * Whether the lock is REALLY gone after Stop is not proven by that log line. Check it with
 * `adb shell dumpsys power` (see PHASE3_GUIDE.md, step K2).
 *
 * Not compiled. THEORETICAL until you run it.
 */
class KeepAwakeService : Service() {

    companion object {
        const val BUILD = "3.0-phase3"
        private const val CHANNEL_ID = "fleetpoc_service"
        private const val NOTIFICATION_ID = 1002
        private const val TICK_MS = 60_000L
        private const val SLOTS = 60
        private const val LOCK_TIMEOUT_MS = 10 * 60_000L
        private const val RENEW_EVERY_MS = 8 * 60_000L

        @Volatile var running: Boolean = false
        @Volatile var ticks: Int = 0
        @Volatile var batchId: String = ""
        @Volatile var startedAtText: String = ""

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, KeepAwakeService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KeepAwakeService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var firstStart = true
    private var wakeLock: PowerManager.WakeLock? = null
    private var startWall = 0L
    private var startUptime = 0L
    private var nextSlot = 1
    private var lastRenewElapsed = 0L
    private var renewals = 0

    private val tick = object : Runnable {
        override fun run() {
            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            val nowUptime = SystemClock.uptimeMillis()
            val slot = nextSlot
            nextSlot++
            try {
                ticks++
                val (gapE, gapU) = AlarmStore.gapSince(this@KeepAwakeService, batchId, nowElapsed, nowUptime)
                val state = AlarmStore.deviceState(this@KeepAwakeService)
                val heldBefore = wakeLock?.isHeld == true
                var note = ""

                // Renew first, but report the state we found BEFORE renewing (so a lost lock is visible).
                if (nowElapsed - lastRenewElapsed >= RENEW_EVERY_MS || !heldBefore) {
                    renewals++
                    note = if (heldBefore) "lock_renew #$renewals" else "lock_was_NOT_held_reacquired #$renewals"
                    acquireLock()
                    lastRenewElapsed = nowElapsed
                }

                AlarmStore.append(
                    this@KeepAwakeService,
                    AlarmRow(
                        type = "KTICK", batch = batchId, condition = "K2", idx = slot, total = SLOTS,
                        api = "handler+wakelock",
                        plannedMs = startWall + slot * TICK_MS, actualMs = nowWall,
                        gapElapsedS = gapE, gapUptimeS = gapU,
                        state = state, wl = if (heldBefore) "held" else "none", note = note
                    )
                )
                val drift = (nowWall - (startWall + slot * TICK_MS)) / 1000.0
                LogStore.append(
                    this@KeepAwakeService,
                    "KEEPAWAKE tick #$slot batch=$batchId drift=" + String.format(Locale.US, "%+.1f", drift) +
                        "s gap=" + fmt(gapE) + "s up=" + fmt(gapU) + "s screen=${state.screen} chg=${state.charging} " +
                        "bat=${state.batteryPct}% wl=${if (heldBefore) "held" else "none"} $note"
                )
            } catch (e: Exception) {
                LogStore.append(this@KeepAwakeService, "KEEPAWAKE tick #$slot error: ${e.javaClass.simpleName}: ${e.message}")
            } finally {
                // Next tick is anchored to the start, on the uptime clock (same clock Handler used in Phase 2).
                handler.postAtTime(this, startUptime + nextSlot * TICK_MS)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (firstStart) {
            firstStart = false
            showForegroundNotification()
            running = true
            ticks = 0
            startedAtText = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

            val number = AlarmStore.nextBatchNumber(this)
            batchId = "K2-$number"
            startWall = System.currentTimeMillis()
            startUptime = SystemClock.uptimeMillis()
            lastRenewElapsed = SystemClock.elapsedRealtime()
            nextSlot = 1
            renewals = 0

            acquireLock()
            AlarmStore.append(
                this,
                AlarmRow(
                    type = "EVENT", batch = batchId, condition = "K2", total = SLOTS, api = "handler+wakelock",
                    actualMs = startWall, state = AlarmStore.deviceState(this),
                    wl = if (wakeLock?.isHeld == true) "held" else "none",
                    note = "service_start build=$BUILD slots=$SLOTS step=${TICK_MS / 1000}s lock_timeout=${LOCK_TIMEOUT_MS / 60000}min renew_every=${RENEW_EVERY_MS / 60000}min"
                )
            )
            for (k in 1..SLOTS) {
                AlarmStore.append(
                    this,
                    AlarmRow(type = "PLAN", batch = batchId, condition = "K2", idx = k, total = SLOTS,
                        api = "handler+wakelock", plannedMs = startWall + k * TICK_MS)
                )
            }
            LogStore.append(this, "KEEPAWAKE started batch=$batchId (60 slots, wake lock with renewal)")
            handler.postAtTime(tick, startUptime + TICK_MS)
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        LogStore.append(this, "KEEPAWAKE onTaskRemoved: app was swiped out of Recents (service not stopped by us)")
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        val wasHeld = wakeLock?.isHeld == true
        try {
            if (wasHeld) wakeLock?.release()
        } catch (e: Exception) {
            LogStore.append(this, "KEEPAWAKE release error: ${e.javaClass.simpleName}: ${e.message}")
        }
        wakeLock = null
        running = false
        AlarmStore.append(
            this,
            AlarmRow(
                type = "EVENT", batch = batchId, condition = "K2", actualMs = System.currentTimeMillis(),
                state = AlarmStore.deviceState(this),
                note = "service_stop ticks=$ticks renewals=$renewals lock_was_${if (wasHeld) "held" else "not_held"}_at_stop"
            )
        )
        LogStore.append(this, "KEEPAWAKE stopped batch=$batchId after $ticks ticks, $renewals renewals, wake lock was ${if (wasHeld) "held" else "NOT held"}")
        super.onDestroy()
    }

    // ----- helpers -----

    private fun fmt(x: Double): String = if (x < 0.0) "n/a" else String.format(Locale.US, "%.1f", x)

    private fun acquireLock() {
        try {
            val lock = wakeLock ?: run {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FleetPoC:k2").also {
                    it.setReferenceCounted(false)
                    wakeLock = it
                }
            }
            lock.acquire(LOCK_TIMEOUT_MS)
        } catch (e: Exception) {
            LogStore.append(this, "KEEPAWAKE wake lock acquire FAILED: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun showForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "FleetPoC service", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("FleetPoC K2 test running")
            .setContentText("Phase 3 keep-awake test $BUILD: wake lock with renewal")
            .setOngoing(true)
            .setContentIntent(open)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }
}
