package com.example.travlr.util

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentLinkedDeque

enum class LogLevel { DEBUG, INFO, WARN, ERROR }

data class LogEntry(
    val timestamp: Long,
    val tag: String,
    val message: String,
    val level: LogLevel
)

object AppLogger {

    /** Set to true to enable in-app logging */
    var enabled = false

    private const val MAX_ENTRIES = 500

    private val entries = ConcurrentLinkedDeque<LogEntry>()
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    fun d(tag: String, msg: String) = log(LogLevel.DEBUG, tag, msg)
    fun i(tag: String, msg: String) = log(LogLevel.INFO, tag, msg)
    fun w(tag: String, msg: String) = log(LogLevel.WARN, tag, msg)
    fun e(tag: String, msg: String) = log(LogLevel.ERROR, tag, msg)

    fun clear() {
        entries.clear()
        _logs.value = emptyList()
    }

    private fun log(level: LogLevel, tag: String, msg: String) {
        if (!enabled) return
        // Forward to Android logcat
        when (level) {
            LogLevel.DEBUG -> Log.d(tag, msg)
            LogLevel.INFO -> Log.i(tag, msg)
            LogLevel.WARN -> Log.w(tag, msg)
            LogLevel.ERROR -> Log.e(tag, msg)
        }

        val entry = LogEntry(
            timestamp = System.currentTimeMillis(),
            tag = tag,
            message = msg,
            level = level
        )
        entries.addLast(entry)

        // Trim oldest entries
        while (entries.size > MAX_ENTRIES) {
            entries.pollFirst()
        }

        _logs.value = entries.toList()
    }
}
