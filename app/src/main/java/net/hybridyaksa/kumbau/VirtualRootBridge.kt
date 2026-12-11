package net.hybridyaksa.kumbau

import android.content.Context

/**
 * Internal boundary for a future BlackBox process hook.
 *
 * This API is NOT exposed as a system su executable and is not yet called by
 * third-party apps. A BlackBox-side hook must explicitly route an app's
 * virtual su request here before ordinary shell execution can be prevented.
 */
object VirtualRootBridge {
    data class RequestResult(
        val granted: Boolean,
        val exitCode: Int,
        val output: String
    )

    fun handleRequest(
        context: Context,
        virtualPackageName: String,
        commandLine: String
    ): RequestResult {
        val installed = runCatching {
            CloneEngine.clonedApps(context).any { it.packageName == virtualPackageName }
        }.getOrDefault(false)

        if (!installed) {
            return RequestResult(false, 1, "Paket tidak terdaftar di ruang clone Kumbau.")
        }
        if (!VirtualRootEngine.isEnabled(context)) {
            return RequestResult(false, 1, "Root Virtual sedang nonaktif.")
        }
        if (!VirtualRootEngine.hasAppGrant(context, virtualPackageName)) {
            return RequestResult(false, 1, "Aplikasi belum diberi izin Root Virtual.")
        }

        val result = VirtualRootEngine.execute(context, commandLine)
        return RequestResult(
            granted = result.exitCode == 0,
            exitCode = result.exitCode,
            output = result.output
        )
    }
}
