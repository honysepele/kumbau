package net.hybridyaksa.kumbau

import android.os.Build
import android.os.Process
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

/**
 * Safe diagnostics and memory workspace for Kumbau-owned instrumentation.
 *
 * This class never opens another process, uses ptrace/process_vm_* or requests
 * elevated privileges. Direct buffers belong to this process and are released
 * when their handles are closed or this lab instance is discarded.
 */
class KernelMemoryLab(
    private val maxBytes: Int = DEFAULT_MAX_BYTES,
    private val maxRegions: Int = DEFAULT_MAX_REGIONS,
) : AutoCloseable {

    data class KernelReport(
        val androidApi: Int,
        val release: String,
        val abiList: List<String>,
        val appUid: Int,
        val appPid: Int,
        val processVmSize: String?,
        val processVmRss: String?,
        val privilegeModel: String = "Android app sandbox (no kernel/root privileges)",
    )

    data class MemoryRegionInfo(
        val handle: String,
        val sizeBytes: Int,
        val ownerPid: Int,
    )

    private val regions = LinkedHashMap<String, ByteBuffer>()
    private var allocatedBytes = 0

    @Synchronized
    fun kernelReport(): KernelReport {
        val status = runCatching { File("/proc/self/status").readLines() }.getOrDefault(emptyList())
        fun value(prefix: String): String? =
            status.firstOrNull { it.startsWith(prefix) }?.substringAfter(':')?.trim()
        val release = runCatching { File("/proc/sys/kernel/osrelease").readText().trim() }
            .getOrDefault(System.getProperty("os.version") ?: "unknown")
        return KernelReport(
            androidApi = Build.VERSION.SDK_INT,
            release = release,
            abiList = Build.SUPPORTED_ABIS.toList(),
            appUid = Process.myUid(),
            appPid = Process.myPid(),
            processVmSize = value("VmSize"),
            processVmRss = value("VmRSS"),
        )
    }

    /** Allocates a bounded direct-memory region owned by this Kumbau process. */
    @Synchronized
    fun allocate(sizeBytes: Int): MemoryRegionInfo {
        check(sizeBytes in 1..maxBytes) { "Ukuran harus 1..$maxBytes byte." }
        check(regions.size < maxRegions) { "Batas jumlah region ($maxRegions) tercapai." }
        check(allocatedBytes.toLong() + sizeBytes <= maxBytes.toLong()) {
            "Batas total memori lab ($maxBytes byte) tercapai."
        }
        val handle = UUID.randomUUID().toString()
        regions[handle] = ByteBuffer.allocateDirect(sizeBytes)
        allocatedBytes += sizeBytes
        return MemoryRegionInfo(handle, sizeBytes, Process.myPid())
    }

    /** Writes bytes only to a region allocated by this instance. */
    @Synchronized
    fun write(handle: String, offset: Int, data: ByteArray) {
        val region = requireRegion(handle)
        require(offset >= 0 && offset.toLong() + data.size <= region.capacity()) {
            "Rentang tulis di luar region."
        }
        val view = region.duplicate()
        view.position(offset)
        view.put(data)
    }

    /** Reads bytes only from a region allocated by this instance. */
    @Synchronized
    fun read(handle: String, offset: Int, length: Int): ByteArray {
        val region = requireRegion(handle)
        require(length >= 0 && offset >= 0 && offset.toLong() + length <= region.capacity()) {
            "Rentang baca di luar region."
        }
        val result = ByteArray(length)
        val view = region.duplicate()
        view.position(offset)
        view.get(result)
        return result
    }

    @Synchronized
    fun listRegions(): List<MemoryRegionInfo> = regions.map { (handle, buffer) ->
        MemoryRegionInfo(handle, buffer.capacity(), Process.myPid())
    }

    @Synchronized
    fun release(handle: String): Boolean {
        val removed = regions.remove(handle) ?: return false
        allocatedBytes -= removed.capacity()
        // Direct buffers are reclaimed by the runtime after references are dropped.
        return true
    }

    @Synchronized
    fun allocatedBytes(): Int = allocatedBytes

    @Synchronized
    override fun close() {
        regions.clear()
        allocatedBytes = 0
    }

    private fun requireRegion(handle: String): ByteBuffer =
        checkNotNull(regions[handle]) { "Handle memori tidak dikenal atau sudah dilepas." }

    companion object {
        const val DEFAULT_MAX_BYTES = 8 * 1024 * 1024
        const val DEFAULT_MAX_REGIONS = 32
    }
}
