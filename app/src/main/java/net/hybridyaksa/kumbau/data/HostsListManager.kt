package net.hybridyaksa.kumbau.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Turns whatever the user typed into a downloadable URL without rejecting it:
 * trims spaces and adds https:// when no scheme was given.
 */
fun normalizeSourceUrl(raw: String): String {
    val url = raw.trim()
    return if (url.contains("://")) url else "https://$url"
}

/**
 * Fetches hosts-format blocklists (same convention StevenBlack-style lists use:
 * "0.0.0.0 domain.tld" or "127.0.0.1 domain.tld" per line, plus plain one-domain-per-line
 * lists) and keeps a normalized, lowercase domain set in memory for the VPN service to query.
 *
 * Sets are swapped atomically after a refresh and are HashSets, so lookups stay O(1).
 */
class HostsListManager(private val context: Context) {

    @Volatile private var blockedDomains: Set<String> = emptySet()
    @Volatile private var malwareDomains: Set<String> = emptySet()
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
        if (set.isEmpty()) return false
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
                val loaded = HashSet<String>()
                cacheFile.bufferedReader().useLines { it.forEach { l -> if (l.isNotBlank()) loaded.add(l) } }
                blockedDomains = loaded
            }
        }
        runCatching {
            if (malwareCacheFile.exists()) {
                val loaded = HashSet<String>()
                malwareCacheFile.bufferedReader().useLines { it.forEach { l -> if (l.isNotBlank()) loaded.add(l) } }
                malwareDomains = loaded
            }
        }
    }

    /** Downloads every tracker/ad source, merges, dedupes, writes cache. Returns final domain count. */
    suspend fun refresh(sources: Set<String>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val merged = mergeSources(sources)
            blockedDomains = HashSet(merged)
            cacheFile.bufferedWriter().use { w -> merged.forEach { w.write(it); w.newLine() } }
            merged.size
        }
    }

    /** Downloads every malware/phishing threat source. Returns final domain count. */
    suspend fun refreshMalware(sources: Set<String>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val merged = mergeSources(sources)
            malwareDomains = HashSet(merged)
            malwareCacheFile.bufferedWriter().use { w -> merged.forEach { w.write(it); w.newLine() } }
            merged.size
        }
    }

    /**
     * One broken or unreachable link no longer breaks the others: every source is fetched on its
     * own. If every non-empty source failed (e.g. offline) the previous list is kept untouched.
     */
    private fun mergeSources(sources: Set<String>): Set<String> {
        val merged = sortedSetOf<String>()
        var attempted = 0
        var failed = 0
        for (raw in sources) {
            if (raw.isBlank()) continue
            attempted++
            runCatching { merged.addAll(downloadAndParse(normalizeSourceUrl(raw))) }
                .onFailure { failed++ }
        }
        if (attempted > 0 && failed == attempted) {
            throw IOException("Semua sumber daftar gagal diunduh")
        }
        return merged
    }

    private fun downloadAndParse(urlStr: String): Set<String> {
        val result = sortedSetOf<String>()
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Kumbau/1.0 (+hybrid-yaksa-network)")
        }
        try {
            conn.connect()
            if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
            BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                reader.forEachLine { rawLine ->
                    val line = rawLine.substringBefore('#').trim()
                    if (line.isEmpty()) return@forEachLine
                    val parts = line.split(WHITESPACE)
                    if (parts.size == 1) {
                        // Plain "one domain per line" lists.
                        val host = parts[0].lowercase().trimEnd('.')
                        if (BARE_DOMAIN.matches(host)) result.add(host)
                        return@forEachLine
                    }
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

    private companion object {
        val WHITESPACE = Regex("\\s+")
        val BARE_DOMAIN = Regex("^[a-z0-9_-]+(\\.[a-z0-9_-]+)+$")
    }
}
