package net.hybridyaksa.kumbau

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import androidx.annotation.Keep
import com.tegufy.blackbox.core.system.BProcessManagerService
import com.tegufy.blackbox.virtualroot.IVirtualRootService

/**
 * Private host-side IPC endpoint for BlackBox guest processes.
 *
 * Caller identity is resolved from BlackBox's host-owned ProcessRecord; package
 * names supplied in a parcel are never trusted. This service never launches a
 * host shell or a device su binary.
 */
@Keep
class VirtualRootBinderService : Service() {
    private val endpoint = object : IVirtualRootService.Stub() {
        override fun execute(request: Bundle?): Bundle {
            val requestId = request?.getLong(KEY_REQUEST_ID, -1L) ?: -1L
            fun response(status: String, exitCode: Int, output: String = "") = Bundle().apply {
                putString(KEY_STATUS, status)
                putLong(KEY_REQUEST_ID, requestId)
                putInt(KEY_EXIT_CODE, exitCode)
                putString(KEY_STDOUT, output.take(MAX_OUTPUT))
                putString(KEY_STDERR, if (exitCode == 0) "" else output.take(MAX_OUTPUT))
            }

            if (request == null || request.getInt(KEY_PROTOCOL_VERSION, -1) != PROTOCOL_VERSION) {
                return response("INVALID_REQUEST", 2, "Protokol Virtual Root tidak valid.")
            }
            if (Binder.getCallingUid() != applicationInfo.uid) {
                return response("DENIED", 126, "Caller UID tidak diizinkan.")
            }

            val callerPid = Binder.getCallingPid()
            val processRecord = runCatching {
                BProcessManagerService.get().findProcessByPid(callerPid)
            }.getOrNull() ?: return response("DENIED", 126, "PID bukan proses guest BlackBox yang terdaftar.")
            if (processRecord.pid != callerPid) {
                return response("DENIED", 126, "Sesi guest tidak valid.")
            }

            val argv = request.getStringArray(KEY_ARGV)
                ?: return response("INVALID_REQUEST", 2, "Argumen perintah tidak tersedia.")
            if (argv.isEmpty() || argv.size > MAX_ARGS ||
                argv.any { it.isBlank() || it.length > MAX_ARGUMENT_LENGTH ||
                    !it.matches(Regex("[A-Za-z0-9_./:=+,-]+")) }) {
                return response("INVALID_REQUEST", 2, "Argumen kosong, terlalu panjang, atau mengandung karakter terlarang.")
            }
            val timeout = request.getLong(KEY_TIMEOUT_MS, DEFAULT_TIMEOUT_MS)
            if (timeout !in 1L..MAX_TIMEOUT_MS) {
                return response("INVALID_REQUEST", 2, "Batas waktu permintaan tidak valid.")
            }

            // Package/profile come only from the host-owned process record.
            val result = VirtualRootBridge.handleRequest(
                this@VirtualRootBinderService,
                processRecord.getPackageName(),
                argv.joinToString(" ")
            )
            val status = when {
                result.exitCode == 0 -> "OK"
                result.exitCode == 126 -> "UNSUPPORTED"
                else -> "DENIED"
            }
            return response(status, result.exitCode, result.output)
        }
    }

    override fun onBind(intent: Intent?): IBinder = endpoint

    companion object {
        const val PROTOCOL_VERSION = 1
        const val KEY_PROTOCOL_VERSION = "protocol_version"
        const val KEY_REQUEST_ID = "request_id"
        const val KEY_ARGV = "argv"
        const val KEY_TIMEOUT_MS = "timeout_ms"
        const val KEY_STATUS = "status"
        const val KEY_EXIT_CODE = "exit_code"
        const val KEY_STDOUT = "stdout"
        const val KEY_STDERR = "stderr"
        private const val MAX_ARGS = 16
        private const val MAX_ARGUMENT_LENGTH = 256
        private const val MAX_OUTPUT = 64 * 1024
        private const val DEFAULT_TIMEOUT_MS = 2_000L
        private const val MAX_TIMEOUT_MS = 2_000L
    }
}
