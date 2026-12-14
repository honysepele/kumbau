package net.hybridyaksa.kumbau.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "kumbau_prefs")

class PrefsRepository(private val context: Context) {

    private object Keys {
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val BLOCKED_COUNT = longPreferencesKey("blocked_count")
        val ALLOWED_COUNT = longPreferencesKey("allowed_count")
        val LIST_SOURCES = stringSetPreferencesKey("list_sources")
        val MALWARE_SOURCES = stringSetPreferencesKey("malware_sources")
        val DOMAIN_TOTAL = intPreferencesKey("domain_total")
        val MALWARE_DOMAIN_TOTAL = intPreferencesKey("malware_domain_total")
        val MALWARE_BLOCKED_COUNT = longPreferencesKey("malware_blocked_count")
        val MANUAL_BLOCKED = stringSetPreferencesKey("manual_blocked_domains")
    }

    val protectionEnabledFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.PROTECTION_ENABLED] ?: false }

    /** Floating live window over other apps (needs the overlay permission and a running VPN). */
    val overlayEnabledFlow: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.OVERLAY_ENABLED] ?: false }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    val blockedCountFlow: Flow<Long> =
        context.dataStore.data.map { it[Keys.BLOCKED_COUNT] ?: 0L }

    val allowedCountFlow: Flow<Long> =
        context.dataStore.data.map { it[Keys.ALLOWED_COUNT] ?: 0L }

    val domainTotalFlow: Flow<Int> =
        context.dataStore.data.map { it[Keys.DOMAIN_TOTAL] ?: 0 }

    val listSourcesFlow: Flow<Set<String>> =
        context.dataStore.data.map {
            it[Keys.LIST_SOURCES] ?: DEFAULT_SOURCES
        }

    val malwareSourcesFlow: Flow<Set<String>> =
        context.dataStore.data.map {
            it[Keys.MALWARE_SOURCES] ?: DEFAULT_MALWARE_SOURCES
        }

    val malwareDomainTotalFlow: Flow<Int> =
        context.dataStore.data.map { it[Keys.MALWARE_DOMAIN_TOTAL] ?: 0 }

    val malwareBlockedCountFlow: Flow<Long> =
        context.dataStore.data.map { it[Keys.MALWARE_BLOCKED_COUNT] ?: 0L }

    suspend fun setMalwareDomainTotal(total: Int) {
        context.dataStore.edit { it[Keys.MALWARE_DOMAIN_TOTAL] = total }
    }

    suspend fun incrementMalwareBlocked() {
        context.dataStore.edit {
            val cur = it[Keys.MALWARE_BLOCKED_COUNT] ?: 0L
            it[Keys.MALWARE_BLOCKED_COUNT] = cur + 1
        }
    }

    suspend fun addMalwareSource(url: String) {
        context.dataStore.edit {
            val cur = it[Keys.MALWARE_SOURCES] ?: DEFAULT_MALWARE_SOURCES
            it[Keys.MALWARE_SOURCES] = cur + url
        }
    }

    suspend fun removeMalwareSource(url: String) {
        context.dataStore.edit {
            val cur = it[Keys.MALWARE_SOURCES] ?: DEFAULT_MALWARE_SOURCES
            it[Keys.MALWARE_SOURCES] = cur - url
        }
    }

    /** Domains the user tapped "+" on manually — enforced alongside the downloaded lists. */
    val manualBlockedFlow: Flow<Set<String>> =
        context.dataStore.data.map { it[Keys.MANUAL_BLOCKED] ?: emptySet() }

    suspend fun addManualBlock(domain: String) {
        context.dataStore.edit {
            val cur = it[Keys.MANUAL_BLOCKED] ?: emptySet()
            it[Keys.MANUAL_BLOCKED] = cur + domain.lowercase().trim()
        }
    }

    suspend fun removeManualBlock(domain: String) {
        context.dataStore.edit {
            val cur = it[Keys.MANUAL_BLOCKED] ?: emptySet()
            it[Keys.MANUAL_BLOCKED] = cur - domain.lowercase().trim()
        }
    }

    suspend fun protectionEnabled(): Boolean = protectionEnabledFlow.first()

    suspend fun setProtectionEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PROTECTION_ENABLED] = enabled }
    }

    suspend fun incrementBlocked() {
        context.dataStore.edit {
            val cur = it[Keys.BLOCKED_COUNT] ?: 0L
            it[Keys.BLOCKED_COUNT] = cur + 1
        }
    }

    suspend fun incrementAllowed() {
        context.dataStore.edit {
            val cur = it[Keys.ALLOWED_COUNT] ?: 0L
            it[Keys.ALLOWED_COUNT] = cur + 1
        }
    }

    /** One DataStore write for a whole batch of DNS counters (used by the VPN service). */
    suspend fun addCounters(blocked: Long, malware: Long, allowed: Long) {
        if (blocked == 0L && malware == 0L && allowed == 0L) return
        context.dataStore.edit {
            it[Keys.BLOCKED_COUNT] = (it[Keys.BLOCKED_COUNT] ?: 0L) + blocked
            it[Keys.MALWARE_BLOCKED_COUNT] = (it[Keys.MALWARE_BLOCKED_COUNT] ?: 0L) + malware
            it[Keys.ALLOWED_COUNT] = (it[Keys.ALLOWED_COUNT] ?: 0L) + allowed
        }
    }

    suspend fun resetCounters() {
        context.dataStore.edit {
            it[Keys.BLOCKED_COUNT] = 0L
            it[Keys.ALLOWED_COUNT] = 0L
            it[Keys.MALWARE_BLOCKED_COUNT] = 0L
        }
    }

    suspend fun setDomainTotal(total: Int) {
        context.dataStore.edit { it[Keys.DOMAIN_TOTAL] = total }
    }

    suspend fun addListSource(url: String) {
        context.dataStore.edit {
            val cur = it[Keys.LIST_SOURCES] ?: DEFAULT_SOURCES
            it[Keys.LIST_SOURCES] = cur + url
        }
    }

    suspend fun removeListSource(url: String) {
        context.dataStore.edit {
            val cur = it[Keys.LIST_SOURCES] ?: DEFAULT_SOURCES
            it[Keys.LIST_SOURCES] = cur - url
        }
    }

    companion object {
        // StevenBlack-style aggregated hosts list.
        val DEFAULT_SOURCES = setOf(
            "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"
        )

        // HaGeZi Threat Intelligence Feeds (mini): malware, phishing, C2 and scam domains, one
        // domain per line. This replaces the abuse.ch URLhaus hostfile, whose old open download
        // link now answers "Gone" and needs an API key.
        val DEFAULT_MALWARE_SOURCES = setOf(
            "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/tif.mini-onlydomains.txt"
        )
    }
}
