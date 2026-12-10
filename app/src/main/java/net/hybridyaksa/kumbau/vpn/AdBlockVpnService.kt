package net.hybridyaksa.kumbau.vpn

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.VpnService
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

        private const val VPN_ADDRESS = "10.111.222.1"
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
    private var workerThread: Thread? = null
    private var notifierJob: Job? = null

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
        startForeground(NOTIF_ID, buildNotification(0, 0))

        serviceScope.launch { hostsManager.loadFromCache() }

        // Keep the manual "+"-added block list live for as long as the VPN runs.
        serviceScope.launch {
            prefs.manualBlockedFlow.collect { hostsManager.setManualDomains(it) }
        }

        val builder = Builder()
            .setSession("Kumbau")
            .addAddress(VPN_ADDRESS, VPN_ROUTE_PREFIX)
            .addDnsServer(VPN_ADDRESS)
            // Narrow route: only packets addressed to our own tun DNS endpoint
            // are captured. Everything else keeps the device's normal route.
            .addRoute(VPN_ADDRESS, VPN_ROUTE_PREFIX)
            .setMtu(1500)
            .setBlocking(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        tunFd = builder.establish()
        val fd = tunFd ?: run {
            running = false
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
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIF_ID, buildNotification(blocked, malware))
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

    /** Forwards the raw DNS payload to a real resolver via a protected socket, writes the answer back into the tun. */
    private fun resolveUpstream(query: DnsPacketParser.ParsedQuery, output: FileOutputStream) {
        try {
            val socket = DatagramSocket()
            protect(socket)
            socket.soTimeout = 4000

            val upstream = InetAddress.getByName(UPSTREAM_DNS.first())
            val outPacket = DatagramPacket(query.dnsPayload, query.dnsPayload.size, upstream, 53)
            socket.send(outPacket)

            val respBuf = ByteArray(1024)
            val inPacket = DatagramPacket(respBuf, respBuf.size)
            socket.receive(inPacket)
            socket.close()

            val answerDns = inPacket.data.copyOf(inPacket.length)
            val fullResponse = DnsPacketParser.wrapResponse(query, answerDns)
            output.write(fullResponse)
        } catch (e: Exception) {
            // Timeout / unreachable upstream: drop silently, client will retry/fallback.
        }
    }

    private fun buildNotification(blocked: Long, malware: Long): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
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
        val largeIcon = runCatching {
            BitmapFactory.decodeResource(resources, R.drawable.ic_notification_logo)
        }.getOrNull()

        val contentText = if (blocked > 0 || malware > 0) {
            "$blocked diblokir · $malware ancaman dihentikan"
        } else {
            getString(R.string.notif_text)
        }

        return NotificationCompat.Builder(this, KumbauApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_small) // the logo's own silhouette, not a generic shield glyph
            .setLargeIcon(largeIcon)                         // full-color logo shown in the expanded notification
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // show full content on the lock screen
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .addAction(0, getString(R.string.btn_update_lists), refreshIntent)
            .build()
    }
}
