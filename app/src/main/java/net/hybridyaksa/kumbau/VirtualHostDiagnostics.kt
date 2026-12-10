package net.hybridyaksa.kumbau

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.util.Locale

data class VirtualHostDiagnostics(
    val androidRelease: String,
    val apiLevel: Int,
    val supportedAbis: List<String>,
    val totalMemoryMb: Long,
    val availableMemoryMb: Long
) {
    val isArm64: Boolean
        get() = supportedAbis.any { it.equals("arm64-v8a", ignoreCase = true) }
}

fun readVirtualHostDiagnostics(context: Context): VirtualHostDiagnostics {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memory = ActivityManager.MemoryInfo()
    manager.getMemoryInfo(memory)
    return VirtualHostDiagnostics(
        androidRelease = Build.VERSION.RELEASE ?: "Unknown",
        apiLevel = Build.VERSION.SDK_INT,
        supportedAbis = Build.SUPPORTED_ABIS.toList(),
        totalMemoryMb = memory.totalMem / (1024L * 1024L),
        availableMemoryMb = memory.availMem / (1024L * 1024L)
    )
}

fun Long.toMemoryLabel(): String =
    String.format(Locale.US, "%.1f GB", this / 1024.0)
