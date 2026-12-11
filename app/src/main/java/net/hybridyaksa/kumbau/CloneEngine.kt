package net.hybridyaksa.kumbau

import android.content.Context
import android.content.pm.PackageManager
import java.io.File
import java.util.concurrent.TimeUnit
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

    fun clonedApps(context: Context): List<CloneApp> =
        runCatching {
            val pm = context.packageManager
            BlackBoxCore.get().getInstalledApplications(0, USER_ID)
                .distinctBy { it.packageName }
                .map { info ->
                    val label = runCatching { info.loadLabel(pm).toString() }
                        .getOrDefault(info.packageName.substringAfterLast('.'))
                    val icon = runCatching { info.loadIcon(pm).toBitmap(96, 96) }
                        .getOrElse { pm.defaultActivityIcon.toBitmap(96, 96) }
                    CloneApp(info.packageName, label, icon)
                }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())

    fun cloneInstalledApp(context: Context, packageName: String): Result<Unit> = runCatching {
        val packageInfo = context.packageManager.getPackageInfo(packageName, 0)
        val splitApks = packageInfo.applicationInfo?.splitSourceDirs.orEmpty()
        require(splitApks.isEmpty()) {
            "Aplikasi ini memakai ${splitApks.size + 1} file APK (base + split). Integrasi BlackBox Kumbau saat ini hanya memasang base APK, jadi game ini belum bisa diklon dengan benar."
        }
        val result = BlackBoxCore.get().installPackageAsUser(packageName, USER_ID)
        check(result.success) { result.msg ?: "Mesin clone gagal memasang aplikasi." }
    }

    fun cloneApk(file: java.io.File): Result<Unit> = runCatching {
        val result = BlackBoxCore.get().installPackageAsUser(file, USER_ID)
        check(result.success) { result.msg ?: "Mesin clone gagal memasang APK." }
    }

    fun launch(packageName: String): Result<Unit> = runCatching {
        check(BlackBoxCore.get().launchApk(packageName, USER_ID)) {
            "Aplikasi gagal dijalankan di ruang clone."
        }
    }

    fun remove(packageName: String): Result<Unit> = runCatching {
        val result = BlackBoxCore.get().uninstallPackageAsUser(packageName, USER_ID)
        check(result) { "Mesin clone gagal menghapus aplikasi." }
    }
}
