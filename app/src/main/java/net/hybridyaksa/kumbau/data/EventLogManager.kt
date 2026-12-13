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
 * Flat, append-only log of blocked lookups, capped to MAX_LINES.
 *
 * ALLOWED lookups are never written to disk: they only live in a small in-memory ring
 * so the "Diizinkan" page keeps working without any file I/O on the DNS hot path.
 */
class EventLogManager(private val context: Context) {

    private val file: File get() = File(context.filesDir, "events.log")
    private val mutex = Mutex()

    companion object {
        private const val MAX_LINES = 1000
        private const val TRIM_EVERY = 100 // check the file size every N appends, not on every append
        private const val MAX_ALLOWED_IN_MEMORY = 500
        private const val SEP = '\t'

        private val allowedLock = Any()
        private val allowedMemory = ArrayDeque<LogEntry>()
        private var appendsSinceTrim = 0
    }

    /** Remember an allowed domain in memory only (newest first). Safe to call from any thread. */
    fun rememberAllowed(domain: String) {
        synchronized(allowedLock) {
            allowedMemory.addFirst(LogEntry(System.currentTimeMillis(), domain, LogCategory.ALLOWED))
            while (allowedMemory.size > MAX_ALLOWED_IN_MEMORY) allowedMemory.removeLast()
        }
    }

    suspend fun append(domain: String, category: LogCategory) {
        if (category == LogCategory.ALLOWED) {
            rememberAllowed(domain)
            return
        }
        withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    file.appendText("${System.currentTimeMillis()}$SEP${category.name}$SEP$domain\n")
                    appendsSinceTrim++
                    if (appendsSinceTrim >= TRIM_EVERY) {
                        appendsSinceTrim = 0
                        trim()
                    }
                }
            }
        }
    }

    suspend fun recent(category: LogCategory? = null, limit: Int = 200): List<LogEntry> {
        if (category == LogCategory.ALLOWED) {
            return synchronized(allowedLock) { allowedMemory.take(limit) }
        }
        return withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext emptyList()
            runCatching {
                file.readLines()
                    .asReversed()
                    .mapNotNull { parseLine(it) }
                    .filter { category == null || it.category == category }
                    .take(limit)
            }.getOrDefault(emptyList())
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        synchronized(allowedLock) { allowedMemory.clear() }
        mutex.withLock { runCatching { file.writeText("") } }
    }

    private fun parseLine(line: String): LogEntry? {
        val parts = line.split(SEP)
        if (parts.size != 3) return null
        val ts = parts[0].toLongOrNull() ?: return null
        val cat = runCatching { LogCategory.valueOf(parts[1]) }.getOrNull() ?: return null
        return LogEntry(ts, parts[2], cat)
    }

    private fun trim() {
        val lines = file.readLines()
        if (lines.size > MAX_LINES) {
            file.writeText(lines.takeLast(MAX_LINES).joinToString("\n", postfix = "\n"))
        }
    }
}
