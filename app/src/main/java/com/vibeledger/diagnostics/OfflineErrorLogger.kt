package com.vibeledger.diagnostics

import android.content.Context
import android.os.Build
import com.vibeledger.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

internal class CrashLogStore(
    private val logFile: File,
    private val maxBytes: Long = DEFAULT_MAX_LOG_BYTES,
    private val appVersionProvider: () -> String = {
        "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    },
    private val deviceInfoProvider: () -> String = {
        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}"
    },
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val lock = Any()

    fun appendCrash(threadName: String, throwable: Throwable) {
        appendEntry(
            level = "CRASH",
            tag = "UncaughtException[$threadName]",
            throwable = throwable,
        )
    }

    fun appendError(tag: String, throwable: Throwable) {
        appendEntry(
            level = "ERROR",
            tag = tag,
            throwable = throwable,
        )
    }

    private fun appendEntry(level: String, tag: String, throwable: Throwable) {
        val entry = formatEntry(level = level, tag = tag, throwable = throwable)
        synchronized(lock) {
            runCatching {
                logFile.parentFile?.mkdirs()
                val existing = if (logFile.exists()) logFile.readText(Charsets.UTF_8) else ""
                val combined = if (existing.isBlank()) entry else "$existing\n$entry"
                val trimmed = trimToMaxBytes(combined)
                logFile.writeText(trimmed, Charsets.UTF_8)
            }
        }
    }

    fun readAll(): String = synchronized(lock) {
        if (!logFile.exists()) return@synchronized ""
        runCatching { logFile.readText(Charsets.UTF_8) }.getOrDefault("")
    }

    fun hasLogs(): Boolean = synchronized(lock) {
        logFile.exists() && logFile.length() > 0L
    }

    fun sizeBytes(): Long = synchronized(lock) {
        if (logFile.exists()) logFile.length() else 0L
    }

    fun clear() {
        synchronized(lock) {
            runCatching {
                if (logFile.exists()) {
                    logFile.delete()
                }
            }
        }
    }

    fun buildExportContent(): String {
        val header = buildString {
            appendLine("=== VibeLedger Diagnostics ===")
            appendLine("App version: ${appVersionProvider()}")
            appendLine("Device: ${deviceInfoProvider()}")
            appendLine("Exported at: ${formatTimestamp(nowMillisProvider())}")
            appendLine("==============================")
        }
        val body = readAll()
        return if (body.isBlank()) {
            "$header\nNo errors or crashes recorded."
        } else {
            "$header\n\n$body"
        }
    }

    internal fun formatEntry(level: String, tag: String, throwable: Throwable): String {
        val timestamp = formatTimestamp(nowMillisProvider())
        val safeMessage = throwable.message
            ?.replace('\n', ' ')
            ?.replace('\r', ' ')
            ?.trim()
            ?.take(MAX_MESSAGE_LENGTH)
            .orEmpty()
        val stackTrace = throwable.stackTraceToString()
            .trimEnd()
            .take(MAX_STACKTRACE_LENGTH)

        return buildString {
            appendLine(ENTRY_SEPARATOR)
            appendLine("[$timestamp] $level · $tag")
            appendLine("Version: ${appVersionProvider()} | Device: ${deviceInfoProvider()}")
            if (safeMessage.isNotEmpty()) {
                appendLine("Exception: ${throwable.javaClass.name}: $safeMessage")
            } else {
                appendLine("Exception: ${throwable.javaClass.name}")
            }
            appendLine(stackTrace)
        }
    }

    private fun trimToMaxBytes(content: String): String {
        val bytes = content.toByteArray(Charsets.UTF_8)
        if (bytes.size.toLong() <= maxBytes) return content

        var remaining = content
        while (remaining.toByteArray(Charsets.UTF_8).size.toLong() > maxBytes) {
            val nextBoundary = remaining.indexOf(ENTRY_SEPARATOR, startIndex = ENTRY_SEPARATOR.length)
            if (nextBoundary == -1) {
                // Single oversized entry: preserve the header and top stack frames within maxBytes
                val raw = remaining.toByteArray(Charsets.UTF_8)
                var keepCount = maxBytes.coerceIn(0L, raw.size.toLong()).toInt()
                // Avoid cutting inside a multi-byte UTF-8 character
                while (keepCount > 0 && keepCount < raw.size && (raw[keepCount].toInt() and 0xC0) == 0x80) {
                    keepCount--
                }
                return String(raw, 0, keepCount, Charsets.UTF_8)
            }
            remaining = remaining.substring(nextBoundary).trimStart('\n', '\r')
        }
        return remaining
    }

    private fun formatTimestamp(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US)
        return fmt.format(Date(millis))
    }

    companion object {
        const val DEFAULT_MAX_LOG_BYTES = 256L * 1024L
        const val MAX_MESSAGE_LENGTH = 200
        const val MAX_STACKTRACE_LENGTH = 8_000
        const val ENTRY_SEPARATOR = "----------------------------------------"
    }
}

object OfflineErrorLogger {
    private const val LOG_DIR = "diagnostics"
    private const val LOG_FILE_NAME = "error_log.txt"

    private val installed = AtomicBoolean(false)

    @Volatile
    private var store: CrashLogStore? = null

    private fun getStore(context: Context): CrashLogStore {
        return store ?: synchronized(this) {
            store ?: CrashLogStore(
                logFile = File(File(context.applicationContext.filesDir, LOG_DIR), LOG_FILE_NAME),
            ).also { store = it }
        }
    }

    fun install(context: Context) {
        val appContext = context.applicationContext
        val logStore = getStore(appContext)
        if (!installed.compareAndSet(false, true)) return

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                logStore.appendCrash(thread.name, throwable)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun logError(context: Context, tag: String, throwable: Throwable) {
        getStore(context).appendError(tag = tag, throwable = throwable)
    }

    fun readLog(context: Context): String = getStore(context).readAll()

    fun hasLogs(context: Context): Boolean = getStore(context).hasLogs()

    fun getLogSizeBytes(context: Context): Long = getStore(context).sizeBytes()

    fun clearLogs(context: Context) {
        getStore(context).clear()
    }

    fun buildExportText(context: Context): String = getStore(context).buildExportContent()
}
