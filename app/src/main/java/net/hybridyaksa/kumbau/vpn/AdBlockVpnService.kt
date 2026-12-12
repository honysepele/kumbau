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
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.hybridyaksa.kumbau.KumbauApp
import net.hybridyaksa.kumbau.MainActivity
import net.hybridyaksa.kumbau.R
import net.hybridyaksa.kumbau.data.EventLogManager
import net.hybridyaksa.kumbau.data.HostsListManager
import net.hybridyaksa.kumbau.data.LogCategory
import net.hybridyaksa.kumbau.data.PrefsRepository
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramSocket
import java.net.DatagramPacket
import java.net.InetAddress
import kotlin.concurrent.thread

/**
 * DNS-only VpnService: only DNS lookups are routed through the tunnel
 * (DNS-only routing, no full packet NAT). All other traffic keeps its
 * normal route.
 *
 * Blocked domain -> answered locally with A record 0.0.0.0.
 * Allowed domain  -> forwarded upstream via a protected (non-looping) socket.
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
    }

    private var tunFd: ParcelFileDescriptor? = null
    private var running = false
    private lateinit var hostsManager: HostsListManager
    private lateinit var prefs: PrefsRepository
    private lateinit var eventLog: EventLogManager
    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java) }
    private var workerThread: Thread? = null
    private var notifierJob: Job? = null
    private var startedAt = 0L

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

        workerThread = thread(name = "kumbau-dns-loop", isDaemon = true) {
            runLoop(fd)
        }

        // Live notification: refresh the blocked/threat counters every few seconds
        // instead of only at startup, so the lock-screen card stays current.
        notifierJob = serviceScope.launch {
            while (running) {
                updateNotification()
                delay(5000)
            }
        }

        runBlocking { prefs.setProtectionEnabled(true) }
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
        runCatching { tunFd?.close() }
        tunFd = null
        workerThread?.interrupt()
        workerThread = null
        serviceScope.launch { prefs.setProtectionEnabled(false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        runCatching { tunFd?.close() }
        super.onDestroy()
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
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
                    serviceScope.launch {
                        prefs.incrementMalwareBlocked()
                        eventLog.append(domain, LogCategory.MALWARE)
                    }
                    output.write(DnsPacketParser.buildBlockedResponse(query))
                }
                isTrackerAd -> {
                    serviceScope.launch {
                        prefs.incrementBlocked()
                        eventLog.append(domain, LogCategory.TRACKER)
                    }
                    output.write(DnsPacketParser.buildBlockedResponse(query))
                }
                else -> {
                    serviceScope.launch {
                        prefs.incrementAllowed()
                        eventLog.append(domain, LogCategory.ALLOWED)
                    }
                    resolveUpstream(query, output)
                }
            }
        }
    }

    /**
     * Forward DNS over the physical Wi-Fi/mobile network, not through this
     * VPN's virtual DNS route. Android may report the VPN as activeNetwork,
     * so discover underlying internet-capable transports explicitly.
     */
    private fun resolveUpstream(query: DnsPacketParser.ParsedQuery, output: FileOutputStream) {
        val candidates = mutableListOf<Pair<InetAddress, Network?>>()

        // First try protected sockets on Android's current default physical network.
        // This is the most reliable path when Android changes Wi-Fi/mobile networks
        // while the VPN is active. protect() keeps these sockets outside the TUN.
        for (address in UPSTREAM_DNS) {
            runCatching { InetAddress.getByName(address) }.getOrNull()?.let {
                candidates += it to null
            }
        }

        // Then try DNS servers and public resolvers bound to each physical network.
        // Some Android/OEM builds report stale or non-usable Network objects while
        // a VPN is active, so these are fallbacks rather than the only path.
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
            for (server in servers) candidates += server to network
            for (address in UPSTREAM_DNS) {
                runCatching { InetAddress.getByName(address) }.getOrNull()?.let {
                    candidates += it to network
                }
            }
        }

        for ((upstream, network) in candidates.distinctBy { it.first.hostAddress to it.second }) {
            try {
                // Start unbound: Network.bindSocket() must select the physical
                // network before the socket is bound or connected. DatagramSocket()
                // binds immediately and can make this fallback fail on Android.
                DatagramSocket(null).use { socket ->
                    if (!protect(socket)) {
                        throw IllegalStateException("Unable to protect DNS socket from VPN routing")
                    }
                    if (network != null) network.bindSocket(socket)
                    socket.bind(java.net.InetSocketAddress(0))
                    socket.soTimeout = 4000
                    socket.send(DatagramPacket(query.dnsPayload, query.dnsPayload.size, upstream, 53))
                    val responseBuffer = ByteArray(4096)
                    val responsePacket = DatagramPacket(responseBuffer, responseBuffer.size)
                    socket.receive(responsePacket)
                    if (responsePacket.port == 53 &&
                        responsePacket.address.hostAddress.equals(upstream.hostAddress, ignoreCase = true)
                    ) {
                        output.write(
                            DnsPacketParser.wrapResponse(
                                query,
                                responsePacket.data.copyOf(responsePacket.length)
                            )
                        )
                        return
                    }
                }
            } catch (_: Exception) {
                // UDP/53 can be filtered by some mobile carriers and Wi-Fi networks.
                // Retry the same resolver over TCP/53 before moving to the next one.
            }

            val tcpAnswer = resolveDnsTcp(query.dnsPayload, upstream, network)
            if (tcpAnswer != null) {
                runCatching {
                    output.write(DnsPacketParser.wrapResponse(query, tcpAnswer))
                }.onSuccess { return }
            }
        }

        // Never silently black-hole a DNS request: return SERVFAIL so clients
        // can retry/fall back instead of waiting for a timeout.
        runCatching { output.write(DnsPacketParser.buildServFailResponse(query)) }
    }

    /**
     * TCP fallback for networks that drop UDP DNS. The socket is protected from
     * this VPN and optionally bound to the selected physical Wi-Fi/mobile network.
     */
    private fun resolveDnsTcp(
        dnsQuery: ByteArray,
        upstream: InetAddress,
        network: Network?
    ): ByteArray? {
        if (dnsQuery.isEmpty() || dnsQuery.size > 65535) return null
        return try {
            java.net.Socket().use { socket ->
                if (!protect(socket)) return null
                if (network != null) network.bindSocket(socket)
                socket.connect(java.net.InetSocketAddress(upstream, 53), 4000)
                socket.soTimeout = 4000

                val output = java.io.DataOutputStream(socket.getOutputStream())
                output.writeShort(dnsQuery.size)
                output.write(dnsQuery)
                output.flush()

                val input = java.io.DataInputStream(socket.getInputStream())
                val responseLength = input.readUnsignedShort()
                if (responseLength < 12) return null
                val response = ByteArray(responseLength)
                input.readFully(response)
                response
            }
        } catch (_: Exception) {
            null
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
