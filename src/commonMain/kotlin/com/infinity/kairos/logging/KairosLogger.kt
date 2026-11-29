package com.infinity.kairos.logging

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Clock

enum class LogLevel {
    TRACE,
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

data class LogEntry(
    val level: LogLevel,
    val module: String,
    val timestamp: String,
    val message: String,
    val details: List<String> = emptyList(),
) {
    val formatted: String
        get() {
            val prefix = "[$timestamp][${level.name}][$module]"
            return (listOf("$prefix $message") + details.map { "$prefix $it" })
                .joinToString("\n")
        }
}

object KairosLogger {
    private const val MAX_ENTRIES = 1000
    private val mutableEntries = MutableStateFlow<List<LogEntry>>(emptyList())
    private val sink = MutableStateFlow<((LogEntry) -> Unit)?>(null)

    val entries = mutableEntries.asStateFlow()

    fun installSink(logSink: (LogEntry) -> Unit) {
        sink.value = logSink
    }

    fun trace(module: String, message: String) = write(LogLevel.TRACE, module, message)

    fun debug(module: String, message: String) = write(LogLevel.DEBUG, module, message)

    fun info(module: String, message: String) = write(LogLevel.INFO, module, message)

    fun warn(module: String, message: String) = write(LogLevel.WARN, module, message)

    fun error(module: String, message: String, cause: Throwable? = null) {
        val exceptionType = cause?.let { " (exception=${it::class.simpleName ?: "Throwable"})" }.orEmpty()
        val causeTypes = generateSequence(cause?.cause) { it.cause }
            .take(8)
            .map { "caused by=${it::class.simpleName ?: "Throwable"}" }
            .toList()
        val stackFrames = cause?.stackTraceToString()
            ?.lineSequence()
            ?.drop(1)
            ?.map(String::trim)
            ?.filter { it.startsWith("at ") || it.startsWith("...") || it.startsWith("#") }
            ?.take(80)
            ?.toList()
            .orEmpty()
        write(LogLevel.ERROR, module, message + exceptionType, causeTypes + stackFrames)
    }

    fun clear() {
        mutableEntries.value = emptyList()
    }

    private fun write(
        level: LogLevel,
        module: String,
        message: String,
        details: List<String> = emptyList(),
    ) {
        val entry = LogEntry(
            level = level,
            module = module,
            timestamp = Clock.System.now().toString(),
            message = message,
            details = details,
        )
        mutableEntries.update { current -> (current + entry).takeLast(MAX_ENTRIES) }
        runCatching { sink.value?.invoke(entry) }
    }
}
