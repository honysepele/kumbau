package net.hybridyaksa.kumbau

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import com.tegufy.blackbox.BlackBoxCore
import androidx.core.graphics.drawable.toBitmap

data class CloneApp(
    val packageName: String,
    val label: String,
    val icon: android.graphics.Bitmap
)

object CloneEngine {
    const val USER_ID = 0

    fun availableApps(context: Context): List<CloneApp> {
        val pm = context.packageManager
        return pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .asSequence()
            .filter { it.packageName != context.packageName }
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .mapNotNull { info ->
                runCatching {
                    CloneApp(
                        packageName = info.packageName,
                        label = pm.getApplicationLabel(info).toString(),
                        icon = pm.getApplicationIcon(info).toBitmap(96, 96)
                    )
                }.getOrNull()
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun clonedApps(): List<String> =
        runCatching {
            BlackBoxCore.get().getInstalledApplications(0, USER_ID)
                .map { it.packageName }
                .distinct()
        }.getOrDefault(emptyList())

    fun cloneInstalledApp(packageName: String): Result<Unit> = runCatching {
        val result = BlackBoxCore.get().installPackageAsUser(packageName, USER_ID)
        check(result.success) { result.msg ?: "Mesin clone gagal memasang aplikasi." }
    }

    fun cloneApk(context: Context, uri: Uri): Result<Unit> = runCatching {
        val result = BlackBoxCore.get().installPackageAsUser(uri, USER_ID)
        check(result.success) { result.msg ?: "Mesin clone gagal memasang APK." }
    }

    fun launch(packageName: String): Result<Unit> = runCatching {
        check(BlackBoxCore.get().launchApk(packageName, USER_ID)) {
            "Aplikasi gagal dijalankan di ruang clone."
        }
    }

    fun remove(packageName: String): Result<Unit> = runCatching {
        BlackBoxCore.get().uninstallPackageAsUser(packageName, USER_ID)
    }
}
