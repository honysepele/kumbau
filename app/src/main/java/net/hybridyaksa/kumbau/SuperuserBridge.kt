package net.hybridyaksa.kumbau

/**
 * Host-root access is intentionally disabled in Kumbau.
 *
 * Virtual Root must never invoke the Android host's su binary. This class is
 * retained as a compatibility stub for older callers and always fails closed.
 */
@Deprecated("Host su is intentionally disabled; use the isolated userspace VirtualRootEngine.")
object SuperuserBridge {
    fun requestHostRootAccess(): String =
        "Akses root host dinonaktifkan. Kumbau menggunakan sandbox userspace dan tidak menjalankan su pada HP utama."
}
