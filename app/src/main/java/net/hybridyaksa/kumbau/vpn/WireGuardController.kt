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
 * Non-root WireGuard userspace engine supplied by the official WireGuard Android tunnel library.
 * The imported configuration is kept in memory only; private keys are never written to app logs.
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
            "Konfigurasi belum memiliki [Peer]. Tambahkan peer/server WireGuard."
        }

        backend.setState(tunnel, Tunnel.State.UP, config)
        val logs = mutableListOf("WireGuard engine aktif", "Tunnel berhasil dibuat", "Peer terkonfigurasi: ${config.peers.size}")

        val hasDefaultRoute = config.peers.any { peer ->
            peer.allowedIps.any { it.toString() == "0.0.0.0/0" || it.toString() == "::/0" }
        }
        logs += if (hasDefaultRoute) "Rute default VPN terpasang" else "Mode split-tunnel: hanya rute AllowedIPs yang melewati VPN"

        val connection = (URL("https://connectivitycheck.gstatic.com/generate_204").openConnection() as HttpURLConnection)
        try {
            connection.connectTimeout = 7000
            connection.readTimeout = 7000
            connection.instanceFollowRedirects = false
            val code = connection.responseCode
            logs += if (code == 204 || code in 200..299) {
                "Uji internet berhasil (HTTP $code)"
            } else {
                "Uji internet mendapat HTTP $code; periksa gateway/DNS"
            }
        } catch (error: Exception) {
            logs += "Uji internet gagal: ${error.message ?: "koneksi tidak tersedia"}"
        } finally {
            connection.disconnect()
        }
        logs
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
