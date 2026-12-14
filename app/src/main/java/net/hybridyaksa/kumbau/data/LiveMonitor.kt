package net.hybridyaksa.kumbau.data

import java.util.concurrent.atomic.AtomicLong

/**
 * In-process live feed of DNS activity (newest first). Written by the VPN service, read by the
 * Live screen and the floating overlay. Memory only: nothing here ever touches the disk.
 */
object LiveMonitor {
    data class Event(val timeMs: Long, val domain: String, val category: LogCategory)

    private const val MAX_EVENTS = 400
    private const val BUCKETS = 16

    private val lock = Any()
    private val events = ArrayDeque<Event>()
    private val secStamp = LongArray(BUCKETS)
    private val secCount = IntArray(BUCKETS)

    private val blocked = AtomicLong(0)
    private val malware = AtomicLong(0)
    private val allowed = AtomicLong(0)

    /** Start a fresh session (called when the VPN starts). */
    fun reset() {
        synchronized(lock) {
            events.clear()
            secStamp.fill(0L)
            secCount.fill(0)
        }
        blocked.set(0)
        malware.set(0)
        allowed.set(0)
    }

    fun record(domain: String, category: LogCategory) {
        val now = System.currentTimeMillis()
        when (category) {
            LogCategory.TRACKER -> blocked.incrementAndGet()
            LogCategory.MALWARE -> malware.incrementAndGet()
            LogCategory.ALLOWED -> allowed.incrementAndGet()
        }
        synchronized(lock) {
            events.addFirst(Event(now, domain, category))
            while (events.size > MAX_EVENTS) events.removeLast()
            val sec = now / 1000
            val i = (sec % BUCKETS).toInt()
            if (secStamp[i] != sec) {
                secStamp[i] = sec
                secCount[i] = 0
            }
            secCount[i]++
        }
    }

    fun snapshot(limit: Int = MAX_EVENTS, filter: LogCategory? = null): List<Event> =
        synchronized(lock) {
            val source: List<Event> = if (filter == null) events else events.filter { it.category == filter }
            source.take(limit)
        }

    /** Blocked trackers, malware, allowed: since the VPN was started. */
    fun totals(): Triple<Long, Long, Long> = Triple(blocked.get(), malware.get(), allowed.get())

    /** Average queries per second over the last 5 full seconds. */
    fun queriesPerSecond(): Float {
        val nowSec = System.currentTimeMillis() / 1000
        var sum = 0
        synchronized(lock) {
            for (k in 1..5) {
                val s = nowSec - k
                val i = (s % BUCKETS).toInt()
                if (secStamp[i] == s) sum += secCount[i]
            }
        }
        return sum / 5f
    }

    fun clearEvents() {
        synchronized(lock) { events.clear() }
    }
}
