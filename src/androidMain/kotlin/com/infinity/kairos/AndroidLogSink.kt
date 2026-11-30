package com.infinity.kairos

import android.util.Log
import com.infinity.kairos.logging.KairosLogger
import com.infinity.kairos.logging.LogEntry
import com.infinity.kairos.logging.LogLevel

internal object AndroidLogSink {
    fun install() {
        KairosLogger.installSink(::write)
    }

    private fun write(entry: LogEntry) {
        val priority = when (entry.level) {
            LogLevel.TRACE -> Log.VERBOSE
            LogLevel.DEBUG -> Log.DEBUG
            LogLevel.INFO -> Log.INFO
            LogLevel.WARN -> Log.WARN
            LogLevel.ERROR -> Log.ERROR
        }
        entry.formatted.lineSequence().forEach { line ->
            Log.println(priority, "Kairos", line)
        }
    }
}
