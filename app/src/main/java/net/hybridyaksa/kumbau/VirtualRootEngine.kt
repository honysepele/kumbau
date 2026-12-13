package net.hybridyaksa.kumbau

import android.content.Context
import java.io.File

/**
 * Userspace-only root command emulator. Never grants host UID 0 or calls host su.
 *
 * It understands `su`, `su -c <cmd>` and `su 0 -c <cmd>` wrappers, so a guest that asks
 * `su -c id` gets the same answer as one that asks `id`, and a small set of sandbox-only
 * commands. Everything else fails closed.
 */
object VirtualRootEngine {
    data class Result(val exitCode: Int, val output: String)

    private val allowedCommands = setOf(
        "id", "whoami", "pwd", "getprop", "mount", "getenforce", "setenforce",
        "which", "command", "uname", "echo", "ls", "env",
    )
    private const val MAX_COMMAND_LENGTH = 256
    private val whitespace = Regex("\\s+")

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
        val current = grantedApps(context).toMutableSet()
        if (granted) current.add(packageName) else current.remove(packageName)
        file.parentFile?.mkdirs()
        file.writeText(current.sorted().joinToString("\n"))
    }

    fun hasAppGrant(context: Context, packageName: String): Boolean =
        grantedApps(context).contains(packageName)

    fun grantedApps(context: Context): Set<String> =
        File(rootDir(context), "grants").takeIf { it.isFile }
            ?.readLines()?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
            ?: emptySet()

    fun initialize(context: Context): Result = runCatching {
        val root = rootDir(context).apply { mkdirs() }
        listOf("bin", "system", "vendor", "data", "tmp").forEach { File(root, it).mkdirs() }
        File(root, "engine.conf").writeText("engine=KumbauVirtualRoot\nmode=userspace-emulation\nhost_root=false\nkernel_access=false\n")
        Result(0, "Sandbox userspace siap.")
    }.getOrElse { Result(1, "Gagal menyiapkan sandbox: ${it.message ?: "kesalahan I/O"}") }

    /** Only allowlisted commands are accepted; shell operators are rejected. */
    fun execute(context: Context, commandLine: String): Result {
        if (!isEnabled(context)) return Result(1, "Root Virtual sedang nonaktif.")
        if (commandLine.length > MAX_COMMAND_LENGTH || commandLine.any { it in ";|&\u0060$><\n\r" }) {
            return Result(126, "Ditolak: sintaks shell tidak diizinkan.")
        }
        var args = commandLine.trim()
            .replace("\"", "")
            .replace("'", "")
            .split(whitespace)
            .filter { it.isNotEmpty() }
        if (args.isEmpty()) return Result(2, "Perintah kosong.")

        // Unwrap `su`, `su -c cmd`, `su 0 -c cmd`, `/system/xbin/su -c cmd`.
        if (args.first().substringAfterLast('/') == "su") {
            args = args.drop(1)
            if (args.firstOrNull() == "0" || args.firstOrNull() == "root") args = args.drop(1)
            if (args.firstOrNull() == "-c") args = args.drop(1)
            if (args.isEmpty()) {
                return Result(2, "Shell interaktif tidak didukung. Gunakan: su -c <perintah> [EMULATED]")
            }
        }

        val command = args.first().substringAfterLast('/')
        if (command !in allowedCommands) return Result(126, "Perintah '$command' tidak tersedia dalam sandbox virtual.")
        return when (command) {
            "id" -> Result(0, "uid=0(virtual-root) gid=0(virtual-root) groups=0(virtual-root) [EMULATED]")
            "whoami" -> Result(0, "virtual-root [EMULATED]")
            "pwd" -> Result(0, "/")
            "uname" -> Result(0, "Linux kumbau-virtual 5.10.0 #1 SMP aarch64 Android [EMULATED]")
            "getenforce" -> {
                val mode = File(rootDir(context), "selinux.mode").takeIf { it.isFile }?.readText()?.trim()
                    ?.takeIf { it == "Permissive" || it == "Enforcing" } ?: "Permissive"
                Result(0, "$mode [EMULATED]")
            }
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
            "echo" -> Result(0, args.drop(1).joinToString(" "))
            "env" -> Result(0, "PATH=/system/bin:/system/xbin\nHOME=/data\nUSER=virtual-root [EMULATED]")
            "ls" -> listSandbox(context, args.getOrNull(1))
            else -> Result(126, "Perintah tidak didukung.")
        }
    }

    /** Lists a folder inside the sandbox only; anything that resolves outside it is refused. */
    private fun listSandbox(context: Context, path: String?): Result {
        val root = rootDir(context)
        return runCatching {
            val base = root.canonicalFile
            val target = if (path.isNullOrBlank()) base else File(base, path.trimStart('/')).canonicalFile
            if (target != base && !target.path.startsWith(base.path + File.separator)) {
                return Result(1, "ls: di luar sandbox ditolak")
            }
            if (!target.exists()) return Result(1, "ls: tidak ditemukan: ${path ?: "/"}")
            if (target.isFile) return Result(0, target.name)
            Result(0, target.list().orEmpty().sorted().joinToString("\n"))
        }.getOrElse { Result(1, "ls: gagal membaca sandbox") }
    }

    fun isInitialized(context: Context): Boolean = File(rootDir(context), "engine.conf").isFile
}
