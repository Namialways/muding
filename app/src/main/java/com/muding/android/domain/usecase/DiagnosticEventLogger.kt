package com.muding.android.domain.usecase

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticEventLogger {

    private const val LOG_TAG = "MudingDiag"
    private const val MAX_EVENTS = 160
    private val lock = Any()
    private val entries = ArrayDeque<String>(MAX_EVENTS)

    fun record(source: String, message: String, nowMs: Long = System.currentTimeMillis()) {
        val timestamp = formatTimestamp(nowMs)
        val line = "$timestamp [$source] $message"
        synchronized(lock) {
            if (entries.size >= MAX_EVENTS) {
                entries.removeFirst()
            }
            entries.addLast(line)
        }
        runCatching {
            Log.i(LOG_TAG, "[$source] $message")
        }
    }

    fun snapshotLines(): List<String> {
        synchronized(lock) {
            return entries.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
        }
    }

    private fun formatTimestamp(epochMs: Long): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(epochMs))
    }
}
