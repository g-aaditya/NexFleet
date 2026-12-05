package com.fleetpoc.test

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One line of phase45-results.csv (Phase 4 + Phase 5).
 *
 * type:
 *   PLAN     a call that is scheduled (planned dial time)
 *   DIAL     the app asked for a call (event dial_request) and what happened (dial_result)
 *   STATE    a call-state change seen by this phone (RINGING / OFFHOOK / IDLE), with the source (cb = TelephonyCallback, bc = broadcast)
 *   HANGUP   the app ended a call (timer, safety timer, button) or planned to
 *   REFUSED  the allow-list refused a number
 *   ANSWER   the auto-answer accepted a ringing call
 *   IGNORE   the auto-answer decided NOT to answer (the reason is in event / note)
 *   EVENT    everything else (watcher start/stop, SIM list, window opened/closed, call end summary)
 *   CANCEL   the user cancelled all pending call alarms
 * Phone numbers are never written in full: only "...1234" (last four digits).
 * Times are wall-clock epoch milliseconds, 0 = not applicable. since_dial_s = seconds since the last dial request, -1 = n/a.
 */
data class CallRow(
    val type: String,
    val run: String = "",
    val test: String = "",
    val idx: Int = 0,
    val total: Int = 0,
    val event: String = "",
    val plannedMs: Long = 0L,
    val actualMs: Long = 0L,
    val sinceDialS: Double = -1.0,
    val callState: String = "",
    val numberSeen: String = "",
    val numberSrc: String = "",
    val sim: String = "",
    val method: String = "",
    val audioMode: String = "",
    val wl: String = "",
    val note: String = "",
    val state: DeviceState = DeviceState(),
    val plugged: String = ""
) {
    fun toCsv(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        fun local(ms: Long) = if (ms > 0L) fmt.format(Date(ms)) else ""
        // A delta is only meaningful when the row records something that actually happened at (or near) its planned time.
        val isPlanRow = event == "plan_call" || event.endsWith("_plan")
        val delta = if (plannedMs > 0L && actualMs > 0L && !isPlanRow) (actualMs - plannedMs).toString() else ""
        val since = if (sinceDialS >= 0.0) String.format(Locale.US, "%.1f", sinceDialS) else ""
        return listOf(
            type, run, test, idx.toString(), total.toString(), event,
            if (plannedMs > 0L) plannedMs.toString() else "", local(plannedMs),
            if (actualMs > 0L) actualMs.toString() else "", local(actualMs),
            delta, since, callState, numberSeen, numberSrc, sim, method, audioMode,
            state.screen, state.locked, state.charging, plugged,
            if (state.batteryPct >= 0) state.batteryPct.toString() else "",
            state.powerSave, state.doze, wl, Process.myPid().toString(),
            note.replace(',', ';').replace('\n', ' ')
        ).joinToString(",")
    }
}

/**
 * Phase 4 + 5: the results file (phase45-results.csv, private app storage) and the small pieces of state the call code needs
 * between process restarts (run counters, peer number, last dial time, which call alarms are pending).
 * Survives app restarts and updates; deleted by "Clear data" and by uninstalling (same as LogStore and AlarmStore).
 */
object CallStore {

    const val CSV_HEADER =
        "type,run,test,idx,total,event,planned_ms,planned_local,actual_ms,actual_local,delta_ms,since_dial_s," +
            "call_state,number_seen,number_src,sim,method,audio_mode,screen,locked,charging,plugged," +
            "battery_pct,power_save,doze,wl,pid,note"

    const val CSV_COLUMNS = 28

    private const val CSV_NAME = "phase45-results.csv"
    private const val PREFS = "phase45_state"
    private const val KEY_RUN_COUNTER = "run_counter"
    private const val KEY_INCOMING_COUNTER = "incoming_counter"
    private const val KEY_ACTIVE = "active_alarms"
    private const val KEY_TEST = "test_id"
    private const val KEY_LAST_DIAL_MS = "last_dial_ms"
    private const val KEY_LAST_DIAL_RUN = "last_dial_run"

    private val lock = Any()

    private fun csvFile(context: Context) = File(context.filesDir, CSV_NAME)

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ----- identifiers and small settings -----

    fun nextRunId(context: Context): String {
        val p = prefs(context)
        val n = p.getInt(KEY_RUN_COUNTER, 0) + 1
        p.edit().putInt(KEY_RUN_COUNTER, n).apply()
        return "C$n"
    }

    fun nextIncomingId(context: Context): String {
        val p = prefs(context)
        val n = p.getInt(KEY_INCOMING_COUNTER, 0) + 1
        p.edit().putInt(KEY_INCOMING_COUNTER, n).apply()
        return "I$n"
    }

    fun setTest(context: Context, id: String) {
        // Commas and line breaks would break the CSV columns.
        prefs(context).edit().putString(KEY_TEST, id.trim().replace(',', ';').replace('\n', ' ')).apply()
    }

    fun test(context: Context): String = prefs(context).getString(KEY_TEST, "") ?: ""

    fun noteDial(context: Context, run: String, atMs: Long) {
        prefs(context).edit().putLong(KEY_LAST_DIAL_MS, atMs).putString(KEY_LAST_DIAL_RUN, run).apply()
    }

    fun lastDialRun(context: Context): String = prefs(context).getString(KEY_LAST_DIAL_RUN, "") ?: ""

    /** Seconds since the last dial request, or -1 when there was none in the last 15 minutes. */
    fun sinceDialS(context: Context, nowMs: Long): Double {
        val last = prefs(context).getLong(KEY_LAST_DIAL_MS, 0L)
        return if (last > 0L && nowMs >= last && nowMs - last < 15 * 60_000L) (nowMs - last) / 1000.0 else -1.0
    }

    // ----- device snapshot extras -----

    /**
     * What the charger really is, from the battery broadcast (EXTRA_PLUGGED): none / ac / usb / wireless / dock.
     * Written next to the old "charging" flag, which was unreliable in Phase 3. This is a side-observation only:
     * nothing in Phase 4 or 5 depends on it, and it is UNVERIFIED until the logs show whether it agrees with the battery trend.
     */
    fun pluggedText(context: Context): String {
        return try {
            val i: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val p = i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
            if (p < 0) {
                "unknown"
            } else if (p == 0) {
                "none"
            } else {
                val parts = mutableListOf<String>()
                if ((p and 1) != 0) parts.add("ac")
                if ((p and 2) != 0) parts.add("usb")
                if ((p and 4) != 0) parts.add("wireless")
                if ((p and 8) != 0) parts.add("dock")
                if (parts.isEmpty()) "other($p)" else parts.joinToString("+")
            }
        } catch (e: Exception) {
            "err"
        }
    }

    // ----- CSV -----

    /** Appends one row. Missing time and phone state are filled in here. */
    fun append(context: Context, row: CallRow) {
        try {
            val filled = row.copy(
                actualMs = if (row.actualMs > 0L) row.actualMs else System.currentTimeMillis(),
                state = if (row.state.screen.isEmpty()) AlarmStore.deviceState(context) else row.state,
                plugged = if (row.plugged.isEmpty()) pluggedText(context) else row.plugged,
                test = if (row.test.isEmpty()) test(context) else row.test
            )
            synchronized(lock) {
                val f = csvFile(context)
                if (!f.exists()) f.writeText(CSV_HEADER + "\n")
                f.appendText(filled.toCsv() + "\n")
            }
        } catch (e: Exception) {
            LogStore.append(context, "CSV(call) write error: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun readLines(context: Context): List<String> {
        synchronized(lock) {
            val f = csvFile(context)
            return if (f.exists()) f.readLines() else emptyList()
        }
    }

    /** Copies the CSV into the public Download folder. Returns the file name, or null on failure. */
    fun exportCsvToDownloads(context: Context): String? {
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val name = "fleetpoc-phase45-" + Build.MODEL.replace(' ', '_') + "-" + stamp + ".csv"
            // Marker row first, so the exported file ends with a row that says when it was exported
            // (Phase 3 lesson: there was no export-time row, so a run exported mid-way looked as if alarms were missing).
            append(context, CallRow(type = "EVENT", event = "csv_exported", note = "file=$name"))
            val text = synchronized(lock) {
                val f = csvFile(context)
                if (f.exists()) f.readText() else CSV_HEADER + "\n"
            }
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            val stream = resolver.openOutputStream(uri) ?: return null
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            name
        } catch (e: Exception) {
            LogStore.append(context, "CSV(call) export error: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    // ----- pending call alarms (so "Cancel all" can find them) -----

    private fun activeCopy(context: Context): MutableSet<String> {
        val stored: Set<String> = prefs(context).getStringSet(KEY_ACTIVE, emptySet()) ?: emptySet()
        return stored.toMutableSet()
    }

    fun rememberActive(context: Context, code: Int, action: String) {
        val set = activeCopy(context)
        set.removeAll { it.startsWith("$code|") }
        set.add("$code|$action")
        prefs(context).edit().putStringSet(KEY_ACTIVE, set).apply()
    }

    fun forgetActive(context: Context, code: Int) {
        val set = activeCopy(context)
        set.removeAll { it.startsWith("$code|") }
        prefs(context).edit().putStringSet(KEY_ACTIVE, set).apply()
    }

    fun activeEntries(context: Context): List<Pair<Int, String>> {
        val set = prefs(context).getStringSet(KEY_ACTIVE, emptySet()) ?: emptySet()
        return set.mapNotNull {
            val parts = it.split("|")
            val code = parts.getOrNull(0)?.toIntOrNull()
            val action = parts.getOrNull(1)
            if (code != null && action != null) Pair(code, action) else null
        }
    }

    fun clearActive(context: Context) {
        prefs(context).edit().remove(KEY_ACTIVE).apply()
    }

    // ----- summary shown on the phone -----

    /** Counts and the last few rows. The full analysis is done on the laptop from the CSV. */
    fun summary(context: Context): String {
        val lines = readLines(context).drop(1)
        if (lines.isEmpty()) return "(no Phase 4/5 data yet)"
        val counts = LinkedHashMap<String, Int>()
        val rows = mutableListOf<List<String>>()
        for (line in lines) {
            val c = line.split(",")
            if (c.size < CSV_COLUMNS) continue
            counts[c[0]] = (counts[c[0]] ?: 0) + 1
            rows.add(c)
        }
        val head = "rows: " + counts.entries.joinToString(" | ") { "${it.key} ${it.value}" }
        val tail = rows.takeLast(8).joinToString("\n") { c ->
            val time = c[9].substringAfter(' ').take(12)
            val what = listOf(c[0], c[5], c[12]).filter { it.isNotEmpty() }.joinToString(" ")
            val note = c[27].take(48)
            "$time $what $note".trim()
        }
        return "$head\n$tail"
    }
}
