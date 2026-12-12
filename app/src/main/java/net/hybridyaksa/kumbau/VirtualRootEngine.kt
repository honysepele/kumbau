package net.hybridyaksa.kumbau

import android.content.Context
import java.io.File

/** Userspace-only root command emulator. Never grants host UID 0 or calls host su. */
object VirtualRootEngine {
    data class Result(val exitCode: Int, val output: String)
    private val allowedCommands = setOf("id", "whoami", "pwd", "getprop", "mount", "getenforce", "setenforce", "which", "command", "uname")
    private fun rootDir(context: Context) = File(context.filesDir, "virtual-root")

    fun setEnabled(context: Context, enabled: Boolean): kotlin.Result<Unit> = runCatching {
        val root = rootDir(context)
        if (enabled) {
            val initialized = initialize(context)
            check(initialized.exitCode == 0) { initialized.output }
            File(root, "enabled.flag").writeText("enabled")
        } else File(root, "enabled.flag").delete()
        Unit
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
        val root = rootDir(context).apply { mkdirs() }
        listOf("bin", "system", "vendor", "data", "tmp").forEach { File(root, it).mkdirs() }
        File(root, "engine.conf").writeText("engine=KumbauVirtualRoot\nmode=userspace-emulation\nhost_root=false\nkernel_access=false\n")
        Result(0, "Sandbox userspace siap.")
    }.getOrElse { Result(1, "Gagal menyiapkan sandbox: ${it.message ?: "kesalahan I/O"}") }

    /** Only one allowlisted command is accepted; shell operators are rejected. */
    fun execute(context: Context, commandLine: String): Result {
        if (!isEnabled(context)) return Result(1, "Root Virtual sedang nonaktif.")
        if (commandLine.length > 256 || commandLine.any { it in ";|&\u0060$><\n\r" }) {
            return Result(126, "Ditolak: sintaks shell tidak diizinkan.")
        }
        val args = commandLine.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (args.isEmpty()) return Result(2, "Perintah kosong.")
        val command = args.first().substringAfterLast('/')
        if (command == "su") {
            if (!QemuGuest.isRunning()) return Result(1, "Guest QEMU belum aktif. UID 0 simulasi tidak diberikan.")
            val inner = when {
                args.size == 1 -> "id"
                args.size >= 3 && args[1] == "-c" -> args.drop(2).joinToString(" ")
                else -> return Result(2, "Format yang didukung: su atau su -c <perintah>.")
            }
            return QemuGuest.exec(inner)
        }
        if (QemuGuest.isRunning()) return QemuGuest.exec(commandLine.trim())
        val command = args.first().substringAfterLast('/')
        if (command !in allowedCommands) return Result(126, "Perintah '$command' tidak tersedia dalam sandbox virtual.")
        return when (command) {
            "id" -> Result(1, "Guest QEMU belum aktif; UID 0 emulasi tidak dilaporkan sebagai root.")
            "whoami" -> Result(1, "Guest QEMU belum aktif.")
            "pwd" -> Result(0, "/")
            "uname" -> Result(0, "Linux kumbau-virtual 5.10.0 #1 SMP aarch64 Android [EMULATED]")
            "getenforce" -> Result(0, "Permissive [EMULATED]")
            "setenforce" -> {
                if (args.getOrNull(1) !in setOf("0", "1")) Result(2, "Gunakan setenforce 0 atau 1.")
                else {
                    File(rootDir(context), "selinux.mode").writeText(if (args[1] == "0") "Permissive" else "Enforcing")
                    Result(0, "")
                }
            }
            "which" -> if (args.getOrNull(1) == "su") Result(0, "/system/xbin/su [VIRTUAL]") else Result(1, "")
            "command" -> if (args.getOrNull(1) == "-v" && args.getOrNull(2) == "su") Result(0, "/system/xbin/su [VIRTUAL]") else Result(1, "")
            "getprop" -> {
                val value = when (args.getOrNull(1)) {
                    "ro.build.type" -> "user"
                    "ro.debuggable" -> "1"
                    "ro.secure" -> "0"
                    "ro.kumbau.virtual_root" -> "1"
                    "ro.build.tags" -> "test-keys"
                    else -> ""
                }
                Result(0, value)
            }
            "mount" -> Result(0, "Virtual mounts: /system /vendor /data (sandbox view) [EMULATED]")
            else -> Result(126, "Perintah tidak didukung.")
        }
    }

    fun isInitialized(context: Context): Boolean = File(rootDir(context), "engine.conf").isFile
}
