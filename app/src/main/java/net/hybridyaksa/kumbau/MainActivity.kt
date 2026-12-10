package net.hybridyaksa.kumbau

import android.content.Intent
import android.net.VpnService
import android.util.Base64
import org.json.JSONObject
import java.net.Socket
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.hybridyaksa.kumbau.data.EventLogManager
import net.hybridyaksa.kumbau.data.HostsListManager
import net.hybridyaksa.kumbau.data.LogCategory
import net.hybridyaksa.kumbau.data.LogEntry
import net.hybridyaksa.kumbau.data.PrefsRepository
import net.hybridyaksa.kumbau.ui.*
import net.hybridyaksa.kumbau.vpn.AdBlockVpnService
import net.hybridyaksa.kumbau.vpn.WireGuardController

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PrefsRepository
    private lateinit var hostsManager: HostsListManager
    private lateinit var eventLog: EventLogManager
    private lateinit var wireGuardController: WireGuardController
    private var wireGuardConfig by mutableStateOf<String?>(null)
    private var wireGuardConnected by mutableStateOf(false)
    private var wireGuardBusy by mutableStateOf(false)
    private var wireGuardLogs by mutableStateOf(listOf("Impor file konfigurasi WireGuard (.conf) untuk memulai."))
    private var pendingWireGuardConfig: String? = null
    private var yaksaProfile by mutableStateOf<YaksaProxyProfile?>(null)
    private var yaksaLogs by mutableStateOf(listOf("Impor profil .cof dari Hybrid Yaksa Network."))
    private var yaksaBusy by mutableStateOf(false)
    private data class YaksaProxyProfile(val host: String, val port: Int, val username: String, val password: String)
    private var updating by mutableStateOf(false)
    private var requestedTab by mutableStateOf<String?>(null)

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> if (result.resultCode == RESULT_OK) startVpnService() }

    private val wireGuardPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> if (result.resultCode == RESULT_OK) connectWireGuardNow() }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* no-op: cosmetic permission only */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsRepository(this)
        hostsManager = HostsListManager(this)
        eventLog = EventLogManager(this)
        wireGuardController = WireGuardController(this)
        requestedTab = intent?.getStringExtra(EXTRA_TAB)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val yaksaConfigPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    lifecycleScope.launch(Dispatchers.IO) {
                        val imported = runCatching {
                            val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                ?: error("File tidak dapat dibaca")
                            val root = JSONObject(raw)
                            require(root.optString("format") == "HYBRID_YAKSA_CLIENT") { "Format bukan profil Hybrid Yaksa (.cof)" }
                            val connection = root.getJSONObject("connection")
                            require(connection.optString("type") == "http_proxy") { "Tipe koneksi tidak didukung" }
                            YaksaProxyProfile(connection.getString("host"), connection.getInt("port"),
                                connection.getString("username"), connection.getString("password"))
                        }
                        withContext(Dispatchers.Main) {
                            imported.onSuccess {
                                yaksaProfile = it
                                yaksaLogs = listOf("Profil Yaksa berhasil diimpor", "Server: ${it.host}:${it.port}", "Profil HTTP Proxy, bukan konfigurasi WireGuard.")
                            }.onFailure { yaksaLogs = listOf("Gagal impor profil Yaksa: ${it.message}") }
                        }
                    }
                }
            }
            val wireGuardConfigPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    lifecycleScope.launch(Dispatchers.IO) {
                        val imported = runCatching {
                            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                ?: error("File konfigurasi tidak dapat dibaca")
                        }
                        withContext(Dispatchers.Main) {
                            imported.onSuccess { config ->
                                if (config.contains("HYBRID_YAKSA_CLIENT")) {
                                    wireGuardConfig = null
                                    wireGuardLogs = listOf(
                                        "File ini adalah profil Yaksa Proxy (.cof), bukan WireGuard.",
                                        "Gunakan panel HYBRID YAKSA PROXY → Impor .cof."
                                    )
                                } else {
                                    wireGuardConfig = config
                                    wireGuardLogs = listOf("Konfigurasi WireGuard berhasil diimpor", "Private key hanya disimpan sementara di memori aplikasi")
                                }
                            }.onFailure {
                                wireGuardLogs = listOf("Gagal membaca konfigurasi: ${it.message}")
                            }
                        }
                    }
                }
            }
            KumbauTheme {
                var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
                var homeRoute by rememberSaveable { mutableStateOf(HomeRoute.MAIN) }

                val protecting by prefs.protectionEnabledFlow.collectAsState(initial = false)
                val blocked by prefs.blockedCountFlow.collectAsState(initial = 0L)
                val allowed by prefs.allowedCountFlow.collectAsState(initial = 0L)
                val malwareBlocked by prefs.malwareBlockedCountFlow.collectAsState(initial = 0L)
                val domainTotal by prefs.domainTotalFlow.collectAsState(initial = 0)
                val trackerSources by prefs.listSourcesFlow.collectAsState(initial = PrefsRepository.DEFAULT_SOURCES)
                val malwareSources by prefs.malwareSourcesFlow.collectAsState(initial = PrefsRepository.DEFAULT_MALWARE_SOURCES)
                val manualBlocked by prefs.manualBlockedFlow.collectAsState(initial = emptySet())

                var networkLogs by remember { mutableStateOf<List<LogEntry>>(emptyList()) }
                var malwareLogs by remember { mutableStateOf<List<LogEntry>>(emptyList()) }
                var recentBlocked by remember { mutableStateOf<List<LogEntry>>(emptyList()) }
                var recentAllowed by remember { mutableStateOf<List<LogEntry>>(emptyList()) }

                fun refreshLogs() {
                    lifecycleScope.launch {
                        networkLogs = eventLog.recent(LogCategory.TRACKER)
                        malwareLogs = eventLog.recent(LogCategory.MALWARE)
                    }
                }

                LaunchedEffect(tab) {
                    if (tab == AppTab.LOGS) {
                        while (true) {
                            refreshLogs()
                            delay(4000)
                        }
                    }
                }

                // Blocked / allowed domain pages discover domains automatically while open.
                LaunchedEffect(tab, homeRoute) {
                    if (tab == AppTab.HOME && (homeRoute == HomeRoute.BLOCKED || homeRoute == HomeRoute.ALLOWED)) {
                        while (true) {
                            if (homeRoute == HomeRoute.BLOCKED) {
                                recentBlocked = eventLog.recent(LogCategory.TRACKER, limit = 500)
                            } else {
                                recentAllowed = eventLog.recent(LogCategory.ALLOWED, limit = 500)
                            }
                            delay(3000)
                        }
                    }
                }

                // Notification action "Log" opens the Logs tab.
                val pendingTab = requestedTab
                LaunchedEffect(pendingTab) {
                    if (pendingTab == TAB_LOGS) {
                        tab = AppTab.LOGS
                        requestedTab = null
                    }
                }

                BackHandler(enabled = tab == AppTab.HOME && homeRoute != HomeRoute.MAIN) {
                    homeRoute = HomeRoute.MAIN
                }

                Scaffold(
                    bottomBar = {
                        KumbauBottomNav(
                            current = tab,
                            onSelect = {
                                if (it == AppTab.HOME && tab == AppTab.HOME) homeRoute = HomeRoute.MAIN
                                tab = it
                            }
                        )
                    },
                    containerColor = KumbauColor.Void,
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
                        when (tab) {
                            AppTab.HOME -> when (homeRoute) {
                                HomeRoute.MAIN -> HomeScreen(
                                    state = HomeUiState(
                                        protecting = protecting,
                                        blocked = blocked,
                                        allowed = allowed,
                                        malwareBlocked = malwareBlocked,
                                        domainTotal = domainTotal,
                                    ),
                                    onToggleProtection = { if (protecting) stopVpnService() else requestVpnPermission() },
                                    onOpen = { homeRoute = it },
                                    wireGuardConfigured = wireGuardConfig != null,
                                    wireGuardConnected = wireGuardConnected,
                                    wireGuardBusy = wireGuardBusy,
                                    wireGuardLogs = wireGuardLogs,
                                    onImportWireGuard = { wireGuardConfigPicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
                                    onConnectWireGuard = { requestWireGuardPermission() },
                                    onDisconnectWireGuard = { disconnectWireGuard() },
                                    yaksaConfigured = yaksaProfile != null,
                                    yaksaEndpoint = yaksaProfile?.let { "${it.host}:${it.port}" } ?: "Belum ada profil",
                                    yaksaLogs = yaksaLogs,
                                    yaksaBusy = yaksaBusy,
                                    onImportYaksa = { yaksaConfigPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
                                    onTestYaksa = { testYaksaProxy() },
                                )

                                HomeRoute.BLOCKED -> DomainListScreen(
                                    title = stringResource(R.string.stat_blocked),
                                    desc = stringResource(R.string.screen_blocked_desc),
                                    entries = recentBlocked,
                                    manualBlocked = manualBlocked,
                                    accent = KumbauColor.Jade,
                                    showAddButton = false,
                                    onAdd = {},
                                    onRemoveTrackerSource = { url ->
                                        lifecycleScope.launch {
                                            prefs.removeListSource(url)
                                            refreshAllLists(trackerSources - url, malwareSources)
                                        }
                                    },
                                    onRemoveMalwareSource = { url ->
                                        lifecycleScope.launch {
                                            prefs.removeMalwareSource(url)
                                            refreshAllLists(trackerSources, malwareSources - url)
                                        }
                                    },
                                    onBack = { homeRoute = HomeRoute.MAIN },
                                )

                                HomeRoute.ALLOWED -> DomainListScreen(
                                    title = stringResource(R.string.stat_allowed),
                                    desc = stringResource(R.string.screen_allowed_desc),
                                    entries = recentAllowed,
                                    manualBlocked = manualBlocked,
                                    accent = KumbauColor.Violet,
                                    showAddButton = true,
                                    onAdd = { domain -> lifecycleScope.launch { prefs.addManualBlock(domain) } },
                                    onBack = { homeRoute = HomeRoute.MAIN },
                                )

                                HomeRoute.DOMAIN -> DomainScreen(
                                    state = DomainUiState(
                                        trackerSources = trackerSources.toList(),
                                        malwareSources = malwareSources.toList(),
                                        updating = updating,
                                        domainTotal = domainTotal,
                                    ),
                                    onAddTrackerSource = { url ->
                                        lifecycleScope.launch {
                                            prefs.addListSource(url)
                                            refreshAllLists(trackerSources + url, malwareSources)
                                        }
                                    },
                                    onAddMalwareSource = { url ->
                                        lifecycleScope.launch {
                                            prefs.addMalwareSource(url)
                                            refreshAllLists(trackerSources, malwareSources + url)
                                        }
                                    },
                                    onRemoveTrackerSource = { url ->
                                        lifecycleScope.launch {
                                            prefs.removeListSource(url)
                                            refreshAllLists(trackerSources - url, malwareSources)
                                        }
                                    },
                                    onRemoveMalwareSource = { url ->
                                        lifecycleScope.launch {
                                            prefs.removeMalwareSource(url)
                                            refreshAllLists(trackerSources, malwareSources - url)
                                        }
                                    },
                                    onBack = { homeRoute = HomeRoute.MAIN },
                                )
                            }

                            AppTab.LOGS -> LogsScreen(
                                networkLogs = networkLogs,
                                malwareLogs = malwareLogs,
                                onRefresh = { refreshLogs() },
                                onClear = { lifecycleScope.launch { eventLog.clear(); refreshLogs() } },
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                onResetStats = { lifecycleScope.launch { prefs.resetCounters() } },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTab = intent.getStringExtra(EXTRA_TAB)
    }


    private fun testYaksaProxy() {
        val profile = yaksaProfile ?: return
        yaksaBusy = true
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    Socket().use { socket ->
                        socket.connect(java.net.InetSocketAddress(profile.host, profile.port), 6000)
                        socket.soTimeout = 6000
                        val token = Base64.encodeToString("${profile.username}:${profile.password}".toByteArray(), Base64.NO_WRAP)
                        val request = "CONNECT example.com:443 HTTP/1.1\r\nHost: example.com:443\r\nProxy-Authorization: Basic $token\r\n\r\n"
                        socket.getOutputStream().write(request.toByteArray(Charsets.US_ASCII))
                        socket.getOutputStream().flush()
                        val response = socket.getInputStream().bufferedReader().readLine() ?: error("Server menutup koneksi")
                        require(response.contains("200")) { "Proxy menolak koneksi: $response" }
                        "Berhasil: proxy menerima CONNECT HTTPS."
                    }
                }
            }
            yaksaLogs = listOf(result.getOrElse { "Tes gagal: ${it.message ?: "periksa IP, port, Wi-Fi, dan password"}" },
                "Tes ini hanya memeriksa HTTP Proxy; bukan VPN seluruh aplikasi.")
            yaksaBusy = false
        }
    }

    private fun requestVpnPermission() {
        val intent = VpnService.prepare(this)
        if (intent != null) vpnPermissionLauncher.launch(intent) else startVpnService()
    }

    private fun startVpnService() {
        lifecycleScope.launch {
            if (wireGuardConnected) {
                runCatching { wireGuardController.disconnect() }
                wireGuardConnected = false
                wireGuardLogs = wireGuardLogs + "WireGuard dihentikan sebelum DNS Defense diaktifkan"
            }
            val intent = Intent(this@MainActivity, AdBlockVpnService::class.java).setAction(AdBlockVpnService.ACTION_START)
            ContextCompat.startForegroundService(this@MainActivity, intent)
        }
    }

    private fun requestWireGuardPermission() {
        if (wireGuardConfig == null) {
            wireGuardLogs = listOf("Impor file .conf terlebih dahulu")
            return
        }
        pendingWireGuardConfig = wireGuardConfig
        val intent = VpnService.prepare(this)
        if (intent != null) wireGuardPermissionLauncher.launch(intent) else connectWireGuardNow()
    }

    private fun connectWireGuardNow() {
        val config = pendingWireGuardConfig ?: wireGuardConfig ?: return
        wireGuardBusy = true
        lifecycleScope.launch {
            try {
                startService(Intent(this@MainActivity, AdBlockVpnService::class.java).setAction(AdBlockVpnService.ACTION_STOP))
                delay(500)
                wireGuardLogs = wireGuardController.connect(config)
                wireGuardConnected = true
            } catch (error: Exception) {
                wireGuardConnected = false
                wireGuardLogs = listOf("Koneksi WireGuard gagal: ${error.message ?: "periksa konfigurasi dan gateway"}")
            } finally {
                wireGuardBusy = false
                pendingWireGuardConfig = null
            }
        }
    }

    private fun disconnectWireGuard() {
        wireGuardBusy = true
        lifecycleScope.launch {
            try {
                wireGuardController.disconnect()
                wireGuardConnected = false
                wireGuardLogs = wireGuardLogs + "Tunnel WireGuard diputus"
            } catch (error: Exception) {
                wireGuardLogs = wireGuardLogs + "Gagal memutus tunnel: ${error.message}"
            } finally {
                wireGuardBusy = false
            }
        }
    }

    private fun stopVpnService() {
        val intent = Intent(this, AdBlockVpnService::class.java).setAction(AdBlockVpnService.ACTION_STOP)
        startService(intent)
    }

    private fun refreshAllLists(trackerSources: Set<String>, malwareSources: Set<String>) {
        lifecycleScope.launch {
            updating = true
            hostsManager.refresh(trackerSources).onSuccess { prefs.setDomainTotal(it) }
            hostsManager.refreshMalware(malwareSources).onSuccess { prefs.setMalwareDomainTotal(it) }
            updating = false
        }
    }

    companion object {
        const val EXTRA_TAB = "open_tab"
        const val TAB_LOGS = "logs"
    }
}
