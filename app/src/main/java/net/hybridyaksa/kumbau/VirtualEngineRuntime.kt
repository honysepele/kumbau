package net.hybridyaksa.kumbau

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class QemuRuntimeCheck(
    val installed: Boolean,
    val executable: Boolean,
    val output: String
)

object VirtualEngineRuntime {
    private const val RUNTIME_DIR = "qemu"
    private const val BINARY = "bin/qemu-system-aarch64"

    fun runtimeDirectory(context: Context): File = File(context.filesDir, RUNTIME_DIR)

    fun installZip(context: Context, uri: Uri): String {
        val root = runtimeDirectory(context)
        val staging = File(context.filesDir, "$RUNTIME_DIR-staging")
        staging.deleteRecursively()
        if (!staging.mkdirs()) return "Gagal menyiapkan penyimpanan runtime."

        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return "File runtime tidak dapat dibuka."
            input.use { raw ->
                ZipInputStream(raw).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val name = entry.name.replace('\\\\', '/')
                        if (!name.startsWith("runtime/")) {
                            zip.closeEntry()
                            continue
                        }
                        val relative = name.removePrefix("runtime/").trimStart('/')
                        if (relative.isBlank()) {
                            zip.closeEntry()
                            continue
                        }
                        val target = File(staging, relative)
                        val base = staging.canonicalFile
                        val canonical = target.canonicalFile
                        if (canonical != base && !canonical.path.startsWith(base.path + File.separator)) {
                            throw SecurityException("Path arsip tidak aman.")
                        }
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            target.outputStream().buffered().use { output -> zip.copyTo(output) }
                        }
                        zip.closeEntry()
                    }
                }
            }

            val executable = File(staging, BINARY)
            val libraryDirectory = File(staging, "lib")
            if (!executable.isFile || !libraryDirectory.isDirectory) {
                throw IllegalArgumentException("Arsip tidak berisi binary QEMU dan library runtime.")
            }
            if (!executable.setExecutable(true, true)) {
                throw IllegalStateException("Izin eksekusi QEMU tidak dapat diaktifkan.")
            }
            root.deleteRecursively()
            if (!staging.renameTo(root)) {
                throw IllegalStateException("Runtime tidak dapat dipindahkan ke penyimpanan aplikasi.")
            }
            return "Runtime QEMU tersimpan di penyimpanan privat Kumbau. Jalankan pemeriksaan versi untuk menguji binary."
        } catch (error: Exception) {
            staging.deleteRecursively()
            return "Instalasi runtime gagal: ${error.message ?: error.javaClass.simpleName}"
        }
    }

    fun check(context: Context): QemuRuntimeCheck {
        val root = runtimeDirectory(context)
        val executable = File(root, BINARY)
        if (!executable.isFile) {
            return QemuRuntimeCheck(false, false, "Runtime QEMU belum dipasang.")
        }
        if (!executable.canExecute() && !executable.setExecutable(true, true)) {
            return QemuRuntimeCheck(true, false, "Binary QEMU tidak memiliki izin eksekusi.")
        }

        val log = File(context.cacheDir, "qemu-version-check.txt")
        return try {
            val process = ProcessBuilder(executable.absolutePath, "--version")
                .directory(root)
                .redirectErrorStream(true)
                .redirectOutput(log)
            process.environment()["LD_LIBRARY_PATH"] = File(root, "lib").absolutePath
            process.environment()["HOME"] = context.filesDir.absolutePath
            process.environment()["TMPDIR"] = context.cacheDir.absolutePath
            val child = process.start()
            if (!child.waitFor(15, TimeUnit.SECONDS)) {
                child.destroyForcibly()
                return QemuRuntimeCheck(true, false, "QEMU tidak selesai dalam batas 15 detik.")
            }
            val output = if (log.isFile) log.readText().take(3000) else ""
            QemuRuntimeCheck(
                installed = true,
                executable = child.exitValue() == 0 && output.contains("QEMU"),
                output = "Exit code: ${child.exitValue()}\\n$output".trim()
            )
        } catch (error: Exception) {
            QemuRuntimeCheck(true, false, "QEMU gagal dijalankan: ${error.message ?: error.javaClass.simpleName}")
        }
    }
}
