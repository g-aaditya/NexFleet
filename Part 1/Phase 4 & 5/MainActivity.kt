package com.fleetpoc.test

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.AdapterView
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
 * FleetPoC - Phase 4+5 (build 4.0-phase45).
 * The Phase 3 main screen is kept exactly as it was; the ONLY changes are this title, the description line and one button
 * that opens the new call-test screen (CallTestActivity).
 * Phase 3 text follows. Phase 1 + Phase 2 screen (device information, readiness, 2.1-diag service test, log) PLUS the Phase 3 section:
 * alarm batches (grid rows, overnight, close spacing, force stop), the K1 / K2 / K3 keep-awake tests, the watchdog,
 * a results summary and the CSV export. The whole screen is built in code. Not compiled. THEORETICAL.
 */
class MainActivity : AppCompatActivity() {

    /** One entry of the condition list. count / first delay / interval are only suggestions; the fields can be edited. */
    private data class Preset(val label: String, val condition: String, val count: Int, val firstSec: Int, val intervalSec: Int)

    private val presets = listOf(
        Preset("a  screen on, app open", "a_screen_on_app_open", 10, 60, 90),
        Preset("b  screen off, plugged in", "b_screen_off_plugged", 10, 90, 90),
        Preset("c  screen off, unplugged", "c_screen_off_unplugged", 10, 90, 90),
        Preset("d  app swiped from Recents", "d_swiped_from_recents", 10, 90, 90),
        Preset("e  battery saver on", "e_battery_saver", 10, 90, 90),
        Preset("f  locked with PIN, screen off", "f_locked_pin", 10, 90, 90),
        Preset("Overnight, plugged in (48 x 10 min)", "overnight_plugged", 48, 600, 600),
        Preset("Overnight, unplugged (48 x 10 min)", "overnight_unplugged", 48, 600, 600),
        Preset("Close spacing (15 x 2 min)", "close_spacing", 15, 120, 120),
        Preset("Force-stop test (5 x 2 min)", "force_stop", 5, 120, 120),
        Preset("Variant B  a  screen on, app open", "varB_a_screen_on_app_open", 10, 60, 90),
        Preset("Variant B  b  screen off, plugged in", "varB_b_screen_off_plugged", 10, 90, 90),
        Preset("Custom", "custom", 5, 60, 60)
    )

    private lateinit var logView: TextView
    private lateinit var readinessBox: LinearLayout
    private lateinit var serviceStatus: TextView
    private lateinit var alarmStatus: TextView
    private lateinit var resultText: TextView
    private lateinit var conditionSpinner: Spinner
    private lateinit var apiSpinner: Spinner
    private lateinit var countField: EditText
    private lateinit var firstField: EditText
    private lateinit var intervalField: EditText
    private var linesWritten = 0
    private val lastStates = mutableMapOf<String, ReadyState>()
    private var lastGreenCount = -1

    // Asks for the three phone permissions in one go.
    private val phonePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            LogStore.append(
                this,
                "Readiness: phone permission dialog result: " +
                    result.entries.joinToString { it.key.substringAfterLast('.') + "=" + it.value }
            )
            val stillDenied = ReadinessChecker.PHONE_PERMISSIONS.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            // If Android will not show the dialog any more, send the user to the App info page.
            if (stillDenied.isNotEmpty() && stillDenied.any { !shouldShowRequestPermissionRationale(it) }) {
                Toast.makeText(
                    this,
                    "Android will not ask again. In App info open Permissions > Phone and choose Allow.",
                    Toast.LENGTH_LONG
                ).show()
                openSettingsPage(ReadinessChecker.ID_PHONE)
            }
            renderReadiness()
        }

    // Asks for the notification permission (Android 13 and newer only).
    private val notificationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            LogStore.append(this, "Readiness: notification permission dialog result: granted=$granted")
            if (!granted) openSettingsPage(ReadinessChecker.ID_NOTIF)
            renderReadiness()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(16)
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "FleetPoC - Phase 4+5 (4.0-phase45)"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Test app: Phase 4+5 call tests are on their own screen (button below). The Phase 3 alarm tests, readiness and the Phase 2 service test are kept unchanged."
            textSize = 12f
        })
        root.addView(button("Open Phase 4+5 call tests") { startActivity(Intent(this, CallTestActivity::class.java)) })

        root.addView(heading("Device information"))
        root.addView(mono(infoText()))

        // ----- Phase 3: alarms -----
        root.addView(heading("Phase 3 - exact alarm batch"))
        alarmStatus = mono("")
        root.addView(alarmStatus)

        root.addView(label("Condition (fills the three fields below; you can still edit them)"))
        conditionSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, presets.map { it.label })
        }
        root.addView(conditionSpinner)

        countField = numberField("10")
        firstField = numberField("90")
        intervalField = numberField("90")
        root.addView(label("Number of alarms"))
        root.addView(countField)
        root.addView(label("First alarm in (seconds)"))
        root.addView(firstField)
        root.addView(label("Seconds between alarms"))
        root.addView(intervalField)

        conditionSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val p = presets[position]
                countField.setText(p.count.toString())
                firstField.setText(p.firstSec.toString())
                intervalField.setText(p.intervalSec.toString())
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        // Select the first entry so the fields are filled.
        conditionSpinner.setSelection(0)

        root.addView(label("Alarm API (leave on exact_idle unless the guide says otherwise)"))
        apiSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                context, android.R.layout.simple_spinner_dropdown_item,
                listOf(AlarmScheduler.API_EXACT_IDLE, AlarmScheduler.API_ALARM_CLOCK)
            )
        }
        root.addView(apiSpinner)

        root.addView(button("Schedule batch") { scheduleBatch() })
        root.addView(button("Cancel all pending alarms") { cancelAll() })
        root.addView(button("Refresh results summary") { renderReadiness() })
        resultText = mono("")
        root.addView(resultText)

        // ----- Phase 3: keep-awake tests -----
        root.addView(heading("Phase 3 - keep-awake tests (60 minutes each)"))
        root.addView(label("K1: alarm chain, no service, no wake lock"))
        root.addView(button("Start K1") { startChain(AlarmScheduler.MODE_K1) })
        root.addView(label("K2: foreground service + wake lock with renewal"))
        root.addView(button("Start K2") { startK2() })
        root.addView(button("Stop K2") { stopK2() })
        root.addView(label("K3: alarm chain + 20 s work lock every 5th slot (only if K1 failed)"))
        root.addView(button("Start K3") { startChain(AlarmScheduler.MODE_K3) })

        // ----- Phase 3: watchdog -----
        root.addView(heading("Phase 3 - 15-minute watchdog (run it alone)"))
        root.addView(button("Start watchdog") { WatchdogWorker.start(this); renderReadiness() })
        root.addView(button("Stop watchdog") { WatchdogWorker.stop(this); renderReadiness() })

        root.addView(heading("Phase 3 - results file"))
        root.addView(button("Export results CSV (to Downloads folder)") { exportCsv() })

        // ----- Phase 2: Readiness section (unchanged) -----
        root.addView(heading("Readiness (live)"))
        root.addView(button("Refresh readiness") { renderReadiness() })
        readinessBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(readinessBox)

        // ----- Phase 2: Foreground service test (kept; this is the 2.1-diag service, not K2) -----
        root.addView(heading("Phase 2 service test (kept from 2.1-diag)"))
        serviceStatus = mono("")
        root.addView(serviceStatus)
        root.addView(button("Start Phase 2 service - NO wake lock") { startService(false) })
        root.addView(button("Start Phase 2 service - WITH wake lock") { startService(true) })
        root.addView(button("Stop Phase 2 service") { stopService() })

        root.addView(heading("Actions"))
        root.addView(button("Write test log line") { writeTestLine() })
        root.addView(button("Export log (to Downloads folder)") { exportLog() })
        root.addView(button("Refresh log view") { refreshLog() })

        root.addView(heading("Log (last 200 lines)"))
        logView = mono("")
        root.addView(logView)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        LogStore.append(this, "App opened. Version ${DeviceInfo.appVersion(this)}")
        refreshLog()
    }

    // Runs every time the user comes back from a settings page, so the list updates by itself.
    override fun onResume() {
        super.onResume()
        renderReadiness()
    }

    // ----- Phase 3: buttons -----

    private fun scheduleBatch() {
        val count = countField.text.toString().trim().toIntOrNull()
        val first = firstField.text.toString().trim().toIntOrNull()
        val interval = intervalField.text.toString().trim().toIntOrNull()
        if (count == null || first == null || interval == null || count < 1 || count > 200 || first < 5 || interval < 5) {
            Toast.makeText(this, "Check the numbers: count 1-200, first delay at least 5 s, interval at least 5 s.", Toast.LENGTH_LONG).show()
            return
        }
        val condition = presets[conditionSpinner.selectedItemPosition].condition
        val api = apiSpinner.selectedItem.toString()
        LogStore.append(this, "Phase 3: Schedule batch tapped (condition=$condition count=$count first=${first}s interval=${interval}s api=$api)")
        val text = AlarmScheduler.startBatch(this, condition, count, first, interval, api)
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
        renderReadiness()
    }

    private fun cancelAll() {
        LogStore.append(this, "Phase 3: Cancel all tapped")
        Toast.makeText(this, AlarmScheduler.cancelAll(this), Toast.LENGTH_LONG).show()
        renderReadiness()
    }

    private fun startChain(mode: String) {
        val api = apiSpinner.selectedItem.toString()
        LogStore.append(this, "Phase 3: Start $mode tapped (api=$api)")
        val text = AlarmScheduler.startChain(this, mode, api)
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
        renderReadiness()
    }

    private fun startK2() {
        if (KeepAwakeService.running) {
            Toast.makeText(this, "K2 is already running. Tap Stop K2 first.", Toast.LENGTH_SHORT).show()
            return
        }
        LogStore.append(this, "Phase 3: Start K2 tapped")
        KeepAwakeService.start(this)
        alarmStatus.postDelayed({ renderReadiness() }, 1500)
    }

    private fun stopK2() {
        LogStore.append(this, "Phase 3: Stop K2 tapped")
        KeepAwakeService.stop(this)
        alarmStatus.postDelayed({ renderReadiness() }, 1000)
    }

    private fun exportCsv() {
        val name = AlarmStore.exportCsvToDownloads(this)
        if (name != null) {
            LogStore.append(this, "Exported results CSV to Download/$name")
            Toast.makeText(this, "Saved to Download/$name", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "CSV export FAILED - see the log below", Toast.LENGTH_LONG).show()
        }
        refreshLog()
    }

    // ----- Phase 2: Readiness screen (unchanged) plus Phase 3 status lines -----

    private fun renderReadiness() {
        readinessBox.removeAllViews()
        val items = ReadinessChecker.check(this)
        var greenCount = 0
        for (item in items) {
            if (item.state == ReadyState.GREEN) greenCount++
            val before = lastStates[item.id]
            if (before != item.state) {
                LogStore.append(this, "Readiness: ${item.id} ${before ?: "first-seen"} -> ${item.state} (${item.detail})")
                lastStates[item.id] = item.state
            }
            readinessBox.addView(itemRow(item))
        }
        readinessBox.addView(TextView(this).apply {
            text = "Green: $greenCount of ${items.size}"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(8), 0, 0)
        })
        if (greenCount != lastGreenCount) {
            if (greenCount == items.size) LogStore.append(this, "Readiness: ALL ${items.size} ITEMS GREEN")
            lastGreenCount = greenCount
        }

        serviceStatus.text = if (FleetService.running) {
            "RUNNING since ${FleetService.startedAtText} - ticks so far: ${FleetService.ticks} - wake lock: ${FleetService.wakeLockMode}"
        } else {
            "NOT RUNNING"
        }

        val exact = if (AlarmScheduler.canSchedule(this)) "ALLOWED" else "NOT ALLOWED (Readiness item 3 is RED)"
        val k2 = if (KeepAwakeService.running) {
            "RUNNING since ${KeepAwakeService.startedAtText} (batch ${KeepAwakeService.batchId}, ticks ${KeepAwakeService.ticks} of 60)"
        } else {
            "not running"
        }
        alarmStatus.text = "Exact alarms: $exact\nK2 service: $k2"
        resultText.text = AlarmStore.summary(this)
        refreshLog()
    }

    private fun itemRow(item: ReadinessItem): LinearLayout {
        val green = item.state == ReadyState.GREEN
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(4))
            addView(TextView(context).apply {
                text = (if (green) "[GREEN] " else "[RED] ") + item.label + if (item.required) "" else " - not required"
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(if (green) Color.rgb(0, 120, 0) else Color.rgb(200, 0, 0))
            })
            addView(TextView(context).apply {
                text = item.detail
                typeface = Typeface.MONOSPACE
                textSize = 11f
            })
            addView(Button(context).apply {
                text = if (green) "Open settings page" else "Fix"
                isAllCaps = false
                setOnClickListener { onFix(item.id) }
            })
        }
    }

    private fun onFix(id: String) {
        LogStore.append(this, "Readiness: Fix tapped for $id")
        when (id) {
            ReadinessChecker.ID_PHONE -> phonePermissionLauncher.launch(ReadinessChecker.PHONE_PERMISSIONS)
            ReadinessChecker.ID_NOTIF -> {
                val needsDialog = Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                if (needsDialog) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openSettingsPage(id)
                }
            }
            else -> openSettingsPage(id)
        }
        refreshLog()
    }

    private fun openSettingsPage(id: String) {
        val opened = SettingsLinks.open(this, id)
        LogStore.append(this, "Readiness: settings page opened for $id -> $opened")
    }

    // ----- Phase 2: service buttons (unchanged) -----

    private fun startService(withWakeLock: Boolean) {
        if (FleetService.running) {
            Toast.makeText(this, "Service is already running. Tap Stop first.", Toast.LENGTH_SHORT).show()
            return
        }
        LogStore.append(this, "Service: Start tapped (wake lock requested: $withWakeLock)")
        FleetService.start(this, withWakeLock)
        // The service needs a moment to start, then the status line is refreshed.
        serviceStatus.postDelayed({ renderReadiness() }, 1500)
    }

    private fun stopService() {
        LogStore.append(this, "Service: Stop tapped")
        FleetService.stop(this)
        serviceStatus.postDelayed({ renderReadiness() }, 1000)
    }

    // ----- Phase 1 code below (unchanged) -----

    private fun writeTestLine() {
        linesWritten++
        LogStore.append(this, "Manual test line #$linesWritten (button taps since the app was opened)")
        refreshLog()
    }

    private fun exportLog() {
        val header = "FleetPoC device report\n" + infoText() + "\n\n----- LOG -----\n"
        val name = LogStore.exportToDownloads(this, header)
        if (name != null) {
            LogStore.append(this, "Exported log to Download/$name")
            Toast.makeText(this, "Saved to Download/$name", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "Export FAILED - see the log below", Toast.LENGTH_LONG).show()
        }
        refreshLog()
    }

    private fun refreshLog() {
        val text = LogStore.readAll(this).trimEnd().lines().takeLast(200).joinToString("\n")
        logView.text = if (text.isBlank()) "(log is empty)" else text
    }

    private fun infoText(): String =
        DeviceInfo.lines(this).joinToString("\n") { (k, v) -> k.padEnd(20) + v }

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
