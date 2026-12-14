package net.hybridyaksa.kumbau.vpn

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.Settings
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import net.hybridyaksa.kumbau.KumbauApp
import net.hybridyaksa.kumbau.MainActivity
import net.hybridyaksa.kumbau.R
import net.hybridyaksa.kumbau.data.EventLogManager
import net.hybridyaksa.kumbau.data.HostsListManager
import net.hybridyaksa.kumbau.data.LiveMonitor
import net.hybridyaksa.kumbau.data.LogCategory
import net.hybridyaksa.kumbau.data.PrefsRepository
import net.hybridyaksa.kumbau.overlay.LiveOverlay
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

private typealias Candidate = Pair<InetAddress, Network?>

/**
 * DNS-only VpnService: only DNS lookups are routed through the tunnel
 * (DNS-only routing, no full packet NAT). All other traffic keeps its
 * normal route.
 *
 * Blocked domain -> answered locally with A record 0.0.0.0.
 * Allowed domain  -> forwarded upstream via a protected (non-looping) socket.
 *
 * Speed notes:
 *  - the TUN read loop never blocks on the network: lookups run on a worker pool,
 *  - the upstream resolvers are raced in parallel and the first valid answer wins,
 *  - answers are cached for as long as their own TTL says (10 s .. 5 min, NXDOMAIN 30 s),
 *  - the last working resolver is raced first and timeouts are short,
 *  - allowed lookups never touch the disk (no log file, no per-query DataStore write);
 *    counters are batched and flushed every few seconds.
 *
 * Live view: every lookup is also pushed into the in-memory LiveMonitor, which feeds the Live
 * screen and the floating overlay (shown from this service so it outlives the UI).
 */
class AdBlockVpnService : VpnService() {

    companion object {
        const val ACTION_START = "net.hybridyaksa.kumbau.START"
        const val ACTION_STOP = "net.hybridyaksa.kumbau.STOP"
        const val ACTION_REFRESH = "net.hybridyaksa.kumbau.REFRESH"

        private const val VPN_DNS = "10.111.222.1"
        private const val VPN_ADDRESS = "10.111.222.2"
        private const val VPN_ROUTE_PREFIX = 32
        private val UPSTREAM_DNS = listOf("1.1.1.1", "8.8.8.8")
        private const val NOTIF_ID = 42

        private const val DNS_WORKERS = 16
        private const val RACE_WIDTH = 3
        private const val UDP_TIMEOUT_MS = 1800
        private const val TCP_TIMEOUT_MS = 2500
        private const val TCP_FALLBACK_CANDIDATES = 3
        private const val CACHE_MAX_ENTRIES = 4096
        private const val CACHE_MIN_TTL_S = 10L
        private const val CACHE_MAX_TTL_S = 300L
        private const val CACHE_NEGATIVE_TTL_MS = 30_000L
        private const val CANDIDATE_TTL_MS = 5_000L
        private const val MAX_CANDIDATES = 6
        private const val FLUSH_INTERVAL_MS = 3_000L
    }

    private var tunFd: ParcelFileDescriptor? = null
    @Volatile private var running = false
    private lateinit var hostsManager: HostsListManager
    private lateinit var prefs: PrefsRepository
    private lateinit var eventLog: EventLogManager
    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java) }
    private var workerThread: Thread? = null
    private var notifierJob: Job? = null
    private var overlayJob: Job? = null
    private var overlay: LiveOverlay? = null
    private var startedAt = 0L

    private var dnsExecutor: ExecutorService? = null
    private var raceExecutor: ExecutorService? = null
    private val outputLock = Any()
    private val dnsCache = DnsCache(CACHE_MAX_ENTRIES)

    private val blockedPending = AtomicLong(0)
    private val malwarePending = AtomicLong(0)
    private val allowedPending = AtomicLong(0)

    @Volatile private var lastGood: Candidate? = null
    @Volatile private var candidateCache: Pair<Long, List<Candidate>>? = null

    override fun onCreate() {
        super.onCreate()
        hostsManager = HostsListManager(this)
        prefs = PrefsRepository(this)
        eventLog = EventLogManager(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                return START_NOT_STICKY
            }
            ACTION_REFRESH -> {
                serviceScope.launch {
                    val trackerSources = prefs.listSourcesFlow.first()
                    val malwareSources = prefs.malwareSourcesFlow.first()
                    hostsManager.refresh(trackerSources).onSuccess { prefs.setDomainTotal(it) }
                    hostsManager.refreshMalware(malwareSources).onSuccess { prefs.setMalwareDomainTotal(it) }
                    updateNotification()
                }
            }
            else -> startVpn()
        }
        return START_STICKY
    }

    private fun startVpn() {
        if (running) return
        running = true
        startedAt = System.currentTimeMillis()
        startForeground(NOTIF_ID, buildNotification(0, 0, 0))
        LiveMonitor.reset()

        serviceScope.launch { hostsManager.loadFromCache() }

        // Keep the manual "+"-added block list live for as long as the VPN runs.
        serviceScope.launch {
            prefs.manualBlockedFlow.collect { hostsManager.setManualDomains(it) }
        }

        val builder = Builder()
            .setSession("Kumbau")
            .addAddress(VPN_ADDRESS, VPN_ROUTE_PREFIX)
            .addDnsServer(VPN_DNS)
            // Narrow route: only packets addressed to our own tun DNS endpoint
            // are captured. Everything else keeps the device's normal route.
            .addRoute(VPN_DNS, VPN_ROUTE_PREFIX)
            .setMtu(1500)
            .setBlocking(true)

        // Keep Kumbau list downloads and app traffic outside its own DNS tunnel.
        runCatching { builder.addDisallowedApplication(packageName) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        tunFd = try {
            builder.establish()
        } catch (error: Exception) {
            running = false
            serviceScope.launch { prefs.setProtectionEnabled(false) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            return
        }
        val fd = tunFd ?: run {
            running = false
            serviceScope.launch { prefs.setProtectionEnabled(false) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            return
        }

        dnsCache.clear()
        lastGood = null
        candidateCache = null
        dnsExecutor = Executors.newFixedThreadPool(DNS_WORKERS) { r ->
            Thread(r, "kumbau-dns-worker").apply { isDaemon = true }
        }
        raceExecutor = Executors.newCachedThreadPool { r ->
            Thread(r, "kumbau-dns-race").apply { isDaemon = true }
        }

        workerThread = thread(name = "kumbau-dns-loop", isDaemon = true) {
            runLoop(fd)
        }

        // Live notification + batched counter flush (one DataStore write every few seconds
        // instead of one write per DNS query).
        notifierJob = serviceScope.launch {
            var sinceNotification = 0L
            while (running) {
                flushCounters()
                sinceNotification += FLUSH_INTERVAL_MS
                if (sinceNotification >= 5_000L) {
                    updateNotification()
                    sinceNotification = 0L
                }
                delay(FLUSH_INTERVAL_MS)
            }
        }

        // Floating live window: shown while the VPN runs, the setting is on and the user has
        // granted "display over other apps". Tapping its close button turns the setting off.
        val liveOverlay = LiveOverlay(this)
        overlay = liveOverlay
        overlayJob = serviceScope.launch {
            prefs.overlayEnabledFlow.collect { enabled ->
                withContext(Dispatchers.Main) {
                    if (enabled && Settings.canDrawOverlays(this@AdBlockVpnService)) {
                        liveOverlay.show { serviceScope.launch { prefs.setOverlayEnabled(false) } }
                    } else {
                        liveOverlay.hide()
                    }
                }
            }
        }

        runBlocking { prefs.setProtectionEnabled(true) }
    }

    private suspend fun flushCounters() {
        val blocked = blockedPending.getAndSet(0)
        val malware = malwarePending.getAndSet(0)
        val allowed = allowedPending.getAndSet(0)
        if (blocked != 0L || malware != 0L || allowed != 0L) {
            prefs.addCounters(blocked, malware, allowed)
        }
    }

    private suspend fun updateNotification() {
        val blocked = prefs.blockedCountFlow.first()
        val malware = prefs.malwareBlockedCountFlow.first()
        val allowed = prefs.allowedCountFlow.first()
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIF_ID, buildNotification(blocked, malware, allowed))
    }

    private fun stopVpn() {
        running = false
        notifierJob?.cancel()
        overlayJob?.cancel()
        overlay?.hide()
        overlay = null
        runCatching { tunFd?.close() }
        tunFd = null
        workerThread?.interrupt()
        workerThread = null
        dnsExecutor?.shutdownNow()
        dnsExecutor = null
        raceExecutor?.shutdownNow()
        raceExecutor = null
        serviceScope.launch {
            flushCounters()
            prefs.setProtectionEnabled(false)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        overlayJob?.cancel()
        overlay?.hide()
        overlay = null
        dnsExecutor?.shutdownNow()
        dnsExecutor = null
        raceExecutor?.shutdownNow()
        raceExecutor = null
        runCatching { tunFd?.close() }
        super.onDestroy()
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    private fun writePacket(output: FileOutputStream, data: ByteArray) {
        synchronized(outputLock) { runCatching { output.write(data) } }
    }

    private fun runLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(32767)

        while (running) {
            val length = try {
                input.read(buffer)
            } catch (e: Exception) {
                if (running) continue else break
            }
            if (length <= 0) continue

            val packet = buffer.copyOf(length)
            val query = DnsPacketParser.parseIpv4Udp(packet) ?: continue

            val domain = DnsPacketParser.extractQueryName(query.dnsPayload) ?: continue
            val isMalware = hostsManager.isMalware(domain)
            val isTrackerAd = !isMalware && (hostsManager.isBlocked(domain) || hostsManager.isManual(domain))

            when {
                isMalware -> {
                    malwarePending.incrementAndGet()
                    LiveMonitor.record(domain, LogCategory.MALWARE)
                    serviceScope.launch { eventLog.append(domain, LogCategory.MALWARE) }
                    writePacket(output, DnsPacketParser.buildBlockedResponse(query))
                }
                isTrackerAd -> {
                    blockedPending.incrementAndGet()
                    LiveMonitor.record(domain, LogCategory.TRACKER)
                    serviceScope.launch { eventLog.append(domain, LogCategory.TRACKER) }
                    writePacket(output, DnsPacketParser.buildBlockedResponse(query))
                }
                else -> {
                    allowedPending.incrementAndGet()
                    LiveMonitor.record(domain, LogCategory.ALLOWED)
                    // In-memory only: nothing is written to disk for allowed lookups.
                    eventLog.rememberAllowed(domain)
                    val executor = dnsExecutor ?: continue
                    try {
                        executor.execute { handleAllowed(query, output) }
                    } catch (_: RejectedExecutionException) {
                        // Service is shutting down.
                    }
                }
            }
        }
    }

    /** Runs on a worker thread so a slow upstream never stalls the TUN read loop. */
    private fun handleAllowed(query: DnsPacketParser.ParsedQuery, output: FileOutputStream) {
        val payload = query.dnsPayload
        dnsCache.get(payload)?.let {
            writePacket(output, DnsPacketParser.wrapResponse(query, it))
            return
        }
        val answer = forwardUpstream(payload)
        if (answer != null) {
            dnsCache.put(payload, answer)
            writePacket(output, DnsPacketParser.wrapResponse(query, answer))
        } else {
            // Never silently black-hole a DNS request: SERVFAIL lets clients retry/fall back.
            writePacket(output, DnsPacketParser.buildServFailResponse(query))
        }
    }

    /**
     * Forward DNS over the physical Wi-Fi/mobile network, not through this VPN's virtual DNS
     * route. Up to RACE_WIDTH resolvers are asked at the same time (the last working one first);
     * the first valid answer wins. Only if every UDP attempt fails do we fall back to TCP/53.
     */
    private fun forwardUpstream(payload: ByteArray): ByteArray? {
        val all = candidates()
        val preferred = lastGood
        val ordered = if (preferred != null && all.contains(preferred)) {
            listOf(preferred) + all.filter { it != preferred }
        } else {
            all
        }

        raceUdp(payload, ordered.take(RACE_WIDTH))?.let { (winner, answer) ->
            lastGood = winner
            return answer
        }

        // UDP/53 can be filtered by some mobile carriers and Wi-Fi networks: retry over TCP/53.
        for (candidate in ordered.take(TCP_FALLBACK_CANDIDATES)) {
            queryTcp(payload, candidate.first, candidate.second)?.let {
                lastGood = candidate
                return it
            }
        }
        lastGood = null
        return null
    }

    private fun raceUdp(payload: ByteArray, racers: List<Candidate>): Pair<Candidate, ByteArray>? {
        if (racers.isEmpty()) return null
        val executor = raceExecutor ?: return null
        val completion = ExecutorCompletionService<Pair<Candidate, ByteArray>?>(executor)
        val futures = try {
            racers.map { candidate ->
                completion.submit(Callable<Pair<Candidate, ByteArray>?> {
                    queryUdp(payload, candidate.first, candidate.second, UDP_TIMEOUT_MS)?.let { candidate to it }
                })
            }
        } catch (_: RejectedExecutionException) {
            return null
        }
        try {
            repeat(racers.size) {
                val done = completion.poll(UDP_TIMEOUT_MS + 500L, TimeUnit.MILLISECONDS) ?: return null
                val result = try { done.get() } catch (_: Exception) { null }
                if (result != null) return result
            }
            return null
        } finally {
            futures.forEach { it.cancel(true) }
        }
    }

    private fun candidates(): List<Candidate> {
        val now = System.currentTimeMillis()
        candidateCache?.let { (at, list) -> if (now - at < CANDIDATE_TTL_MS) return list }

        val result = mutableListOf<Candidate>()
        val publicResolvers = UPSTREAM_DNS.mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }

        // 1) Protected sockets on Android's current default physical network.
        for (address in publicResolvers) result += address to null

        // 2) DNS servers and public resolvers bound to each physical network.
        val physicalNetworks = runCatching {
            connectivity.allNetworks.mapNotNull { network ->
                val caps = connectivity.getNetworkCapabilities(network) ?: return@mapNotNull null
                val isPhysical = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                if (!isPhysical || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return@mapNotNull null
                }
                network
            }
        }.getOrDefault(emptyList())

        for (network in physicalNetworks) {
            val servers = runCatching {
                connectivity.getLinkProperties(network)?.dnsServers.orEmpty()
            }.getOrDefault(emptyList())
            // The network's own DNS servers (usually the fastest, closest ones) come first.
            for (server in servers) result += server to network
            for (address in publicResolvers) result += address to network
        }

        val list = result.distinctBy { it.first.hostAddress to it.second }.take(MAX_CANDIDATES)
        candidateCache = now to list
        return list
    }

    private fun queryUdp(
        payload: ByteArray,
        upstream: InetAddress,
        network: Network?,
        timeoutMs: Int,
    ): ByteArray? {
        return try {
            // Start unbound: Network.bindSocket() must select the physical network
            // before the socket is bound or connected.
            DatagramSocket(null).use { socket ->
                if (!protect(socket)) return@use null
                if (network != null) network.bindSocket(socket)
                socket.bind(InetSocketAddress(0))
                socket.soTimeout = timeoutMs
                socket.send(DatagramPacket(payload, payload.size, upstream, 53))
                val responseBuffer = ByteArray(4096)
                val responsePacket = DatagramPacket(responseBuffer, responseBuffer.size)
                socket.receive(responsePacket)
                val fromUpstream = responsePacket.port == 53 &&
                    responsePacket.address.hostAddress.equals(upstream.hostAddress, ignoreCase = true)
                val idMatches = responsePacket.length >= 12 &&
                    payload.size >= 2 &&
                    responseBuffer[0] == payload[0] && responseBuffer[1] == payload[1]
                if (fromUpstream && idMatches) responseBuffer.copyOf(responsePacket.length) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** TCP fallback for networks that drop UDP DNS. */
    private fun queryTcp(dnsQuery: ByteArray, upstream: InetAddress, network: Network?): ByteArray? {
        if (dnsQuery.isEmpty() || dnsQuery.size > 65535) return null
        return try {
            java.net.Socket().use { socket ->
                if (!protect(socket)) return@use null
                if (network != null) network.bindSocket(socket)
                socket.connect(InetSocketAddress(upstream, 53), TCP_TIMEOUT_MS)
                socket.soTimeout = TCP_TIMEOUT_MS

                val out = java.io.DataOutputStream(socket.getOutputStream())
                out.writeShort(dnsQuery.size)
                out.write(dnsQuery)
                out.flush()

                val input = java.io.DataInputStream(socket.getInputStream())
                val responseLength = input.readUnsignedShort()
                if (responseLength < 12) return@use null
                val response = ByteArray(responseLength)
                input.readFully(response)
                response
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Tiny LRU cache of upstream answers. The key ignores the 2-byte transaction id and the
     * cached answer gets the asking client's id patched in on a hit. Entries live as long as the
     * shortest TTL in the answer (clamped to 10 s .. 5 min); NXDOMAIN is cached for 30 s.
     */
    private class DnsCache(private val maxEntries: Int) {
        private class Entry(val response: ByteArray, val expiresAt: Long)

        private val map = object : LinkedHashMap<String, Entry>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
                size > maxEntries
        }

        private fun keyOf(payload: ByteArray): String? =
            if (payload.size < 12) null else String(payload, 2, payload.size - 2, Charsets.ISO_8859_1)

        fun get(payload: ByteArray): ByteArray? {
            val key = keyOf(payload) ?: return null
            val entry = synchronized(map) {
                val found = map[key] ?: return null
                if (found.expiresAt < System.currentTimeMillis()) {
                    map.remove(key)
                    return null
                }
                found
            }
            val copy = entry.response.copyOf()
            copy[0] = payload[0]
            copy[1] = payload[1]
            return copy
        }

        fun put(payload: ByteArray, response: ByteArray) {
            val key = keyOf(payload) ?: return
            if (response.size < 12) return
            val truncated = (response[2].toInt() and 0x02) != 0
            if (truncated) return
            val rcode = response[3].toInt() and 0x0F
            val answers = u16(response, 6)
            val ttlMs = when {
                rcode == 0 && answers > 0 -> {
                    val ttl = minAnswerTtlSeconds(response)
                    (if (ttl < 0) CACHE_MIN_TTL_S * 3 else ttl.coerceIn(CACHE_MIN_TTL_S, CACHE_MAX_TTL_S)) * 1000L
                }
                rcode == 3 -> CACHE_NEGATIVE_TTL_MS
                else -> return
            }
            synchronized(map) { map[key] = Entry(response, System.currentTimeMillis() + ttlMs) }
        }

        fun clear() {
            synchronized(map) { map.clear() }
        }
    }

    private fun buildNotification(blocked: Long, malware: Long, allowed: Long): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val logsIntent = PendingIntent.getActivity(
            this, 2,
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_LOGS)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, AdBlockVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val refreshIntent = PendingIntent.getService(
            this, 1,
            Intent(this, AdBlockVpnService::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Small icon only (the logo's monochrome silhouette). No colored large icon.
        return NotificationCompat.Builder(this, KumbauApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setColor(0xFF4ADEC0.toInt())
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_summary_fmt, blocked, malware, allowed))
            .setSubText(getString(R.string.status_protected))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(getString(R.string.notif_big_fmt, blocked, malware, allowed))
            )
            .setWhen(startedAt)          // chronometer = how long protection has been running
            .setUsesChronometer(true)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // full content on the lock screen
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .addAction(0, getString(R.string.notif_action_logs), logsIntent)
            .addAction(0, getString(R.string.btn_update_lists), refreshIntent)
            .build()
    }
}

private fun u16(b: ByteArray, i: Int): Int =
    ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

/** Index just after a (possibly compressed) DNS name that starts at [start], or -1 if malformed. */
private fun skipDnsName(b: ByteArray, start: Int): Int {
    var i = start
    while (i < b.size) {
        val len = b[i].toInt() and 0xFF
        if (len == 0) return i + 1
        if ((len and 0xC0) == 0xC0) return if (i + 2 <= b.size) i + 2 else -1
        i += len + 1
    }
    return -1
}

/** Smallest TTL (seconds) among the answer records of a DNS response, or -1 if it cannot be read. */
private fun minAnswerTtlSeconds(r: ByteArray): Long {
    if (r.size < 12) return -1
    val questions = u16(r, 4)
    val answers = u16(r, 6)
    var i = 12
    repeat(questions) {
        i = skipDnsName(r, i)
        if (i < 0) return -1
        i += 4
    }
    var min = Long.MAX_VALUE
    repeat(answers) {
        i = skipDnsName(r, i)
        if (i < 0 || i + 10 > r.size) return -1
        val ttl = ((r[i + 4].toLong() and 0xFF) shl 24) or
            ((r[i + 5].toLong() and 0xFF) shl 16) or
            ((r[i + 6].toLong() and 0xFF) shl 8) or
            (r[i + 7].toLong() and 0xFF)
        if (ttl < min) min = ttl
        i += 10 + u16(r, i + 8)
    }
    return if (min == Long.MAX_VALUE) -1 else min
}
