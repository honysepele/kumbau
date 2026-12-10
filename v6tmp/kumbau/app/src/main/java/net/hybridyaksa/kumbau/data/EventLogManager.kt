package net.hybridyaksa.kumbau.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

enum class LogCategory { TRACKER, MALWARE, ALLOWED }

data class LogEntry(
    val timestampMs: Long,
    val domain: String,
    val category: LogCategory,
)

/**
 * Flat, append-only log of blocked lookups. Capped to MAX_LINES so the file
 * never grows unbounded on a busy connection.
 */
class EventLogManager(private val context: Context) {

    private val file: File get() = File(context.filesDir, "events.log")
    private val mutex = Mutex()

    companion object {
        private const val MAX_LINES = 1000
        private const val SEP = '\t'
    }

    suspend fun append(domain: String, category: LogCategory) = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                file.appendText("${System.currentTimeMillis()}$SEP${category.name}$SEP$domain\n")
                trimIfNeeded()
            }
        }
    }

    suspend fun recent(category: LogCategory? = null, limit: Int = 200): List<LogEntry> =
        withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext emptyList()
            runCatching {
                file.readLines()
                    .asReversed()
                    .mapNotNull { parseLine(it) }
                    .filter { category == null || it.category == category }
                    .take(limit)
            }.getOrDefault(emptyList())
        }

    suspend fun clear() = withContext(Dispatchers.IO) {
        mutex.withLock { runCatching { file.writeText("") } }
    }

    private fun parseLine(line: String): LogEntry? {
        val parts = line.split(SEP)
        if (parts.size != 3) return null
        val ts = parts[0].toLongOrNull() ?: return null
        val cat = runCatching { LogCategory.valueOf(parts[1]) }.getOrNull() ?: return null
        return LogEntry(ts, parts[2], cat)
    }

    private fun trimIfNeeded() {
        val lines = file.readLines()
        if (lines.size > MAX_LINES) {
            file.writeText(lines.takeLast(MAX_LINES).joinToString("\n", postfix = "\n"))
        }
    }
}
