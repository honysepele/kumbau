package net.hybridyaksa.kumbau

import android.content.Context
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit

/** Headless Linux guest. UID 0 is isolated inside QEMU, never Android host root. */
object QemuGuest {
    private const val END = "__KUMBAU_GUEST_END__"
    @Volatile private var process: Process? = null
    @Volatile private var writer: BufferedWriter? = null
    @Volatile private var reader: BufferedReader? = null
    private val lifecycle = Any()
    private val commandLock = Any()

    fun guestDir(context: Context) = File(VirtualEngineRuntime.runtimeDirectory(context), "guest")
    fun isRunning(): Boolean = process?.isAlive == true

    fun missing(context: Context): String? {
        val runtime = VirtualEngineRuntime.runtimeDirectory(context)
        if (!File(runtime, "bin/qemu-system-aarch64").isFile) return "Runtime QEMU belum dipasang."
        val guest = guestDir(context)
        if (!File(guest, "Image").isFile) return "Kernel guest/Image belum tersedia."
        if (!File(guest, "initrd.img").isFile) return "Guest initrd.img belum tersedia."
        return null
    }

    fun start(context: Context): Result<String> = runCatching {
        synchronized(lifecycle) {
            if (isRunning()) return@runCatching "Guest QEMU sudah berjalan."
            missing(context)?.let { error(it) }
            val runtime = VirtualEngineRuntime.runtimeDirectory(context)
            val guest = guestDir(context)
            val builder = ProcessBuilder(
                File(runtime, "bin/qemu-system-aarch64").absolutePath,
                "-machine", "virt", "-cpu", "cortex-a72", "-smp", "1", "-m", "256",
                "-accel", "tcg", "-kernel", File(guest, "Image").absolutePath,
                "-initrd", File(guest, "initrd.img").absolutePath,
                "-append", "console=ttyAMA0 rdinit=/init",
                "-display", "none", "-serial", "stdio", "-monitor", "none", "-nic", "none"
            ).directory(runtime).redirectErrorStream(true)
            builder.environment()["LD_LIBRARY_PATH"] = File(runtime, "lib").absolutePath
            builder.environment()["HOME"] = context.filesDir.absolutePath
            builder.environment()["TMPDIR"] = context.cacheDir.absolutePath
            val child = builder.start()
            process = child
            writer = BufferedWriter(OutputStreamWriter(child.outputStream))
            reader = BufferedReader(InputStreamReader(child.inputStream))
        }
        val probe = executeRaw("id", 120000)
        if (probe.first != 0 || !probe.second.contains("uid=0")) {
            stop()
            error("Guest tidak siap sebagai UID 0: " + probe.second.take(240))
        }
        executeRaw("stty -echo", 5000)
        "Guest Linux aktif (UID 0 di dalam VM): " + probe.second.trim().take(120)
    }

    fun stop() {
        synchronized(lifecycle) {
            runCatching { writer?.apply { write("poweroff -f\n"); flush() } }
            val old = process
            process = null
            writer = null
            reader = null
            if (old != null) Thread {
                runCatching { if (!old.waitFor(3, TimeUnit.SECONDS)) old.destroyForcibly() }
            }.apply { isDaemon = true; start() }
        }
    }

    fun exec(command: String): VirtualRootEngine.Result {
        if (!isRunning()) return VirtualRootEngine.Result(1, "Guest QEMU tidak berjalan.")
        if (command.isBlank() || command.length > 256 ||
            command.any { it == ';' || it == '|' || it == '&' || it == '`' || it == '$' || it == '>' || it == '<' || it == '\n' || it == '\r' }) {
            return VirtualRootEngine.Result(126, "Perintah guest ditolak.")
        }
        val result = executeRaw(command, 10000)
        return VirtualRootEngine.Result(result.first, result.second)
    }

    private fun executeRaw(command: String, timeout: Long): Pair<Int, String> = synchronized(commandLock) {
        val out = writer ?: return -1 to "Guest tidak berjalan."
        val input = reader ?: return -1 to "Guest tidak berjalan."
        out.write(command + "; echo \"" + END + " $?\n")
        out.flush()
        val deadline = System.currentTimeMillis() + timeout
        val result = StringBuilder()
        val marker = Regex("^" + END + " (\\d+)$")
        while (System.currentTimeMillis() < deadline) {
            if (process?.isAlive != true) return -1 to "Guest berhenti."
            if (!input.ready()) { Thread.sleep(20); continue }
            val line = input.readLine() ?: break
            val match = marker.matchEntire(line.trim())
            if (match != null) return match.groupValues[1].toInt() to result.toString().trim()
            if (result.length < 65536) result.appendLine(line)
        }
        return 124 to "Waktu habis menunggu respons guest."
    }
}
