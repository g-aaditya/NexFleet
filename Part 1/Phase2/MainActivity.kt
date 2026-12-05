package com.fleetpoc.test

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * FleetPoC - Phase 2.
 * Phase 1 screen (device information, log viewer, three buttons) PLUS a Readiness section and a service test.
 * The whole screen is built in code, so the template's layout XML file is not used.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var logView: TextView
    private lateinit var readinessBox: LinearLayout
    private lateinit var serviceStatus: TextView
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
            text = "FleetPoC - Phase 2"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Test app: readiness checks and a 1-hour foreground service test."
            textSize = 12f
        })

        root.addView(heading("Device information"))
        root.addView(mono(infoText()))

        // ----- Phase 2: Readiness section -----
        root.addView(heading("Readiness (live)"))
        root.addView(button("Refresh readiness") { renderReadiness() })
        readinessBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(readinessBox)

        // ----- Phase 2: Foreground service test -----
        root.addView(heading("Foreground service (1-hour test)"))
        serviceStatus = mono("")
        root.addView(serviceStatus)
        root.addView(button("Start service") { startService() })
        root.addView(button("Stop service") { stopService() })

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

    // ----- Phase 2: Readiness screen -----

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
            "RUNNING since ${FleetService.startedAtText} - ticks so far: ${FleetService.ticks}"
        } else {
            "NOT RUNNING"
        }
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

    // ----- Phase 2: service buttons -----

    private fun startService() {
        if (FleetService.running) {
            Toast.makeText(this, "Service is already running", Toast.LENGTH_SHORT).show()
            return
        }
        LogStore.append(this, "Service: Start tapped")
        FleetService.start(this)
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
