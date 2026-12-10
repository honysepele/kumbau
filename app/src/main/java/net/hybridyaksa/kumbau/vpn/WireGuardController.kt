package net.hybridyaksa.kumbau.vpn

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Non-root WireGuard userspace engine.
 *
 * A WireGuard profile needs a reachable peer that routes traffic to the
 * internet. If the tunnel comes up but cannot pass internet traffic, it is
 * automatically brought down so the phone's normal connection is restored.
 */
class WireGuardController(context: Context) {
    private val backend = GoBackend(context.applicationContext)
    private val tunnel = object : Tunnel {
        override fun getName(): String = "kumbau"
        override fun onStateChange(newState: Tunnel.State) = Unit
    }

    suspend fun connect(configText: String): List<String> = withContext(Dispatchers.IO) {
        require(configText.contains("[Interface]", ignoreCase = true)) {
            "File konfigurasi tidak valid: bagian [Interface] tidak ditemukan."
        }
        val config = Config.parse(BufferedReader(StringReader(configText)))
        require(config.peers.isNotEmpty()) {
            "Konfigurasi belum memiliki [Peer]. Impor profil WireGuard dari peer yang benar."
        }

        backend.setState(tunnel, Tunnel.State.UP, config)

        val logs = mutableListOf(
            "WireGuard engine aktif",
            "Tunnel berhasil dibuat",
            "Peer terkonfigurasi: ${config.peers.size}"
        )
        val hasDefaultRoute = config.peers.any { peer ->
            peer.allowedIps.any { it.toString() == "0.0.0.0/0" || it.toString() == "::/0" }
        }
        logs += if (hasDefaultRoute) {
            "Rute default IPv4/IPv6 terpasang"
        } else {
            "Split-tunnel aktif: hanya AllowedIPs yang melewati VPN; trafik lain memakai koneksi biasa."
        }

        val internetCheck = checkTunnelInternet()
        if (internetCheck == null) {
            // Do not leave Android connected to a dead tunnel. Restore the
            // underlying Wi-Fi/mobile route instead of trapping all apps offline.
            runCatching { backend.setState(tunnel, Tunnel.State.DOWN, null) }
            throw IllegalStateException(
                "Tunnel aktif tetapi internet tidak dapat dijangkau. VPN otomatis diputus agar browsing dan aplikasi kembali memakai jaringan normal. Periksa Endpoint, AllowedIPs, DNS, serta NAT/forwarding pada peer WireGuard."
            )
        }

        logs += "Uji internet melalui tunnel berhasil ($internetCheck)"
        logs
    }

    /**
     * Try independent HTTPS connectivity checks. A single blocked check host
     * must not make a healthy tunnel look offline.
     */
    private fun checkTunnelInternet(): String? {
        val checks = listOf(
            "https://connectivitycheck.gstatic.com/generate_204",
            "https://cp.cloudflare.com/generate_204"
        )
        for (address in checks) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(address).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    instanceFollowRedirects = false
                    useCaches = false
                }
                val code = connection.responseCode
                if (code == 204 || code in 200..299) return "HTTP $code"
            } catch (_: Exception) {
                // Try the next independent connectivity endpoint.
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        if (backend.getState(tunnel) == Tunnel.State.UP) {
            backend.setState(tunnel, Tunnel.State.DOWN, null)
        }
    }

    suspend fun isConnected(): Boolean = withContext(Dispatchers.IO) {
        backend.getState(tunnel) == Tunnel.State.UP
    }
}
