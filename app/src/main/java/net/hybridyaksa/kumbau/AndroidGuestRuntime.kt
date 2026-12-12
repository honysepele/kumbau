package net.hybridyaksa.kumbau

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File

/**
 * Conservative QEMU TCG profile for low-memory Android hosts.
 *
 * This only prepares and validates a guest profile. It does not claim that an
 * Android image can boot: a compatible kernel, ramdisk and system image are
 * still required, and the current Kumbau runtime has no verified guest image.
 */
data class AndroidGuestProfile(
    val memoryMiB: Int,
    val vcpus: Int = 1,
    val accelerator: String = "tcg,thread=single",
    val hostRootRequired: Boolean = false
) {
    companion object {
        private const val GIB = 1024L * 1024L * 1024L

        fun forHostRam(totalRamBytes: Long): AndroidGuestProfile {
            val ramGiB = totalRamBytes.toDouble() / GIB.toDouble()
            val memory = when {
                ramGiB <= 3.5 -> 512
                ramGiB <= 5.0 -> 768
                else -> minOf(1536, (ramGiB * 256).toInt())
            }
            return AndroidGuestProfile(memoryMiB = memory)
        }
    }
}

data class AndroidGuestPreflight(
    val profile: AndroidGuestProfile,
    val hostArm64: Boolean,
    val qemuReady: Boolean,
    val guestImagesReady: Boolean,
    val messages: List<String>
) {
    val canAttemptBoot: Boolean
        get() = hostArm64 && qemuReady && guestImagesReady
}

object AndroidGuestRuntime {
    private fun guestDirectory(context: Context) = File(context.filesDir, "android-guest")

    fun preflight(context: Context): AndroidGuestPreflight {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val profile = AndroidGuestProfile.forHostRam(memory.totalMem)
        val arm64 = Build.SUPPORTED_ABIS.any { it.equals("arm64-v8a", ignoreCase = true) }
        val qemu = VirtualEngineRuntime.check(context)
        val guest = guestDirectory(context)
        val required = listOf(
            File(guest, "kernel"),
            File(guest, "ramdisk.img"),
            File(guest, "system.img")
        )
        val imagesReady = required.all { it.isFile && it.length() > 0L }

        val messages = buildList {
            add("Profil TCG: ${profile.memoryMiB} MiB RAM, ${profile.vcpus} vCPU.")
            add("Akselerator: ${profile.accelerator}; KVM tidak digunakan.")
            add(if (arm64) "Host ARM64 terdeteksi." else "Host bukan ARM64; guest Android ARM64 tidak didukung oleh profil ini.")
            add(if (qemu.executable) "Binary QEMU dapat dijalankan." else "QEMU belum siap: ${qemu.output}")
            add(if (imagesReady) "Kernel, ramdisk, dan system image ditemukan." else "Image guest belum lengkap. Letakkan kernel, ramdisk.img, dan system.img di penyimpanan privat Kumbau/android-guest/.")
            if (memory.lowMemory) add("Android host sedang menandai kondisi low-memory; boot guest sebaiknya ditunda.")
            add("Root guest dan Magisk belum tersedia sampai Android guest benar-benar boot dan su -c id diuji di dalam guest.")
        }
        return AndroidGuestPreflight(
            profile = profile,
            hostArm64 = arm64,
            qemuReady = qemu.executable && !memory.lowMemory,
            guestImagesReady = imagesReady,
            messages = messages
        )
    }
}
