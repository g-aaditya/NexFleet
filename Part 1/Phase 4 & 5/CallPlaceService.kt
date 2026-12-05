package com.fleetpoc.test

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * Phase 4, plan step 9 variant 1 (via_fgs): a short-lived foreground service that places the call.
 * Started by CallPlacer when the method is via_fgs. It places the call, stays up for 5 seconds, then stops itself.
 * Used only if direct_telecom fails from the background. Not compiled. THEORETICAL.
 */
class CallPlaceService : Service() {

    companion object {
        private const val CHANNEL_ID = "fleetpoc_service"
        private const val NOTIFICATION_ID = 2002

        fun start(
            context: Context, run: String, test: String, idx: Int, total: Int,
            number: String, simChoice: Int, lengthSec: Int
        ) {
            val intent = Intent(context, CallPlaceService::class.java)
                .putExtra(CallPlacer.EXTRA_RUN, run).putExtra(CallPlacer.EXTRA_TEST, test)
                .putExtra(CallPlacer.EXTRA_IDX, idx).putExtra(CallPlacer.EXTRA_TOTAL, total)
                .putExtra(CallPlacer.EXTRA_NUMBER, number).putExtra(CallPlacer.EXTRA_SIM, simChoice)
                .putExtra(CallPlacer.EXTRA_LENGTH, lengthSec)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                // Android may refuse to start a foreground service from the background. That is a result, so it is logged.
                CallStore.append(
                    context,
                    CallRow(type = "DIAL", run = run, test = test, idx = idx, total = total, event = "dial_result",
                        method = CallPlacer.M_FGS, note = "ERROR startForegroundService: ${e.javaClass.simpleName}: ${e.message}")
                )
                LogStore.append(context, "CALL via_fgs: service could not start: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        showForegroundNotification()
        if (intent != null) {
            try {
                CallPlacer.placeFromComponent(
                    this,
                    intent.getStringExtra(CallPlacer.EXTRA_RUN) ?: "",
                    intent.getStringExtra(CallPlacer.EXTRA_TEST) ?: "",
                    intent.getIntExtra(CallPlacer.EXTRA_IDX, 0),
                    intent.getIntExtra(CallPlacer.EXTRA_TOTAL, 0),
                    intent.getStringExtra(CallPlacer.EXTRA_NUMBER) ?: "",
                    intent.getIntExtra(CallPlacer.EXTRA_SIM, 0),
                    CallPlacer.M_FGS,
                    "fgs"
                )
            } catch (e: Exception) {
                LogStore.append(this, "CALL via_fgs error: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        Handler(Looper.getMainLooper()).postDelayed({ stopSelf() }, 5000L)
        return START_NOT_STICKY
    }

    private fun showForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "FleetPoC service", NotificationManager.IMPORTANCE_LOW))
        val notification: Notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("FleetPoC placing a test call")
            .setContentText("Phase 4 variant: call placed from a foreground service")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }
}
