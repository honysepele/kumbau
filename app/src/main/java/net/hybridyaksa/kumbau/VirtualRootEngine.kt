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

    private fun rootDir(context: Context) = File(context.filesDir, "virtual-root")

    fun setEnabled(context: Context, enabled: Boolean): kotlin.Result<Unit> = runCatching {
        val root = rootDir(context)
        if (enabled) {
            val initialized = initialize(context)
            check(initialized.exitCode == 0) { initialized.output }
            File(root, "enabled.flag").writeText("enabled")
            Unit
        } else {
            File(root, "enabled.flag").delete()
            Unit
        }
    }

    fun isEnabled(context: Context): Boolean = File(rootDir(context), "enabled.flag").isFile

    fun setAppGrant(context: Context, packageName: String, granted: Boolean) {
        require(packageName.matches(Regex("[A-Za-z0-9_.]+")))
        val file = File(rootDir(context), "grants")
        val current = if (file.isFile) file.readLines().toMutableSet() else mutableSetOf()
        if (granted) current.add(packageName) else current.remove(packageName)
        file.parentFile?.mkdirs()
        file.writeText(current.sorted().joinToString("\n"))
    }

    fun hasAppGrant(context: Context, packageName: String): Boolean =
        File(rootDir(context), "grants").takeIf { it.isFile }?.readLines()?.contains(packageName) == true

    fun grantedApps(context: Context): Set<String> =
        File(rootDir(context), "grants").takeIf { it.isFile }?.readLines()?.toSet() ?: emptySet()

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
        if (!isEnabled(context)) {
            return Result(1, "Root Virtual sedang nonaktif.")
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
