package net.hybridyaksa.kumbau.scan

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class RiskLevel { LOW, MEDIUM, HIGH }

data class AppRisk(
    val packageName: String,
    val label: String,
    val score: Int,
    val level: RiskLevel,
    val reasons: List<String>,
)

data class ScanResult(
    val scanned: Int,
    val risks: List<AppRisk>,
    /** Android's Private DNS mode: "off", "opportunistic", "hostname" or null if unknown. */
    val privateDnsMode: String?,
)

/**
 * Heuristic scan of the installed (non-system) apps. It looks at HOW an app was installed and at
 * the powerful capabilities it asks for. It does not recognise malware signatures, so a low score
 * is not a guarantee, and a high score only means "worth a closer look".
 */
object AppScanner {

    private val trustedInstallers = setOf(
        "com.android.vending",
        "com.sec.android.app.samsungapps",
        "com.huawei.appmarket",
        "com.xiaomi.mipicks",
        "com.xiaomi.market",
        "com.heytap.market",
        "com.vivo.appstore",
        "com.amazon.venezia",
        "org.fdroid.fdroid",
    )

    private const val BIND_ACCESSIBILITY = "android.permission.BIND_ACCESSIBILITY_SERVICE"
    private const val BIND_NOTIFICATION_LISTENER = "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"
    private const val BIND_DEVICE_ADMIN = "android.permission.BIND_DEVICE_ADMIN"

    suspend fun scan(context: Context): ScanResult = withContext(Dispatchers.Default) {
        val pm = context.packageManager
        val packages = installedPackages(pm)
        var scanned = 0
        val risks = mutableListOf<AppRisk>()

        for (info in packages) {
            val app = info.applicationInfo ?: continue
            if (info.packageName == context.packageName) continue
            val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (isSystem) continue
            scanned++

            val perms = info.requestedPermissions?.toSet().orEmpty()
            val detail = detailInfo(pm, info.packageName)
            val servicePerms = detail?.services?.mapNotNull { it.permission }?.toSet().orEmpty()
            val receiverPerms = detail?.receivers?.mapNotNull { it.permission }?.toSet().orEmpty()

            var score = 0
            val reasons = mutableListOf<String>()

            val installer = installerOf(pm, info.packageName)
            val sideloaded = installer == null || installer !in trustedInstallers
            if (sideloaded) {
                score += 2
                reasons += "Dipasang di luar toko aplikasi resmi"
            }

            val accessibility = BIND_ACCESSIBILITY in servicePerms
            if (accessibility) {
                score += 3
                reasons += "Layanan aksesibilitas: dapat membaca layar dan menekan tombol"
            }
            if (BIND_NOTIFICATION_LISTENER in servicePerms) {
                score += 2
                reasons += "Dapat membaca semua notifikasi (termasuk kode OTP)"
            }
            if (BIND_DEVICE_ADMIN in receiverPerms) {
                score += 2
                reasons += "Meminta hak administrator perangkat"
            }

            val sms = perms.any { it == "android.permission.SEND_SMS" || it == "android.permission.READ_SMS" || it == "android.permission.RECEIVE_SMS" }
            if (sms) {
                score += 2
                reasons += "Meminta akses SMS"
            }
            if ("android.permission.REQUEST_INSTALL_PACKAGES" in perms) {
                score += 2
                reasons += "Dapat memasang aplikasi lain"
            }
            if ("android.permission.SYSTEM_ALERT_WINDOW" in perms) {
                score += 1
                reasons += "Dapat menampilkan jendela di atas aplikasi lain"
            }
            if ("android.permission.READ_CALL_LOG" in perms) {
                score += 1
                reasons += "Meminta akses riwayat panggilan"
            }
            if ((app.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                score += 1
                reasons += "Aplikasi dalam mode debug"
            }
            if (sideloaded && (accessibility || sms)) {
                score += 2
                reasons += "Kombinasi berisiko: dipasang manual dan memegang kemampuan sensitif"
            }

            if (score > 0) {
                val level = when {
                    score >= 6 -> RiskLevel.HIGH
                    score >= 3 -> RiskLevel.MEDIUM
                    else -> RiskLevel.LOW
                }
                val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(info.packageName)
                risks += AppRisk(info.packageName, label, score, level, reasons)
            }
        }

        val privateDns = runCatching {
            Settings.Global.getString(context.contentResolver, "private_dns_mode")
        }.getOrNull()

        ScanResult(
            scanned = scanned,
            risks = risks.sortedWith(compareByDescending<AppRisk> { it.score }.thenBy { it.label.lowercase() }),
            privateDnsMode = privateDns,
        )
    }

    private fun installedPackages(pm: PackageManager): List<PackageInfo> {
        val flags = PackageManager.GET_PERMISSIONS
        return if (Build.VERSION.SDK_INT >= 33) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(flags)
        }
    }

    /** Services/receivers are read per app: one big query can exceed the Binder size limit. */
    private fun detailInfo(pm: PackageManager, pkg: String): PackageInfo? {
        val flags = PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS
        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, flags)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun installerOf(pm: PackageManager, pkg: String): String? = try {
        if (Build.VERSION.SDK_INT >= 30) {
            pm.getInstallSourceInfo(pkg).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(pkg)
        }
    } catch (_: Exception) {
        null
    }
}
