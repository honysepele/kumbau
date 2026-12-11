package net.hybridyaksa.kumbau

import android.content.Context
import java.io.File

/**
 * Experimental userspace-only root compatibility sandbox.
 *
 * This does NOT launch a host shell, call su, change Android credentials,
 * or grant privileges to BlackBox applications. It only emulates a tiny,
 * allowlisted command surface for Kumbau-side integration tests.
 */
object VirtualRootEngine {
    data class Result(val exitCode: Int, val output: String)

    private val allowedCommands = setOf("id", "whoami", "pwd", "getprop", "mount")

    fun initialize(context: Context): Result = runCatching {
        val root = File(context.filesDir, "virtual-root").apply { mkdirs() }
        listOf("bin", "system", "vendor", "data", "tmp").forEach {
            File(root, it).mkdirs()
        }
        File(root, "engine.conf").writeText(
            "engine=KumbauVirtualRoot\nmode=userspace-emulation\nhost_root=false\n"
        )
        Result(0, "Virtual Root Engine siap. Sandbox userspace dibuat di penyimpanan privat Kumbau.")
    }.getOrElse {
        Result(1, "Gagal menyiapkan sandbox: ${it.message ?: "kesalahan I/O"}")
    }

    fun execute(context: Context, commandLine: String): Result {
        val root = File(context.filesDir, "virtual-root")
        if (!File(root, "engine.conf").isFile) {
            return Result(1, "Engine belum diinisialisasi.")
        }
        if (commandLine.length > 256 || commandLine.any { it in ";|&`$><\n\r" }) {
            return Result(126, "Ditolak: sintaks shell atau karakter kontrol tidak diizinkan.")
        }
        val args = commandLine.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (args.isEmpty()) return Result(2, "Perintah kosong.")
        val command = args.first().substringAfterLast('/')
        if (command !in allowedCommands) {
            return Result(126, "Perintah '$command' tidak tersedia dalam sandbox virtual.")
        }
        return when (command) {
            "id" -> Result(0, "uid=0(virtual-root) gid=0(virtual-root) groups=0(virtual-root) [EMULATED]")
            "whoami" -> Result(0, "virtual-root [EMULATED]")
            "pwd" -> Result(0, "/")
            "getprop" -> {
                val key = args.getOrNull(1)
                val value = when (key) {
                    "ro.build.type" -> "user"
                    "ro.debuggable" -> "1"
                    "ro.secure" -> "0"
                    "ro.kumbau.virtual_root" -> "1"
                    else -> ""
                }
                Result(0, value)
            }
            "mount" -> Result(0, "Virtual mounts only: /system, /vendor, /data (sandbox view) [EMULATED]")
            else -> Result(126, "Perintah tidak didukung.")
        }
    }

    fun isInitialized(context: Context): Boolean =
        File(context.filesDir, "virtual-root/engine.conf").isFile
}
