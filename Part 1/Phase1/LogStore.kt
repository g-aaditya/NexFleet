package com.fleetpoc.test

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Append-only log kept in the app's private storage (survives app restarts and app updates,
 * but is deleted by "Clear data" and by uninstalling).
 */
object LogStore {

    private const val FILE_NAME = "fleetpoc.log"
    private val lock = Any()
    private val lineFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val nameFormat = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    fun append(context: Context, message: String) {
        synchronized(lock) {
            val line = "${lineFormat.format(Date())}  $message\n"
            file(context).appendText(line)
        }
    }

    fun readAll(context: Context): String {
        synchronized(lock) {
            val f = file(context)
            return if (f.exists()) f.readText() else ""
        }
    }

    /**
     * Saves header + full log as a text file in the phone's public Download folder
     * (visible in the Files app and over a USB cable). Returns the file name, or null on failure.
     * Needs no storage permission on Android 10 or newer.
     */
    fun exportToDownloads(context: Context, header: String): String? {
        return try {
            val text = header + readAll(context)
            val name = "fleetpoc-log-" + synchronized(lock) { nameFormat.format(Date()) } + ".txt"
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return null
            val stream = resolver.openOutputStream(uri) ?: return null
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            name
        } catch (e: Exception) {
            append(context, "Export error: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }
}
