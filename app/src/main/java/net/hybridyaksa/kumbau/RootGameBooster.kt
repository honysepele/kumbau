package net.hybridyaksa.kumbau

import java.util.concurrent.TimeUnit

/** Uses real device su only for Android's supported fixed-performance mode. */
object RootGameBooster {
    data class State(val rootAvailable: Boolean, val performanceMode: Boolean, val message: String)

    fun inspect(): State {
        val root = runRoot("id")
        if (root.exitCode != 0 || !root.output.contains("uid=0")) {
            return State(false, false, "Root perangkat tidak tersedia atau izin su ditolak.")
        }
        val mode = runRoot("cmd power get-fixed-performance-mode-enabled")
        val enabled = mode.exitCode == 0 && mode.output.trim().equals("true", ignoreCase = true)
        val message = if (mode.exitCode == 0) {
            if (enabled) "Android melaporkan fixed-performance mode aktif." else "Root siap. Fixed-performance mode sedang nonaktif."
        } else "Root terdeteksi, tetapi perangkat tidak mendukung pemeriksaan fixed-performance mode."
        return State(true, enabled, message)
    }

    fun setPerformanceMode(enabled: Boolean): Result<State> = runCatching {
        val root = runRoot("id")
        check(root.exitCode == 0 && root.output.contains("uid=0")) { "Akses root tidak diberikan." }
        val result = runRoot("cmd power set-fixed-performance-mode-enabled ${if (enabled) "true" else "false"}")
        check(result.exitCode == 0) { result.output.ifBlank { "Perintah fixed-performance mode tidak didukung perangkat." } }
        val verified = runRoot("cmd power get-fixed-performance-mode-enabled")
        check(verified.exitCode == 0) { "Status mode performa tidak dapat diverifikasi." }
        val actual = verified.output.trim().equals("true", ignoreCase = true)
        check(actual == enabled) { "Status performa tidak berubah sesuai permintaan." }
        State(true, actual, if (actual) "Mode performa berhasil diaktifkan melalui root." else "Mode performa berhasil dinonaktifkan.")
    }

    private data class CommandResult(val exitCode: Int, val output: String)

    private fun runRoot(command: String): CommandResult {
        val process = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
        if (!process.waitFor(8, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return CommandResult(124, "Waktu tunggu perintah root habis.")
        }
        val stdout = process.inputStream.bufferedReader().use { it.readText() }
        val stderr = process.errorStream.bufferedReader().use { it.readText() }
        return CommandResult(process.exitValue(), stdout.ifBlank { stderr }.trim())
    }
}
