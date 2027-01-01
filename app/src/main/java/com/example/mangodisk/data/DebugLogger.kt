package com.example.mangodisk.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.example.mangodisk.storage.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class LogLevel(val short: String) {
    DEBUG("D"),
    INFO("I"),
    WARN("W"),
    ERROR("E")
}

data class LogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String
)

/**
 * Thread-safe in-app ring-buffer logger for diagnosing scanning & runtime issues.
 * Also mirrors every entry to Android Logcat.
 */
object DebugLogger {

    private const val MAX_ENTRIES = 600
    private val nextId = AtomicLong(1L)
    private val lock = Any()
    private val buffer = ArrayDeque<LogEntry>(MAX_ENTRIES)

    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    @Volatile
    private var enabled: Boolean = true

    fun isEnabled(): Boolean = enabled

    fun setEnabled(value: Boolean) {
        enabled = value
    }

    fun d(tag: String, message: String) {
        Log.d(tag, message)
        record(LogLevel.DEBUG, tag, message)
    }

    fun i(tag: String, message: String) {
        Log.i(tag, message)
        record(LogLevel.INFO, tag, message)
    }

    fun w(tag: String, message: String) {
        Log.w(tag, message)
        record(LogLevel.WARN, tag, message)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(tag, message, throwable)
        } else {
            Log.e(tag, message)
        }
        val fullMsg = if (throwable != null) {
            "$message | ${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}"
        } else {
            message
        }
        record(LogLevel.ERROR, tag, fullMsg)
    }

    private fun record(level: LogLevel, tag: String, message: String) {
        if (!enabled) return
        val entry = LogEntry(
            id = nextId.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            level = level,
            tag = tag,
            message = message
        )
        synchronized(lock) {
            if (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(entry)
            _entries.value = buffer.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _entries.value = emptyList()
        }
    }

    fun formatTimestamp(ms: Long): String {
        val sdf = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        return sdf.format(Date(ms))
    }

    fun formatReport(context: Context, list: List<LogEntry> = _entries.value): String {
        val sb = StringBuilder()
        val version = UpdaterRepository.getCurrentVersionName(context)
        val hasStorage = PermissionHelper.hasStorageAccess(context)
        val hasUsage = PermissionHelper.hasUsageStatsAccess(context)

        sb.appendLine("=== FruityDisk Diagnostic Log ===")
        sb.appendLine("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
        sb.appendLine("App Version: v$version (${context.packageName})")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.BRAND})")
        sb.appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        sb.appendLine("All Files Access: $hasStorage")
        sb.appendLine("Usage Stats Access: $hasUsage")
        sb.appendLine("Logging Enabled: $enabled")
        sb.appendLine("Entries: ${list.size}")
        sb.appendLine("=================================")
        if (list.isEmpty()) {
            sb.appendLine("(no log entries recorded)")
        } else {
            list.forEach { e ->
                sb.appendLine("${formatTimestamp(e.timestampMs)} [${e.level.short}] [${e.tag}] ${e.message}")
            }
        }
        return sb.toString()
    }

    fun shareLogFile(context: Context, list: List<LogEntry> = _entries.value): Boolean {
        return try {
            val file = File(context.cacheDir, "fruitydisk-debug-log.txt")
            file.writeText(formatReport(context, list), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "FruityDisk Debug Log")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Share Debug Log").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.e("DebugLogger", "Failed to share log file", e)
            false
        }
    }
}
