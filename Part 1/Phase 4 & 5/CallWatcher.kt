package com.fleetpoc.test

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * Phase 4 + 5: watches this phone's call state and writes every change to the CSV.
 *
 * Two independent sources are logged, because we do not know which one is reliable on each phone (UNVERIFIED):
 *   cb = TelephonyCallback.CallStateListener  (state only, no number)
 *   bc = ACTION_PHONE_STATE_CHANGED broadcast (state, and the caller's number only if Android supplies it;
 *        without the Call log permission it is expected to be missing: that is OQ-3)
 * The first source to report a change drives the logic; the second one is logged as "state_dup".
 *
 * What it can and cannot see (THEORETICAL until the logs show it): RINGING, OFFHOOK, IDLE. OFFHOOK starts when a call is
 * dialing OR connected, so on the CALLING phone it very probably does NOT show the moment the other side answers.
 * On the RECEIVING phone, RINGING -> OFFHOOK is the answer. AudioManager.mode is logged at each change as a free diagnostic.
 *
 * This runs inside CallWatchService (a foreground service). Phone A and Phone B both run it in Phase 4.
 */
class CallWatcher(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private val autoAnswer = AutoAnswer(context, handler)
    private var telephony: TelephonyManager? = null
    private var callback: StateCallback? = null
    private var receiver: BroadcastReceiver? = null
    private var lastState = -1
    private var lastNumber: String? = null
    private var currentRun = ""
    private var ringAtMs = 0L
    private var offhookAtMs = 0L
    private var started = false

    private inner class StateCallback : TelephonyCallback(), TelephonyCallback.CallStateListener {
        override fun onCallStateChanged(state: Int) {
            onRawState("cb", state, null)
        }
    }

    /** Returns "ok", or the reason it could not start. */
    @SuppressLint("MissingPermission")
    fun start(): String {
        if (started) return "ok"
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return "READ_PHONE_STATE is not granted (Readiness item 1)"
        }
        val tm = context.getSystemService(TelephonyManager::class.java) ?: return "no TelephonyManager"
        telephony = tm
        lastState = CallPlacer.callStateNow(context)

        val cb = StateCallback()
        try {
            tm.registerTelephonyCallback(ContextCompat.getMainExecutor(context), cb)
            callback = cb
        } catch (e: Exception) {
            return "registerTelephonyCallback failed: ${e.javaClass.simpleName}: ${e.message}"
        }
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                onBroadcast(i)
            }
        }
        try {
            val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(r, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(r, filter)
            }
            receiver = r
        } catch (e: Exception) {
            LogStore.append(context, "CALLWATCH broadcast receiver could not be registered: ${e.javaClass.simpleName}: ${e.message}")
        }
        started = true
        CallStore.append(
            context,
            CallRow(type = "EVENT", event = "watcher_start", callState = CallPlacer.stateName(lastState), audioMode = audioMode(),
                note = "sources=cb" + (if (receiver != null) "+bc" else "") + " sims=" + CallPlacer.simLabels(context).joinToString(" / "))
        )
        LogStore.append(context, "CALLWATCH started, state=${CallPlacer.stateName(lastState)}")
        return "ok"
    }

    fun stop() {
        if (!started) return
        try {
            callback?.let { telephony?.unregisterTelephonyCallback(it) }
        } catch (e: Exception) {
            LogStore.append(context, "CALLWATCH unregister callback error: ${e.javaClass.simpleName}: ${e.message}")
        }
        try {
            receiver?.let { context.unregisterReceiver(it) }
        } catch (e: Exception) {
            LogStore.append(context, "CALLWATCH unregister receiver error: ${e.javaClass.simpleName}: ${e.message}")
        }
        callback = null
        receiver = null
        started = false
        CallStore.append(context, CallRow(type = "EVENT", event = "watcher_stop"))
        LogStore.append(context, "CALLWATCH stopped")
    }

    private fun onBroadcast(intent: Intent) {
        val text = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val st = when (text) {
            TelephonyManager.EXTRA_STATE_IDLE -> TelephonyManager.CALL_STATE_IDLE
            TelephonyManager.EXTRA_STATE_RINGING -> TelephonyManager.CALL_STATE_RINGING
            TelephonyManager.EXTRA_STATE_OFFHOOK -> TelephonyManager.CALL_STATE_OFFHOOK
            else -> return
        }
        @Suppress("DEPRECATION")
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        onRawState("bc", st, number)
    }

    private fun onRawState(source: String, state: Int, number: String?) {
        val now = System.currentTimeMillis()
        val prev = lastState
        val isNew = state != prev

        if (isNew) {
            lastState = state
            when (state) {
                TelephonyManager.CALL_STATE_RINGING -> {
                    lastNumber = null
                    ringAtMs = now
                    currentRun = CallStore.nextIncomingId(context)
                }
                TelephonyManager.CALL_STATE_OFFHOOK -> {
                    offhookAtMs = now
                    if (prev != TelephonyManager.CALL_STATE_RINGING) {
                        // This phone started the call. Link the rows to the dial request if there was one just now.
                        val since = CallStore.sinceDialS(context, now)
                        currentRun = if (since in 0.0..90.0) CallStore.lastDialRun(context) else "O-unlinked"
                    }
                }
                else -> {}
            }
        }
        if (!number.isNullOrBlank()) lastNumber = number

        CallStore.append(
            context,
            CallRow(
                type = "STATE", run = currentRun, event = if (isNew) "state_change" else "state_dup", actualMs = now,
                sinceDialS = CallStore.sinceDialS(context, now), callState = CallPlacer.stateName(state),
                numberSeen = if (number.isNullOrBlank()) "" else AllowList.mask(number),
                numberSrc = if (number.isNullOrBlank()) "" else source,
                audioMode = audioMode(), note = "src=$source prev=${CallPlacer.stateName(prev)}"
            )
        )
        if (!isNew) return
        LogStore.append(context, "CALLWATCH $source ${CallPlacer.stateName(prev)} -> ${CallPlacer.stateName(state)} run=$currentRun")

        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                autoAnswer.onRinging(prev, currentRun, ringAtMs) { lastNumber }
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                if (prev == TelephonyManager.CALL_STATE_RINGING) {
                    CallStore.append(
                        context,
                        CallRow(type = "EVENT", run = currentRun, event = "incoming_connected", actualMs = now, callState = "OFFHOOK",
                            audioMode = audioMode(),
                            note = "ring_to_offhook_s=" + String.format(Locale.US, "%.1f", (now - ringAtMs) / 1000.0))
                    )
                    autoAnswer.onOffhook(currentRun, now)
                }
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                val ringPart = if (ringAtMs > 0L && prev != -1) " ring_to_idle_s=" + String.format(Locale.US, "%.1f", (now - ringAtMs) / 1000.0) else ""
                val offPart = if (offhookAtMs > 0L) " offhook_to_idle_s=" + String.format(Locale.US, "%.1f", (now - offhookAtMs) / 1000.0) else ""
                CallStore.append(
                    context,
                    CallRow(type = "EVENT", run = currentRun, event = "call_end", actualMs = now,
                        sinceDialS = CallStore.sinceDialS(context, now), callState = "IDLE", audioMode = audioMode(),
                        note = "prev=${CallPlacer.stateName(prev)}$ringPart$offPart")
                )
                autoAnswer.onIdle(currentRun, now)
                currentRun = ""
                ringAtMs = 0L
                offhookAtMs = 0L
            }
        }
    }

    private fun audioMode(): String {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            when (val m = am.mode) {
                AudioManager.MODE_NORMAL -> "NORMAL"
                AudioManager.MODE_RINGTONE -> "RINGTONE"
                AudioManager.MODE_IN_CALL -> "IN_CALL"
                AudioManager.MODE_IN_COMMUNICATION -> "IN_COMMUNICATION"
                else -> "mode$m"
            }
        } catch (e: Exception) {
            "err"
        }
    }
}
