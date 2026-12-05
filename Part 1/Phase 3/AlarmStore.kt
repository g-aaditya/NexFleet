package com.fleetpoc.test

import android.app.KeyguardManager
import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TreeMap
import kotlin.math.abs

/** What the phone looked like at one moment (written next to every alarm row). */
data class DeviceState(
    val screen: String = "",
    val locked: String = "",
    val charging: String = "",
    val batteryPct: Int = -1,
    val powerSave: String = "",
    val doze: String = ""
)

/**
 * One line of phase3-results.csv.
 * type: PLAN (an alarm/tick we expect), FIRE (an alarm that fired), KTICK (a K2 service tick),
 *       WATCHDOG (a 15-minute watchdog run), EVENT (batch start, errors, chain end, service start/stop),
 *       CANCEL (the user cancelled all pending alarms).
 * plannedMs / actualMs are wall-clock epoch milliseconds, 0 = not applicable.
 * gap values are seconds, -1 = not applicable.
 */
data class AlarmRow(
    val type: String,
    val batch: String,
    val condition: String,
    val idx: Int = 0,
    val total: Int = 0,
    val api: String = "",
    val plannedMs: Long = 0L,
    val actualMs: Long = 0L,
    val gapElapsedS: Double = -1.0,
    val gapUptimeS: Double = -1.0,
    val state: DeviceState = DeviceState(),
    val wl: String = "",
    val note: String = ""
) {
    fun toCsv(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        fun local(ms: Long) = if (ms > 0L) fmt.format(Date(ms)) else ""
        fun sec(x: Double) = if (x >= 0.0) String.format(Locale.US, "%.1f", x) else ""
        val drift = if (plannedMs > 0L && actualMs > 0L) (actualMs - plannedMs).toString() else ""
        return listOf(
            type, batch, condition, idx.toString(), total.toString(), api,
            if (plannedMs > 0L) plannedMs.toString() else "", local(plannedMs),
            if (actualMs > 0L) actualMs.toString() else "", local(actualMs),
            drift, sec(gapElapsedS), sec(gapUptimeS),
            state.screen, state.locked, state.charging,
            if (state.batteryPct >= 0) state.batteryPct.toString() else "",
            state.powerSave, state.doze, wl, Process.myPid().toString(),
            note.replace(',', ';').replace('\n', ' ')
        ).joinToString(",")
    }
}

/** Per-batch numbers used by the on-phone summary and by the watchdog. */
class BatchAgg(val id: String) {
    var condition = ""
    val planned = TreeMap<Int, Long>()
    val driftMs = HashMap<Int, Long>()
    var cancelledAtMs = 0L
}

/**
 * Phase 3: the results file (phase3-results.csv, in the app's private storage) and the small bits of state
 * the alarm code needs between process restarts (counters, last-fire clocks, which alarms are still pending).
 * Like LogStore, it survives app restarts and updates, and is deleted by "Clear data" and by uninstalling.
 */
object AlarmStore {

    const val CSV_HEADER =
        "type,batch,condition,idx,total,api,planned_ms,planned_local,actual_ms,actual_local,drift_ms," +
            "gap_elapsed_s,gap_uptime_s,screen,locked,charging,battery_pct,power_save,doze,wl,pid,note"

    private const val CSV_NAME = "phase3-results.csv"
    private const val PREFS = "phase3_state"
    private const val KEY_BATCH_COUNTER = "batch_counter"
    private const val KEY_ACTIVE = "active_codes"
    private const val GRACE_MS = 120_000L
    private const val WINDOW_MS = 30_000L

    private val lock = Any()

    private fun csvFile(context: Context) = File(context.filesDir, CSV_NAME)

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ----- device snapshot -----

    fun deviceState(context: Context): DeviceState {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            DeviceState(
                screen = if (pm.isInteractive) "on" else "off",
                locked = km.isKeyguardLocked.toString(),
                charging = bm.isCharging.toString(),
                batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY),
                powerSave = pm.isPowerSaveMode.toString(),
                doze = pm.isDeviceIdleMode.toString()
            )
        } catch (e: Exception) {
            DeviceState(screen = "err")
        }
    }

    // ----- CSV -----

    fun append(context: Context, row: AlarmRow) {
        try {
            synchronized(lock) {
                val f = csvFile(context)
                if (!f.exists()) f.writeText(CSV_HEADER + "\n")
                f.appendText(row.toCsv() + "\n")
            }
        } catch (e: Exception) {
            LogStore.append(context, "CSV write error: ${e.javaClass.simpleName}: ${e.message}")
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
            val text = synchronized(lock) {
                val f = csvFile(context)
                if (f.exists()) f.readText() else CSV_HEADER + "\n"
            }
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val name = "fleetpoc-phase3-" + Build.MODEL.replace(' ', '_') + "-" + stamp + ".csv"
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
            LogStore.append(context, "CSV export error: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    // ----- counters and clocks kept between process restarts -----

    fun nextBatchNumber(context: Context): Int {
        val p = prefs(context)
        val n = p.getInt(KEY_BATCH_COUNTER, 0) + 1
        p.edit().putInt(KEY_BATCH_COUNTER, n).apply()
        return n
    }

    /**
     * Seconds since the previous call with the same key, on the elapsed clock (keeps counting while the CPU sleeps)
     * and on the uptime clock (stops while the CPU sleeps). First call, or a reboot in between: -1.
     */
    fun gapSince(context: Context, key: String, nowElapsed: Long, nowUptime: Long): Pair<Double, Double> {
        val p = prefs(context)
        val lastE = p.getLong("le_$key", -1L)
        val lastU = p.getLong("lu_$key", -1L)
        p.edit().putLong("le_$key", nowElapsed).putLong("lu_$key", nowUptime).apply()
        return if (lastE < 0L || nowElapsed < lastE || nowUptime < lastU) {
            Pair(-1.0, -1.0)
        } else {
            Pair((nowElapsed - lastE) / 1000.0, (nowUptime - lastU) / 1000.0)
        }
    }

    // ----- which alarms are still pending (so "Cancel all" can find them) -----

    // The set returned by getStringSet() must never be modified in place, so a copy is edited and stored.
    private fun activeCopy(context: Context): MutableSet<String> {
        val stored: Set<String> = prefs(context).getStringSet(KEY_ACTIVE, emptySet()) ?: emptySet()
        return stored.toMutableSet()
    }

    fun rememberActive(context: Context, code: Int, batch: String) {
        val set = activeCopy(context)
        set.add("$code|$batch")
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
            val batch = parts.getOrNull(1)
            if (code != null && batch != null) Pair(code, batch) else null
        }
    }

    fun clearActive(context: Context) {
        prefs(context).edit().remove(KEY_ACTIVE).apply()
    }

    // ----- summary (on the phone, so you can see results without the laptop) -----

    private fun aggregate(context: Context): LinkedHashMap<String, BatchAgg> {
        val out = LinkedHashMap<String, BatchAgg>()
        for (line in readLines(context).drop(1)) {
            val c = line.split(",")
            if (c.size < 22) continue
            val type = c[0]
            if (type == "WATCHDOG") continue
            val agg = out.getOrPut(c[1]) { BatchAgg(c[1]) }
            when (type) {
                "PLAN" -> {
                    agg.condition = c[2]
                    val idx = c[3].toIntOrNull()
                    val planned = c[6].toLongOrNull()
                    if (idx != null && planned != null) agg.planned[idx] = planned
                }
                "FIRE", "KTICK" -> {
                    val idx = c[3].toIntOrNull()
                    val drift = c[10].toLongOrNull()
                    if (idx != null && drift != null) agg.driftMs[idx] = drift
                }
                "CANCEL" -> agg.cancelledAtMs = c[8].toLongOrNull() ?: 0L
            }
        }
        return out
    }

    /** Alarms whose planned time is more than 2 minutes in the past and that never fired (cancelled ones excluded). */
    fun overdueCount(context: Context): Int {
        val now = System.currentTimeMillis()
        var overdue = 0
        for (agg in aggregate(context).values) {
            for ((idx, planned) in agg.planned) {
                if (agg.driftMs.containsKey(idx)) continue
                val cancelled = agg.cancelledAtMs > 0L && planned > agg.cancelledAtMs
                if (!cancelled && planned + GRACE_MS < now) overdue++
            }
        }
        return overdue
    }

    fun summary(context: Context): String {
        val now = System.currentTimeMillis()
        val lines = mutableListOf<String>()
        for (agg in aggregate(context).values) {
            if (agg.planned.isEmpty()) continue
            var fired = 0
            var within = 0
            var late = 0
            var missing = 0
            var cancelled = 0
            var pending = 0
            var worst = 0L
            for ((idx, planned) in agg.planned) {
                val drift = agg.driftMs[idx]
                if (drift != null) {
                    fired++
                    if (abs(drift) <= WINDOW_MS) within++ else late++
                    if (abs(drift) > abs(worst)) worst = drift
                } else if (agg.cancelledAtMs > 0L && planned > agg.cancelledAtMs) {
                    cancelled++
                } else if (planned + GRACE_MS > now) {
                    pending++
                } else {
                    missing++
                }
            }
            lines.add(
                "${agg.id} [${agg.condition}] planned ${agg.planned.size} | fired $fired | within 30 s $within | " +
                    "later $late | MISSING $missing | cancelled $cancelled | not yet due $pending | " +
                    "worst drift " + String.format(Locale.US, "%+.1f s", worst / 1000.0)
            )
        }
        return if (lines.isEmpty()) "(no Phase 3 data yet)" else lines.takeLast(8).joinToString("\n")
    }
}
