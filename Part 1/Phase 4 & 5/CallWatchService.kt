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
import android.os.IBinder
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase 4 + 5: the foreground service that hosts CallWatcher (and, through it, the Phone B auto-answer).
 * Start it on BOTH phones before the call tests: Phone A's log of OFFHOOK / IDLE and Phone B's log of RINGING / OFFHOOK / IDLE
 * are the evidence. It holds no standing wake lock (Phase 3 decision: alarm-wake only). If Android stops it, nothing restarts it
 * (START_NOT_STICKY, same as the Phase 3 services): that would show up as missing STATE rows, which is a result.
 * Not compiled. THEORETICAL.
 */
class CallWatchService : Service() {

    companion object {
        private const val CHANNEL_ID = "fleetpoc_service"
        private const val NOTIFICATION_ID = 2001

        @Volatile var running: Boolean = false
        @Volatile var startedAtText: String = ""
        @Volatile var lastError: String = ""

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, CallWatchService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CallWatchService::class.java))
        }
    }

    private var watcher: CallWatcher? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (watcher == null) {
            showForegroundNotification()
            val w = CallWatcher(this)
            val result = w.start()
            if (result == "ok") {
                watcher = w
                running = true
                lastError = ""
                startedAtText = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                LogStore.append(this, "CALLWATCH service started")
            } else {
                lastError = result
                running = false
                LogStore.append(this, "CALLWATCH service could NOT start: $result")
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        LogStore.append(this, "CALLWATCH onTaskRemoved: app was swiped out of Recents (service not stopped by us)")
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        watcher?.stop()
        watcher = null
        running = false
        LogStore.append(this, "CALLWATCH service stopped")
        super.onDestroy()
    }

    private fun showForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "FleetPoC service", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, CallTestActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("FleetPoC call watcher running")
            .setContentText("Phase 4/5 test: logging call states")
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
