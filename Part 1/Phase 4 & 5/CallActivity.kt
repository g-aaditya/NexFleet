package com.fleetpoc.test

import android.app.Activity
import android.os.Bundle

/**
 * Phase 4, plan step 9 variants 2 and 3 only (via_fullscreen, via_overlay). Invisible: it places the call and closes at once.
 * Used only if direct_telecom fails from the background. Not compiled. THEORETICAL.
 */
class CallActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Allow it to appear over the lock screen and switch the screen on (needed for the full-screen-intent variant).
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        val i = intent
        val method = i.getStringExtra(CallPlacer.EXTRA_METHOD) ?: CallPlacer.M_FULLSCREEN
        try {
            CallPlacer.placeFromComponent(
                this,
                i.getStringExtra(CallPlacer.EXTRA_RUN) ?: "",
                i.getStringExtra(CallPlacer.EXTRA_TEST) ?: "",
                i.getIntExtra(CallPlacer.EXTRA_IDX, 0),
                i.getIntExtra(CallPlacer.EXTRA_TOTAL, 0),
                i.getStringExtra(CallPlacer.EXTRA_NUMBER) ?: "",
                i.getIntExtra(CallPlacer.EXTRA_SIM, 0),
                method,
                "activity"
            )
        } catch (e: Exception) {
            LogStore.append(this, "CALL activity error: ${e.javaClass.simpleName}: ${e.message}")
        }
        finish()
    }
}
