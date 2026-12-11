package net.hybridyaksa.kumbau

import android.content.Context
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Explicit BlackBox integration boundary. BlackBox must call this from a
 * guest-process execution hook; this object does not intercept Runtime.exec.
 */
object VirtualRootBridge {
    data class RequestResult(val granted: Boolean, val exitCode: Int, val output: String)

    fun handleRequest(context: Context, virtualPackageName: String, commandLine: String): RequestResult {
        if (!isAuthorized(context, virtualPackageName)) {
            return RequestResult(false, 1, "Akses Root Virtual ditolak atau paket belum terdaftar.")
        }
        val result = VirtualRootEngine.execute(context, commandLine)
        return RequestResult(result.exitCode == 0, result.exitCode, result.output)
    }

    /**
     * Returns a Process-compatible emulation for guest requests using su -c.
     * Null means denied; callers must fail closed and must never invoke host su.
     */
    fun startVirtualSuProcess(context: Context, virtualPackageName: String, arguments: List<String>): Process? {
        if (!isAuthorized(context, virtualPackageName)) return null
        val command = when {
            arguments.size >= 2 && arguments[0] == "-c" -> arguments.drop(1).joinToString(" ")
            arguments.size == 1 && arguments[0].isNotBlank() -> arguments[0]
            else -> return VirtualProcess(2, "", "Format yang didukung: su -c <perintah>.")
        }
        val result = VirtualRootEngine.execute(context, command)
        return VirtualProcess(result.exitCode, result.output, if (result.exitCode == 0) "" else result.output)
    }

    private fun isAuthorized(context: Context, packageName: String): Boolean {
        val installed = runCatching {
            CloneEngine.clonedApps(context).any { it.packageName == packageName }
        }.getOrDefault(false)
        return installed && VirtualRootEngine.isEnabled(context) &&
            VirtualRootEngine.hasAppGrant(context, packageName)
    }

    private class VirtualProcess(private val code: Int, stdout: String, stderr: String) : Process() {
        private val out = ByteArrayInputStream(stdout.toByteArray(Charsets.UTF_8))
        private val err = ByteArrayInputStream(stderr.toByteArray(Charsets.UTF_8))
        private val input = ByteArrayOutputStream()
        override fun getOutputStream(): OutputStream = input
        override fun getInputStream(): InputStream = out
        override fun getErrorStream(): InputStream = err
        override fun waitFor(): Int = code
        override fun exitValue(): Int = code
        override fun destroy() = Unit
        override fun isAlive(): Boolean = false
    }
}
