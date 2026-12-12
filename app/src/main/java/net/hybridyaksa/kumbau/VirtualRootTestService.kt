package net.hybridyaksa.kumbau

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Isolated Kumbau-owned test process for Virtual Root execution experiments.
 *
 * This service is deliberately NOT a Runtime.exec hook. It provides a safe
 * test seam while native LSPlant + a supported inline-hook backend are not
 * integrated. It never runs the host su binary and is not injected into clones.
 */
class VirtualRootTestService : Service() {
    private val binder = LocalBinder()

    inner class LocalBinder : Binder() {
        fun executeVirtualSu(arguments: Array<String>): Process {
            check(Binder.getCallingUid() == applicationInfo.uid) {
                "Only the Kumbau app UID may use this test endpoint."
            }
            require(arguments.isNotEmpty() && arguments.size <= 4)
            require(arguments.all { it.length <= 256 && it.isNotBlank() })
            require(arguments.none { arg -> arg.any { it in ";|&`$><\n\r" } })

            val command = when {
                arguments.contentEquals(arrayOf("su")) -> "id"
                arguments.size >= 3 && arguments[0] == "su" && arguments[1] == "-c" ->
                    arguments.drop(2).joinToString(" ")
                else -> throw IllegalArgumentException("Test endpoint only accepts 'su' or 'su -c <allowlisted-command>'.")
            }
            val result = VirtualRootEngine.execute(this@VirtualRootTestService, command)
            return VirtualProcess(result.exitCode, result.output)
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    private class VirtualProcess(code: Int, output: String) : Process() {
        private val stdout = ByteArrayInputStream(output.toByteArray(Charsets.UTF_8))
        private val stderr = ByteArrayInputStream(ByteArray(0))
        private val stdin = ByteArrayOutputStream()
        private val exitCode = code
        override fun getOutputStream(): OutputStream = stdin
        override fun getInputStream(): InputStream = stdout
        override fun getErrorStream(): InputStream = stderr
        override fun waitFor(): Int = exitCode
        override fun exitValue(): Int = exitCode
        override fun destroy() = Unit
        override fun isAlive(): Boolean = false
    }
}
