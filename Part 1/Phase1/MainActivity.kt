package com.fleetpoc.test

import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * FleetPoC - Phase 1.
 * One screen: device information, a log viewer, and three buttons.
 * The whole screen is built in code, so the template's layout XML file is not used.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var logView: TextView
    private var linesWritten = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(16)
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "FleetPoC - Phase 1"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Test app: build, install, log. It does nothing else yet."
            textSize = 12f
        })

        root.addView(heading("Device information"))
        root.addView(mono(infoText()))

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
