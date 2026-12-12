package net.hybridyaksa.kumbau

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Environment
import android.os.Bundle
import android.net.Uri
import android.net.VpnService
import android.provider.OpenableColumns
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PrefsRepository
    private lateinit var hostsManager: HostsListManager
    private lateinit var eventLog: EventLogManager
    private lateinit var virtualHostDiagnostics: VirtualHostDiagnostics
    private var updating by mutableStateOf(false)
    private var requestedTab by mutableStateOf<String?>(null)
    private val gameCrashMonitor by lazy { GameCrashLogMonitor(this) }
    private var monitoringGameReturn = false
    private var gameWasPaused = false
    private var gameExitReport by mutableStateOf<String?>(null)
    private var startupPermissionDialog by mutableStateOf(false)
    private var startupPermissionDismissed = false

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> if (result.resultCode == RESULT_OK) startVpnService() }

    private var clonedApps by mutableStateOf<List<CloneApp>>(emptyList())
    private var availableApps by mutableStateOf<List<CloneApp>>(emptyList())
    private var cloneBusy by mutableStateOf(false)
    private var cloneLoaded by mutableStateOf(false)
    private var cloneStatus by mutableStateOf<String?>(null)
    private var importProgress by mutableStateOf<Int?>(null)
    private var importStatus by mutableStateOf<String?>(null)
    private var virtualRootStatus by mutableStateOf("Nonaktif")
    private var virtualRootEnabled by mutableStateOf(false)
    private var virtualRootGrants by mutableStateOf<Set<String>>(emptySet())

    private val packagePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(::stagePackage) }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshStartupPermissionPrompt() }

    private val allFilesSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshStartupPermissionPrompt() }

    private fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    private fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun refreshStartupPermissionPrompt() {
        if (!startupPermissionDismissed) {
            startupPermissionDialog = !hasAllFilesAccess() || !hasNotificationPermission()
        }
    }

    private fun requestNextStartupPermission() {
        when {
            !hasAllFilesAccess() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val intent = Intent(
                    android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                allFilesSettingsLauncher.launch(intent)
            }
            !hasNotificationPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> startupPermissionDialog = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsRepository(this)
        hostsManager = HostsListManager(this)
        eventLog = EventLogManager(this)
        virtualHostDiagnostics = readVirtualHostDiagnostics(this)
        requestedTab = intent?.getStringExtra(EXTRA_TAB)
        refreshCloneApps()
        refreshStartupPermissionPrompt()

        setContent {
            KumbauTheme {
                var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
                var homeRoute by rememberSaveable { mutableStateOf(HomeRoute.MAIN) }
                var workspaceMode by rememberSaveable { mutableStateOf(WorkspaceMode.CLONE) }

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

                            AppTab.VIRTUAL -> VirtualWorkspaceScreen(
                                mode = workspaceMode,
                                onModeChange = { workspaceMode = it },
                            ) {
                                CloneScreen(
                                    clonedApps = clonedApps,
                                    availableApps = availableApps.filterNot { app -> clonedApps.any { it.packageName == app.packageName } },
                                    busy = cloneBusy,
                                    initialLoading = !cloneLoaded,
                                    status = cloneStatus ?: importStatus,
                                    importProgress = importProgress,
                                    onClone = ::cloneExistingApp,
                                    onImportApk = {
                                        packagePicker.launch(arrayOf("application/vnd.android.package-archive"))
                                    },
                                    onLaunch = ::launchClonedApp,
                                    onRemove = ::removeClonedApp,
                                    onRefresh = ::refreshCloneApps,
                                    virtualRootStatus = virtualRootStatus,
                                    virtualRootEnabled = virtualRootEnabled,
                                    virtualRootGrants = virtualRootGrants,
                                    onToggleVirtualRoot = ::toggleVirtualRoot,
                                    onToggleRootGrant = ::toggleRootGrant,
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
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(this@MainActivity, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                        notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onOpenAppSettings = {
                                    startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                                },
                                onOpenCoreNotificationSettings = {
                                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
                                            putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, "kumbau_core_channel_v2")
                                        }
                                    } else {
                                        Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                                    }
                                    startActivity(intent)
                                },
                            )
                        }
                    }
                }

                if (startupPermissionDialog) {
                    val needsAllFiles = !hasAllFilesAccess()
                    val needsNotifications = !hasNotificationPermission()
                    AlertDialog(
                        onDismissRequest = {
                            startupPermissionDialog = false
                            startupPermissionDismissed = true
                        },
                        title = { Text("Izin Kumbau") },
                        text = {
                            Column {
                                Text("Agar fitur Kumbau bekerja lebih lengkap, periksa izin berikut:")
                                if (needsAllFiles) {
                                    Text("\n• Akses semua file (Android 11+): membantu kompatibilitas penyimpanan aplikasi virtual/clone. Izin ini memberi akses luas ke file perangkat.")
                                }
                                if (needsNotifications) {
                                    Text("\n• Notifikasi: untuk menampilkan status dan pemberitahuan Kumbau. Fitur inti tetap dapat digunakan jika ditolak.")
                                }
                                Text("\nIzin VPN akan diminta terpisah hanya saat kamu mengaktifkan pemblokir iklan.")
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = ::requestNextStartupPermission) {
                                Text(if (needsAllFiles) "Atur akses file" else "Izinkan notifikasi")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                startupPermissionDialog = false
                                startupPermissionDismissed = true
                            }) { Text("Nanti") }
                        }
                    )
                }

                gameExitReport?.let { report ->
                    AlertDialog(
                        onDismissRequest = { gameExitReport = null },
                        title = { Text("Game keluar dari Kumbau") },
                        text = {
                            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                                Text(report)
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                getSystemService(android.content.ClipboardManager::class.java)
                                    ?.setPrimaryClip(android.content.ClipData.newPlainText("Kumbau game log", report))
                                gameExitReport = null
                            }) { Text("Salin log") }
                        },
                        dismissButton = {
                            TextButton(onClick = { gameExitReport = null }) { Text("Tutup") }
                        }
                    )
                }
            }
        }
    }

    override fun onPause() {
        if (monitoringGameReturn) gameWasPaused = true
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        refreshStartupPermissionPrompt()
        if (monitoringGameReturn && gameWasPaused) {
            gameWasPaused = false
            lifecycleScope.launch {
                delay(900)
                val report = withContext(Dispatchers.IO) { gameCrashMonitor.finish() }
                monitoringGameReturn = false
                if (report != null) gameExitReport = report
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTab = intent.getStringExtra(EXTRA_TAB)
    }



    override fun onStart() {
        super.onStart()
        virtualRootEnabled = VirtualRootEngine.isEnabled(this)
        virtualRootStatus = if (virtualRootEnabled) "Aktif" else "Nonaktif"
        virtualRootGrants = VirtualRootEngine.grantedApps(this)
    }

    private fun toggleVirtualRoot(enabled: Boolean) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { VirtualRootEngine.setEnabled(this@MainActivity, enabled) }
            result.onSuccess {
                virtualRootEnabled = VirtualRootEngine.isEnabled(this@MainActivity)
                virtualRootStatus = if (virtualRootEnabled) "Aktif" else "Nonaktif"
            }.onFailure {
                virtualRootStatus = "Gagal: ${it.message ?: "tidak dapat mengubah status"}"
            }
        }
    }

    private fun toggleRootGrant(packageName: String, granted: Boolean) {
        runCatching {
            VirtualRootEngine.setAppGrant(this, packageName, granted)
            virtualRootGrants = VirtualRootEngine.grantedApps(this)
        }.onFailure { virtualRootStatus = "Gagal menyimpan izin: ${it.message}" }
    }

    private fun refreshCloneApps() {
        lifecycleScope.launch {
            cloneBusy = true
            cloneStatus = "Memuat ruang clone…"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    CloneEngine.clonedApps(this@MainActivity) to CloneEngine.availableApps(this@MainActivity)
                }
            }
            result.onSuccess { (cloned, available) ->
                clonedApps = cloned
                availableApps = available
                cloneStatus = null
            }.onFailure { error ->
                cloneStatus = "Mesin clone belum siap: ${error.message ?: "inisialisasi gagal"}"
            }
            cloneLoaded = true
            cloneBusy = false
        }
    }

    private fun cloneExistingApp(packageName: String) {
        lifecycleScope.launch {
            cloneBusy = true
            importProgress = 12
            cloneStatus = "Menyiapkan aplikasi untuk clone…"
            val result = withContext(Dispatchers.IO) {
                withContext(Dispatchers.Main) { importProgress = 28; cloneStatus = "Memasang ke ruang Kumbau…" }
                val install = CloneEngine.cloneInstalledApp(this@MainActivity, packageName)
                withContext(Dispatchers.Main) {
                    importProgress = if (install.isSuccess) 92 else 28
                    cloneStatus = if (install.isSuccess) "Menyelesaikan ruang clone…" else "Pemasangan gagal."
                }
                install
            }
            if (result.isSuccess) {
                importProgress = 100
                cloneStatus = "Clone berhasil ditambahkan."
                delay(350)
            } else {
                cloneStatus = "Clone gagal: ${result.exceptionOrNull()?.message ?: "kesalahan tidak diketahui"}"
            }
            importProgress = null
            cloneBusy = false
            result.onSuccess { refreshCloneApps() }
        }
    }

    private fun removeClonedApp(packageName: String) {
        lifecycleScope.launch {
            cloneBusy = true
            cloneStatus = "Menghapus aplikasi clone…"
            val result = withContext(Dispatchers.IO) { CloneEngine.remove(packageName) }
            cloneBusy = false
            result.onSuccess {
                cloneStatus = "Aplikasi clone berhasil dihapus."
                refreshCloneApps()
            }.onFailure {
                cloneStatus = "Gagal menghapus clone: ${it.message ?: "kesalahan tidak diketahui"}"
            }
        }
    }

    private fun launchClonedApp(packageName: String) {
        lifecycleScope.launch {
            cloneBusy = true
            val label = clonedApps.firstOrNull { it.packageName == packageName }?.label ?: packageName
            withContext(Dispatchers.IO) { gameCrashMonitor.start(packageName, label) }
            monitoringGameReturn = true
            gameWasPaused = false
            val result = withContext(Dispatchers.IO) { CloneEngine.launch(packageName) }
            cloneBusy = false
            if (result.isFailure) {
                withContext(Dispatchers.IO) { gameCrashMonitor.finish() }
                monitoringGameReturn = false
            }
            cloneStatus = result.fold(
                onSuccess = { "Membuka aplikasi clone…" },
                onFailure = { "Gagal membuka clone: ${it.message}" }
            )
        }
    }

    private fun stagePackage(uri: Uri) {
        lifecycleScope.launch {
            importProgress = 0
            importStatus = "Menyalin APK…"
            cloneBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val metadata = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val ni = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val si = cursor.getColumnIndex(OpenableColumns.SIZE)
                            (if (ni >= 0) cursor.getString(ni) else null) to
                                (if (si >= 0 && !cursor.isNull(si)) cursor.getLong(si) else -1L)
                        } else null
                    }
                    val name = metadata?.first?.takeIf { it.isNotBlank() } ?: "package.apk"
                    require(name.endsWith(".apk", true)) { "Untuk clone saat ini pilih satu file APK. APKS/split APK belum didukung." }
                    val total = metadata?.second ?: -1L
                    val dir = File(filesDir, "clone-imports").apply { mkdirs() }
                    val apk = File(dir, "${System.currentTimeMillis()}-${name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")}")
                    try {
                        contentResolver.openInputStream(uri)?.use { input ->
                            apk.outputStream().buffered().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var copied = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    output.write(buffer, 0, count)
                                    copied += count
                                    if (total > 0) {
                                        val pct = (copied * 80 / total).toInt().coerceIn(0, 80)
                                        withContext(Dispatchers.Main) { importProgress = pct }
                                    }
                                }
                            }
                        } ?: error("File APK tidak dapat dibaca.")
                        withContext(Dispatchers.Main) { importStatus = "Memasang APK ke ruang clone…" ; importProgress = 85 }
                        CloneEngine.cloneApk(apk).getOrThrow()
                        apk.delete()
                        "APK berhasil dipasang ke ruang clone."
                    } catch (e: Exception) {
                        apk.delete()
                        throw e
                    }
                }
            }
            cloneBusy = false
            importProgress = null
            result.onSuccess {
                importStatus = it
                refreshCloneApps()
            }.onFailure {
                importStatus = "Impor gagal: ${it.message ?: "APK tidak dapat dipasang"}"
            }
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

private fun Drawable.toBitmapIcon(): Bitmap {
    val width = intrinsicWidth.coerceIn(1, 192)
    val height = intrinsicHeight.coerceIn(1, 192)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, width, height)
    draw(canvas)
    return bitmap
}
