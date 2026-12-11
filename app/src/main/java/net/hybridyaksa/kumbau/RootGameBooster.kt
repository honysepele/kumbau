package net.hybridyaksa.kumbau

import java.util.concurrent.TimeUnit

/**
 * Checks and uses an already-installed device root manager.
 * This cannot root an unrooted phone or grant root to BlackBox guest processes.
 */
object RootGameBooster {
    data class State(val rootAvailable: Boolean, val performanceMode: Boolean, val message: String)

    fun inspect(): State {
        val root = runCatching { runRoot("id") }.getOrElse {
            return State(false, false, "Root tidak tersedia: ${it.message ?: "su tidak dapat dijalankan"}. Perangkat harus sudah di-root dan memiliki Magisk/SuperSU.")
        }
        if (root.exitCode != 0 || !root.output.contains("uid=0")) {
            val detail = root.output.ifBlank { "Permintaan root ditolak atau daemon root tidak merespons." }
            return State(false, false, "Akses root tidak diberikan. $detail")
        }

        val mode = runCatching { runRoot("cmd power get-fixed-performance-mode-enabled") }.getOrNull()
        val enabled = mode?.exitCode == 0 && mode.output.trim().equals("true", ignoreCase = true)
        val message = when {
            mode == null || mode.exitCode != 0 ->
                "Root perangkat aktif, tetapi Android tidak menyediakan pemeriksaan fixed-performance mode."
            enabled -> "Root aktif. Fixed-performance mode Android sedang aktif."
            else -> "Root perangkat aktif. Fixed-performance mode sedang nonaktif."
        }
        return State(true, enabled, message)
    }

    fun setPerformanceMode(enabled: Boolean): Result<State> = runCatching {
        val root = runRoot("id")
        check(root.exitCode == 0 && root.output.contains("uid=0")) {
            "Akses root belum diberikan. Pastikan perangkat sudah di-root dan izinkan permintaan Kumbau di Magisk/SuperSU."
        }
        val result = runRoot("cmd power set-fixed-performance-mode-enabled ${if (enabled) "true" else "false"}")
        check(result.exitCode == 0) {
            result.output.ifBlank { "Perintah fixed-performance mode tidak didukung perangkat." }
        }
        val verified = runRoot("cmd power get-fixed-performance-mode-enabled")
        check(verified.exitCode == 0) { "Status mode performa tidak dapat diverifikasi." }
        val actual = verified.output.trim().equals("true", ignoreCase = true)
        check(actual == enabled) { "Status performa tidak berubah sesuai permintaan." }
        State(true, actual, if (actual) "Fixed-performance mode berhasil diaktifkan." else "Fixed-performance mode berhasil dinonaktifkan.")
    }

    private data class CommandResult(val exitCode: Int, val output: String)

    private fun runRoot(command: String): CommandResult {
        val process = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()
        val completed = process.waitFor(20, TimeUnit.SECONDS)
        if (!completed) {
            process.destroyForcibly()
            return CommandResult(124, "Waktu tunggu root habis. Periksa dialog izin Magisk/SuperSU.")
        }
        val output = process.inputStream.bufferedReader().use { it.readText().trim() }
        return CommandResult(process.exitValue(), output)
    }
}
