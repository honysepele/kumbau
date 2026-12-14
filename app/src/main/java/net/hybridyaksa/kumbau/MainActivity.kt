package net.hybridyaksa.kumbau

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.hybridyaksa.kumbau.data.EventLogManager
import net.hybridyaksa.kumbau.data.HostsListManager
import net.hybridyaksa.kumbau.data.LogCategory
import net.hybridyaksa.kumbau.data.LogEntry
import net.hybridyaksa.kumbau.data.PrefsRepository
import net.hybridyaksa.kumbau.scan.AppScanner
import net.hybridyaksa.kumbau.scan.ScanResult
import net.hybridyaksa.kumbau.ui.*
import net.hybridyaksa.kumbau.vpn.AdBlockVpnService

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PrefsRepository
    private lateinit var hostsManager: HostsListManager
    private lateinit var eventLog: EventLogManager
    private var updating by mutableStateOf(false)
    private var requestedTab by mutableStateOf<String?>(null)
    private var scanning by mutableStateOf(false)
    private var scanResult by mutableStateOf<ScanResult?>(null)
    private var pendingOverlayEnable = false

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> if (result.resultCode == RESULT_OK) startVpnService() }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* no-op: cosmetic permission only */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge-to-edge with transparent system bars: no black strip behind the status or
        // navigation bar, the backdrop shows all the way to the screen edges.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        prefs = PrefsRepository(this)
        hostsManager = HostsListManager(this)
        eventLog = EventLogManager(this)
        requestedTab = intent?.getStringExtra(EXTRA_TAB)

        setContent {
            KumbauTheme {
                var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
                var homeRoute by rememberSaveable { mutableStateOf(HomeRoute.MAIN) }

                val protecting by prefs.protectionEnabledFlow.collectAsState(initial = false)
                val overlayEnabled by prefs.overlayEnabledFlow.collectAsState(initial = false)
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

                CompositionLocalProvider(LocalSharedBackdrop provides true) {
                    Box(Modifier.fillMaxSize()) {
                        // One backdrop for the whole window (screens and the tab bar share it).
                        VoidBackdrop(root = true)

                        Scaffold(
                            containerColor = Color.Transparent,
                            bottomBar = {
                                KumbauBottomNav(
                                    current = tab,
                                    onSelect = {
                                        if (it == AppTab.HOME && tab == AppTab.HOME) homeRoute = HomeRoute.MAIN
                                        tab = it
                                    }
                                )
                            },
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
                                        )

                                        HomeRoute.BLOCKED -> DomainListScreen(
                                            title = stringResource(R.string.stat_blocked),
                                            desc = stringResource(R.string.screen_blocked_desc),
                                            entries = recentBlocked,
                                            manualBlocked = manualBlocked,
                                            accent = KumbauColor.Jade,
                                            showAddButton = false,
                                            onAdd = {},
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

                                    AppTab.LIVE -> LiveScreen(
                                        protecting = protecting,
                                        overlayEnabled = overlayEnabled,
                                        onToggleOverlay = ::setOverlay,
                                    )

                                    AppTab.SCAN -> ScanScreen(
                                        scanning = scanning,
                                        result = scanResult,
                                        onScan = ::startScan,
                                        onOpenApp = { pkg ->
                                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
                                        },
                                    )

                                    AppTab.LOGS -> LogsScreen(
                                        networkLogs = networkLogs,
                                        malwareLogs = malwareLogs,
                                        onRefresh = { refreshLogs() },
                                        onClear = { lifecycleScope.launch { eventLog.clear(); refreshLogs() } },
                                    )

                                    AppTab.SETTINGS -> SettingsScreen(
                                        onResetStats = { lifecycleScope.launch { prefs.resetCounters() } },
                                        onRequestNotificationPermission = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                ContextCompat.checkSelfPermission(this@MainActivity, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        },
                                        onOpenAppSettings = {
                                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                                        },
                                    )
                                }
                            }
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

    override fun onResume() {
        super.onResume()
        // Back from the system "display over other apps" screen: finish enabling the overlay.
        if (pendingOverlayEnable) {
            pendingOverlayEnable = false
            if (Settings.canDrawOverlays(this)) lifecycleScope.launch { prefs.setOverlayEnabled(true) }
        }
    }

    private fun setOverlay(enable: Boolean) {
        if (!enable) {
            lifecycleScope.launch { prefs.setOverlayEnabled(false) }
            return
        }
        if (Settings.canDrawOverlays(this)) {
            lifecycleScope.launch { prefs.setOverlayEnabled(true) }
        } else {
            pendingOverlayEnable = true
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
    }

    private fun startScan() {
        if (scanning) return
        scanning = true
        lifecycleScope.launch {
            scanResult = runCatching { AppScanner.scan(this@MainActivity) }.getOrNull() ?: scanResult
            scanning = false
        }
    }

    private fun requestVpnPermission() {
        val intent = VpnService.prepare(this)
        if (intent != null) vpnPermissionLauncher.launch(intent) else startVpnService()
    }

    private fun startVpnService() {
        lifecycleScope.launch {
            val intent = Intent(this@MainActivity, AdBlockVpnService::class.java).setAction(AdBlockVpnService.ACTION_START)
            ContextCompat.startForegroundService(this@MainActivity, intent)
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
