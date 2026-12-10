package net.hybridyaksa.kumbau.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Fetches hosts-format blocklists (same convention StevenBlack-style lists use:
 * "0.0.0.0 domain.tld" or "127.0.0.1 domain.tld" per line) and keeps a
 * normalized, lowercase domain set in memory for the VPN service to query.
 */
class HostsListManager(private val context: Context) {

    private val blockedDomains = ConcurrentHashMap.newKeySet<String>()
    private val malwareDomains = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var manualDomains: Set<String> = emptySet()
    private val cacheFile: File get() = File(context.filesDir, "merged_hosts.cache")
    private val malwareCacheFile: File get() = File(context.filesDir, "merged_malware.cache")

    fun isBlocked(domain: String): Boolean = matches(domain, blockedDomains)

    fun isMalware(domain: String): Boolean = matches(domain, malwareDomains)

    fun isManual(domain: String): Boolean = matches(domain, manualDomains)

    /** Called whenever the user's manual block list changes, so the VPN loop sees it immediately. */
    fun setManualDomains(domains: Set<String>) {
        manualDomains = domains
    }

    private fun matches(domain: String, set: Set<String>): Boolean {
        val d = domain.lowercase().trimEnd('.')
        if (set.contains(d)) return true
        // Walk parent labels: ads.sub.tracker.com -> sub.tracker.com -> tracker.com
        var idx = d.indexOf('.')
        while (idx != -1) {
            val parent = d.substring(idx + 1)
            if (set.contains(parent)) return true
            idx = d.indexOf('.', idx + 1)
        }
        return false
    }

    fun domainCount(): Int = blockedDomains.size
    fun malwareDomainCount(): Int = malwareDomains.size

    suspend fun loadFromCache() = withContext(Dispatchers.IO) {
        runCatching {
            if (cacheFile.exists()) {
                cacheFile.bufferedReader().useLines { it.forEach { l -> blockedDomains.add(l) } }
            }
        }
        runCatching {
            if (malwareCacheFile.exists()) {
                malwareCacheFile.bufferedReader().useLines { it.forEach { l -> malwareDomains.add(l) } }
            }
        }
    }

    /** Downloads every tracker/ad source, merges, dedupes, writes cache. Returns final domain count. */
    suspend fun refresh(sources: Set<String>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val merged = sortedSetOf<String>()
            for (url in sources) merged.addAll(downloadAndParse(url))
            blockedDomains.clear()
            blockedDomains.addAll(merged)
            cacheFile.bufferedWriter().use { w -> merged.forEach { w.write(it); w.newLine() } }
            merged.size
        }
    }

    /** Downloads every malware/phishing threat source. Returns final domain count. */
    suspend fun refreshMalware(sources: Set<String>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val merged = sortedSetOf<String>()
            for (url in sources) merged.addAll(downloadAndParse(url))
            malwareDomains.clear()
            malwareDomains.addAll(merged)
            malwareCacheFile.bufferedWriter().use { w -> merged.forEach { w.write(it); w.newLine() } }
            merged.size
        }
    }

    private fun downloadAndParse(urlStr: String): Set<String> {
        val result = sortedSetOf<String>()
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Kumbau/1.0 (+hybrid-yaksa-network)")
        }
        try {
            conn.connect()
            if (conn.responseCode !in 200..299) return result
            BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                reader.forEachLine { rawLine ->
                    val line = rawLine.substringBefore('#').trim()
                    if (line.isEmpty()) return@forEachLine
                    val parts = line.split(Regex("\\s+"))
                    if (parts.size < 2) return@forEachLine
                    val ip = parts[0]
                    if (ip != "0.0.0.0" && ip != "127.0.0.1" && ip != "::1") return@forEachLine
                    for (i in 1 until parts.size) {
                        val host = parts[i].lowercase().trimEnd('.')
                        if (host.isNotEmpty() && host != "localhost" && host.contains('.')) {
                            result.add(host)
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        return result
    }
}
