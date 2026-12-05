package com.fleetpoc.test

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * FleetPoC - Phase 4 + 5 call tests (build 4.0-phase45). A separate screen, opened from a button on the main screen,
 * so the Phase 1-3 screen stays as it was.
 *
 *  Phase 4 (both phones): peer number, Call now, alarm -> call batches, End call now, call watcher, SIM and method choice.
 *  Phase 5 (Phone B only, LOCKED BY PROCESS until you authorise it): the expected-call window and auto-answer.
 *
 * Built in code, like the other screens. Not compiled. THEORETICAL.
 */
class CallTestActivity : AppCompatActivity() {

    private lateinit var statusView: TextView
    private lateinit var summaryView: TextView
    private lateinit var logView: TextView
    private lateinit var testField: EditText
    private lateinit var peerField: EditText
    private lateinit var callNumberField: EditText
    private lateinit var lengthField: EditText
    private lateinit var countField: EditText
    private lateinit var firstField: EditText
    private lateinit var intervalField: EditText
    private lateinit var clockField: EditText
    private lateinit var simSpinner: Spinner
    private lateinit var methodSpinner: Spinner
    private lateinit var phase5Field: EditText
    private lateinit var windowField: EditText
    private lateinit var expectedLenField: EditText
    private lateinit var policySpinner: Spinner

    private val callLogLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            LogStore.append(this, "Phase 5: READ_CALL_LOG dialog result: granted=$granted")
            CallStore.append(this, CallRow(type = "EVENT", event = "read_call_log_dialog", note = "granted=$granted"))
            if (!granted) {
                Toast.makeText(
                    this,
                    "Not granted. If Android shows no dialog, open App info > Permissions > Call logs. " +
                        "Note what you see (a 'restricted setting' message is a finding).",
                    Toast.LENGTH_LONG
                ).show()
            }
            refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(16)
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "FleetPoC - Phase 4+5 call tests (4.0-phase45)"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
        })
        root.addView(label("Written, not compiled by the author. Calls go ONLY to the saved peer number (allow-list). Phase 5 stays locked until you authorise it."))

        statusView = mono("")
        root.addView(heading("Status"))
        root.addView(statusView)
        root.addView(button("Refresh status") { refresh() })

        // ----- test id -----
        root.addView(heading("Test id (written on every CSV row from now on)"))
        testField = EditText(this).apply { setText(CallStore.test(context)); textSize = 14f }
        root.addView(testField)
        root.addView(button("Set test id") { syncTest(); Toast.makeText(this, "Test id: ${CallStore.test(this)}", Toast.LENGTH_SHORT).show() })

        // ----- peer -----
        root.addView(heading("1. Peer number (the only number this app will call)"))
        root.addView(label("On Phone A: Phone B's number. On Phone B: Phone A's number. Digits, spaces, + and - only."))
        peerField = EditText(this).apply { setText(AllowList.peer(context)); inputType = InputType.TYPE_CLASS_PHONE; textSize = 14f }
        root.addView(peerField)
        root.addView(button("Save peer number") { savePeer() })

        // ----- watcher -----
        root.addView(heading("2. Call watcher (start it on BOTH phones before the call tests)"))
        root.addView(button("Start call watcher") { startWatcher() })
        root.addView(button("Stop call watcher") { stopWatcher() })

        // ----- calling -----
        root.addView(heading("3. Place a call (Phase 4)"))
        root.addView(label("Number to call (leave empty = the peer). Type a DIFFERENT number only for the allow-list refusal test."))
        callNumberField = EditText(this).apply { inputType = InputType.TYPE_CLASS_PHONE; textSize = 14f }
        root.addView(callNumberField)
        root.addView(label("SIM (index 0 = default)"))
        simSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, CallPlacer.simLabels(context))
        }
        root.addView(simSpinner)
        root.addView(label("Method (leave on direct_telecom unless the guide sends you to a variant)"))
        methodSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, CallPlacer.METHODS)
        }
        root.addView(methodSpinner)
        root.addView(label("Call length in seconds, from the dial request (0 = NO automatic hang-up; only for Phase 5 tests T5/T6)"))
        lengthField = numberField("30")
        root.addView(lengthField)
        root.addView(button("Call now") { callNow() })
        root.addView(button("End current call now") { endNow() })

        // ----- batch -----
        root.addView(heading("4. Alarm -> call batch (Phase 4; also used to drive Phase 5 calls from Phone A)"))
        root.addView(label("Number of calls (1-50)"))
        countField = numberField("10")
        root.addView(countField)
        root.addView(label("First call in (seconds)"))
        firstField = numberField("60")
        root.addView(firstField)
        root.addView(label("Seconds between calls (at least length + 20)"))
        intervalField = numberField("120")
        root.addView(intervalField)
        root.addView(label("OR first call at clock time HH:mm:ss (24-hour; optional; overrides 'first call in')"))
        clockField = EditText(this).apply { inputType = InputType.TYPE_CLASS_DATETIME; textSize = 14f }
        root.addView(clockField)
        root.addView(button("Schedule call batch") { scheduleBatch() })
        root.addView(button("Cancel all pending call alarms") { cancelAll() })

        // ----- phase 5 -----
        root.addView(heading("5. Auto-answer (Phase 5, Phone B). DO NOT USE until Phase 4 has your verdict AND you have authorised Phase 5."))
        root.addView(label("Type PHASE5 here to confirm you have that authorisation (a speed bump, not a lock)"))
        phase5Field = EditText(this).apply { textSize = 14f }
        root.addView(phase5Field)
        root.addView(label("Window (minutes) starting when you tap Open window"))
        windowField = numberField("5")
        root.addView(windowField)
        root.addView(label("Expected call length (seconds). Safety hang-up = this + 30 s"))
        expectedLenField = numberField("30")
        root.addView(expectedLenField)
        root.addView(label("If the caller's number cannot be read"))
        policySpinner = Spinner(this).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, ExpectedCalls.POLICIES)
        }
        root.addView(policySpinner)
        root.addView(button("Open expected-call window") { openWindow() })
        root.addView(button("Close window") { closeWindow() })
        root.addView(button("Ask for Call-log permission (optional test T3b)") { askCallLog() })

        // ----- results -----
        root.addView(heading("Results"))
        summaryView = mono("")
        root.addView(summaryView)
        root.addView(button("Export call CSV (to Downloads folder)") { exportCsv() })
        root.addView(button("Export log (to Downloads folder)") { exportLog() })
        root.addView(heading("Log (last 60 lines)"))
        logView = mono("")
        root.addView(logView)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        LogStore.append(this, "Call test screen opened. Version ${DeviceInfo.appVersion(this)}")
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    // ----- helpers for the buttons -----

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun syncTest(): String {
        val t = testField.text.toString().trim()
        CallStore.setTest(this, t)
        return t
    }

    private fun intOf(field: EditText): Int? = field.text.toString().trim().toIntOrNull()

    private fun numberToCall(): String {
        val typed = callNumberField.text.toString().trim()
        return if (typed.isEmpty()) AllowList.peer(this) else typed
    }

    private fun savePeer() {
        syncTest()
        val error = AllowList.setPeer(this, peerField.text.toString())
        if (error != null) {
            toast(error)
        } else {
            LogStore.append(this, "Peer number saved: ${AllowList.mask(AllowList.peer(this))}")
            CallStore.append(this, CallRow(type = "EVENT", event = "peer_saved", numberSeen = AllowList.mask(AllowList.peer(this))))
            toast("Peer saved: ${AllowList.mask(AllowList.peer(this))}")
        }
        refresh()
    }

    private fun startWatcher() {
        syncTest()
        LogStore.append(this, "Call watcher: Start tapped")
        CallWatchService.start(this)
        statusView.postDelayed({ refresh() }, 1500)
    }

    private fun stopWatcher() {
        LogStore.append(this, "Call watcher: Stop tapped")
        CallWatchService.stop(this)
        statusView.postDelayed({ refresh() }, 1000)
    }

    private fun callNow() {
        val test = syncTest()
        val length = intOf(lengthField)
        if (length == null || length < 0 || length > 600) {
            toast("Call length must be 0-600 seconds.")
            return
        }
        val run = CallStore.nextRunId(this)
        LogStore.append(this, "Call now tapped (run=$run test=$test length=${length}s)")
        val text = CallPlacer.requestCall(
            this, run, test, 1, 1, numberToCall(), simSpinner.selectedItemPosition,
            methodSpinner.selectedItem.toString(), length, "ui", 0L
        )
        toast(if (length == 0) "$text (NO automatic hang-up: end it yourself)" else text)
        refresh()
    }

    private fun endNow() {
        val test = syncTest()
        LogStore.append(this, "End current call tapped")
        CallPlacer.endCallNow(this, "button", "", test, 0L)
        toast("End call requested. Read the result in the log below.")
        refresh()
    }

    private fun scheduleBatch() {
        val test = syncTest()
        val count = intOf(countField)
        val first = intOf(firstField)
        val interval = intOf(intervalField)
        val length = intOf(lengthField)
        if (count == null || first == null || interval == null || length == null || interval < 5 || length < 0 || length > 600) {
            toast("Check the numbers (count, first, interval, length).")
            return
        }
        LogStore.append(this, "Schedule call batch tapped (test=$test count=$count first=${first}s interval=${interval}s length=${length}s)")
        toast(
            CallPlacer.startBatch(
                this, test, count, first, interval, length, numberToCall(),
                simSpinner.selectedItemPosition, methodSpinner.selectedItem.toString(), clockField.text.toString()
            )
        )
        refresh()
    }

    private fun cancelAll() {
        syncTest()
        toast(CallPlacer.cancelAll(this))
        refresh()
    }

    private fun confirmedPhase5(): Boolean {
        if (phase5Field.text.toString().trim() != "PHASE5") {
            toast("Phase 5 is locked. Type PHASE5 in the box only after you have authorised Phase 5.")
            return false
        }
        return true
    }

    private fun openWindow() {
        syncTest()
        if (!confirmedPhase5()) return
        val minutes = intOf(windowField)
        val length = intOf(expectedLenField)
        if (minutes == null || length == null) {
            toast("Check the window and length numbers.")
            return
        }
        if (!CallWatchService.running) {
            CallWatchService.start(this)
            toast("The call watcher was not running; starting it. Tap Open window again in 3 seconds.")
            statusView.postDelayed({ refresh() }, 1500)
            return
        }
        toast(ExpectedCalls.open(this, minutes, length, policySpinner.selectedItem.toString()))
        refresh()
    }

    private fun closeWindow() {
        syncTest()
        toast(ExpectedCalls.close(this))
        refresh()
    }

    private fun askCallLog() {
        syncTest()
        if (!confirmedPhase5()) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) {
            toast("READ_CALL_LOG is already granted.")
            return
        }
        LogStore.append(this, "Phase 5: asking for READ_CALL_LOG (optional test T3b)")
        callLogLauncher.launch(Manifest.permission.READ_CALL_LOG)
    }

    private fun exportCsv() {
        val name = CallStore.exportCsvToDownloads(this)
        if (name != null) {
            LogStore.append(this, "Exported call CSV to Download/$name")
            toast("Saved to Download/$name")
        } else {
            toast("CSV export FAILED - see the log below")
        }
        refresh()
    }

    private fun exportLog() {
        val header = "FleetPoC device report\n" +
            DeviceInfo.lines(this).joinToString("\n") { (k, v) -> k.padEnd(20) + v } + "\n\n----- LOG -----\n"
        val name = LogStore.exportToDownloads(this, header)
        if (name != null) {
            LogStore.append(this, "Exported log to Download/$name")
            toast("Saved to Download/$name")
        } else {
            toast("Export FAILED - see the log below")
        }
        refresh()
    }

    // ----- status -----

    private fun refresh() {
        val phone = ReadinessChecker.check(this).firstOrNull { it.id == ReadinessChecker.ID_PHONE }
        val overlay = Settings.canDrawOverlays(this)
        val fullScreen = if (Build.VERSION.SDK_INT >= 34) {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).canUseFullScreenIntent().toString()
        } else "n/a"
        val callLog = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
        statusView.text =
            "Phone-call permissions: ${phone?.state} (${phone?.detail})\n" +
                "Exact alarms: ${if (AlarmScheduler.canSchedule(this)) "ALLOWED" else "NOT ALLOWED (Readiness item 3 is RED)"}\n" +
                "Call watcher: " + (if (CallWatchService.running) "RUNNING since ${CallWatchService.startedAtText}" else "not running" +
                    (if (CallWatchService.lastError.isNotEmpty()) " (last error: ${CallWatchService.lastError})" else "")) + "\n" +
                "Peer number: ${if (AllowList.peer(this).isEmpty()) "NOT SAVED" else AllowList.mask(AllowList.peer(this))}\n" +
                "Test id: ${CallStore.test(this).ifEmpty { "(not set)" }}\n" +
                "Auto-answer window: ${ExpectedCalls.describe(this)}\n" +
                "Display over other apps: $overlay | full-screen intent allowed: $fullScreen | READ_CALL_LOG granted: $callLog"
        summaryView.text = CallStore.summary(this)
        val text = LogStore.readAll(this).trimEnd().lines().takeLast(60).joinToString("\n")
        logView.text = if (text.isBlank()) "(log is empty)" else text
    }

    // ----- small view helpers (same style as the other screens) -----

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun heading(label: String) = TextView(this).apply {
        text = label
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(16), 0, dp(4))
    }

    private fun label(content: String) = TextView(this).apply {
        text = content
        textSize = 12f
        setPadding(0, dp(6), 0, 0)
    }

    private fun numberField(initial: String) = EditText(this).apply {
        setText(initial)
        inputType = InputType.TYPE_CLASS_NUMBER
        textSize = 14f
    }

    private fun mono(content: String) = TextView(this).apply {
        text = content
        typeface = Typeface.MONOSPACE
        textSize = 12f
        setTextIsSelectable(true)
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onClick() }
    }
}
