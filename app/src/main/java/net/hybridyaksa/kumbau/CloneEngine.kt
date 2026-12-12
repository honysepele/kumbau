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

    fun clonedApps(context: Context): List<CloneApp> {
        BlackBoxStartup.awaitReady()
        val pm = context.packageManager
        return BlackBoxCore.get().getInstalledApplications(0, USER_ID)
            .distinctBy { it.packageName }
            .map { info ->
                val label = runCatching { info.loadLabel(pm).toString() }
                    .getOrDefault(info.packageName.substringAfterLast('.'))
                val icon = runCatching { info.loadIcon(pm).toBitmap(96, 96) }
                    .getOrElse { pm.defaultActivityIcon.toBitmap(96, 96) }
                CloneApp(info.packageName, label, icon)
            }
            .sortedBy { it.label.lowercase() }
    }

    fun cloneInstalledApp(context: Context, packageName: String): Result<Unit> = runCatching {
        BlackBoxStartup.awaitReady()
        context.packageManager.getPackageInfo(packageName, 0)
        // Do not reject split-installed apps before BlackBox gets a chance to resolve their package layout.
        val result = BlackBoxCore.get().installPackageAsUser(packageName, USER_ID)
        check(result.success) { result.msg ?: "Mesin clone gagal memasang aplikasi." }
    }

    /** Install BlackBox's bundled GMS set from packages already present on the host device. */
    fun googleServicesSupported(): Boolean = runCatching {
        BlackBoxStartup.awaitReady()
        BlackBoxCore.get().isSupportGms()
    }.getOrDefault(false)

    fun googleServicesInstalled(): Boolean = runCatching {
        BlackBoxStartup.awaitReady()
        BlackBoxCore.get().isInstallGms(USER_ID)
    }.getOrDefault(false)

    fun installGoogleServices(): Result<Unit> = runCatching {
        BlackBoxStartup.awaitReady()
        check(googleServicesSupported()) {
            "Google Play Services tidak ditemukan di HP utama. Pasang/aktifkan Google Play Services terlebih dahulu."
        }
        val result = BlackBoxCore.get().installGms(USER_ID)
        check(result.success) { result.msg ?: "BlackBox gagal memasang Google Services." }
    }

    fun uninstallGoogleServices(): Result<Unit> = runCatching {
        BlackBoxStartup.awaitReady()
        check(BlackBoxCore.get().uninstallGms(USER_ID)) { "Google Services belum berhasil dihapus dari ruang clone." }
    }

    fun cloneApk(file: java.io.File): Result<Unit> = runCatching {
        BlackBoxStartup.awaitReady()
        val result = BlackBoxCore.get().installPackageAsUser(file, USER_ID)
        check(result.success) { result.msg ?: "Mesin clone gagal memasang APK." }
    }

    fun launch(packageName: String): Result<Unit> = runCatching {
        BlackBoxStartup.awaitReady()
        check(BlackBoxCore.get().launchApk(packageName, USER_ID)) {
            "Aplikasi gagal dijalankan di ruang clone."
        }
    }

    fun remove(packageName: String): Result<Unit> = runCatching {
        BlackBoxStartup.awaitReady()
        BlackBoxCore.get().uninstallPackageAsUser(packageName, USER_ID)
    }
}
