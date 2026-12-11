package net.hybridyaksa.kumbau

import java.util.concurrent.TimeUnit

/**
 * Optional bridge to an already-installed host root manager (SuperSU/Magisk).
 *
 * This only verifies host root access. It does not create root privileges and
 * does not expose host root to apps running inside BlackBox.
 */
object SuperuserBridge {
    fun requestHostRootAccess(): String {
        val process = try {
            ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
        } catch (_: Exception) {
            return "Perintah su tidak ditemukan. HP tidak menyediakan layanan SuperSU/Magisk."
        }

        return try {
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                "Permintaan root tidak dijawab atau ditolak dalam 8 detik."
            } else {
                val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
                if (process.exitValue() == 0 && output.contains("uid=0")) {
                    "Terhubung: layanan root host memberi UID 0. Ini belum mengaktifkan root virtual di aplikasi clone."
                } else {
                    "Akses root tidak diberikan. Pastikan perangkat sudah di-root dan izinkan permintaan pada aplikasi SuperSU/Magisk. " + output.take(160)
                }
            }
        } catch (error: Exception) {
            process.destroyForcibly()
            "Pemeriksaan layanan root gagal: " + (error.message ?: "kesalahan tidak diketahui")
        }
    }
}
