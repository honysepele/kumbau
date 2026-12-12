package net.hybridyaksa.kumbau

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Captures fatal Android runtime messages while a virtual app is running.
 * Android only exposes logcat entries readable by this app's UID; this is
 * best-effort diagnostics, not a guaranteed record of every native/process kill.
 */
class GameCrashLogMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val lock = Any()
    private val captured = ArrayList<String>()
    private var reader: Thread? = null
    private var logcat: Process? = null
    private var packageName: String = ""
    private var appLabel: String = ""
    private var captureRemaining = 0

    fun start(packageName: String, appLabel: String) {
        finish()
        synchronized(lock) {
            this.packageName = packageName
            this.appLabel = appLabel
            captured.clear()
            captureRemaining = 0
        }
        try {
            val process = ProcessBuilder("logcat", "-v", "threadtime", "-T", "1")
                .redirectErrorStream(true)
                .start()
            logcat = process
            reader = Thread({
                runCatching {
                    process.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            synchronized(lock) {
                                val marker = line.contains("FATAL EXCEPTION") ||
                                    line.contains("Fatal signal") ||
                                    line.contains("Fatal error") ||
                                    line.contains("ANR in") ||
                                    line.contains("am_crash") ||
                                    line.contains("has died")
                                if (marker) captureRemaining = 100
                                val matchesPackage = packageName.isNotBlank() && line.contains(packageName)
                                if (marker || matchesPackage || captureRemaining > 0) {
                                    if (captured.size < 500) captured.add(line)
                                    if (captureRemaining > 0) captureRemaining--
                                }
                            }
                        }
                    }
                }
            }, "Kumbau-GameLogcat").apply { isDaemon = true; start() }
        } catch (_: Exception) {
            synchronized(lock) { captured.add("Tidak dapat menjalankan logcat pada perangkat ini.") }
        }
    }

    fun finish(): String? {
        val process = logcat
        logcat = null
        runCatching { process?.destroy() }
        runCatching { process?.inputStream?.close() }
        runCatching { reader?.join(500) }
        reader = null

        val report = synchronized(lock) {
            if (packageName.isBlank()) return null
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            buildString {
                val fatal = captured.any { line ->
                    line.contains("FATAL EXCEPTION", ignoreCase = true) ||
                        line.contains("Fatal signal", ignoreCase = true) ||
                        line.contains("Fatal error", ignoreCase = true) ||
                        line.contains("ANR in", ignoreCase = true) ||
                        line.contains("am_crash", ignoreCase = true) ||
                        line.contains("has died", ignoreCase = true)
                }
                appendLine("KUMBAU · DIAGNOSTIK APLIKASI CLONE")
                appendLine("Pemicu laporan: Kumbau mendeteksi kamu kembali dari aplikasi clone.")
                if (fatal) {
                    appendLine("Indikasi: ditemukan penanda crash/ANR pada log yang dapat dibaca.")
                } else {
                    appendLine("Indikasi: tidak ditemukan penanda crash/ANR yang jelas.")
                    appendLine("onActivityPaused/onActivityStopped saja adalah perubahan lifecycle normal dan bukan bukti aplikasi crash atau proses mati.")
                }
                appendLine("Waktu: $timestamp")
                appendLine("Game: $appLabel")
                appendLine("Package: $packageName")
                appendLine()
                if (captured.isEmpty()) {
                    appendLine("Tidak ditemukan pesan fatal pada log yang dapat dibaca Kumbau.")
                    appendLine("Game mungkin ditutup normal, dihentikan Android, atau log proses tidak dapat diakses.")
                } else {
                    appendLine("LOG SISTEM (best-effort):")
                    captured.forEach { appendLine(it) }
                }
            }
        }

        runCatching {
            val directory = File(appContext.filesDir, "crash-reports").apply { mkdirs() }
            File(directory, "last_game_exit.txt").writeText(report)
        }
        synchronized(lock) {
            packageName = ""
            appLabel = ""
            captured.clear()
            captureRemaining = 0
        }
        return report
    }
}
