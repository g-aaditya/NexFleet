package com.fleetpoc.test

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * Phase 2: a foreground service whose only job is to stay alive and write one log line per minute.
 *
 * Each line shows: tick number, process id (pid), the real seconds since the previous tick (gap),
 * whether the screen was on, and whether Android's Doze (idle) mode was active.
 * That lets us tell "service was killed" (lines stop, or pid changes) from "service lived but its timer was late".
 *
 * Deliberately NOT done here: no wake lock, no restart-after-kill (START_NOT_STICKY), so a kill is visible.
 */
class FleetService : Service() {

    companion object {
        private const val CHANNEL_ID = "fleetpoc_service"
        private const val NOTIFICATION_ID = 1001
        private const val TICK_MS = 60_000L

        @Volatile var running: Boolean = false
        @Volatile var startedAtText: String = ""
        @Volatile var ticks: Int = 0

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, FleetService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FleetService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var lastTickElapsed = 0L
    private var firstStart = true

    private val tick = object : Runnable {
        override fun run() {
            ticks++
            val now = SystemClock.elapsedRealtime()
            val gapSeconds = if (lastTickElapsed == 0L) 0.0 else (now - lastTickElapsed) / 1000.0
            lastTickElapsed = now
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val screen = if (pm.isInteractive) "on" else "off"
            LogStore.append(
                this@FleetService,
                "SERVICE tick #$ticks pid=${Process.myPid()} gap=${String.format(Locale.US, "%.1f", gapSeconds)}s " +
                    "screen=$screen idle=${pm.isDeviceIdleMode}"
            )
            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (firstStart) {
            firstStart = false
            showForegroundNotification()
            running = true
            ticks = 0
            startedAtText = java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(java.util.Date())
            val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            LogStore.append(
                this,
                "SERVICE started pid=${Process.myPid()} charging=${bm.isCharging} (tick every ${TICK_MS / 1000}s)"
            )
            handler.post(tick)
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        LogStore.append(this, "SERVICE onTaskRemoved: app was swiped out of Recents (service not stopped by us)")
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        running = false
        LogStore.append(this, "SERVICE stopped (onDestroy) pid=${Process.myPid()} after $ticks ticks")
        super.onDestroy()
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
            .setContentTitle("FleetPoC service running")
            .setContentText("Phase 2 test: writes a log line every minute")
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
