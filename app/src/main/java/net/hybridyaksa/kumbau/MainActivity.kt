package net.hybridyaksa.kumbau

import android.content.Intent
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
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

data class VirtualAppEntry(val fileName: String, val appName: String, val packageName: String?, val format: String, val icon: Bitmap?)

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PrefsRepository
    private lateinit var hostsManager: HostsListManager
    private lateinit var eventLog: EventLogManager
    private lateinit var virtualHostDiagnostics: VirtualHostDiagnostics
    private var updating by mutableStateOf(false)
    private var requestedTab by mutableStateOf<String?>(null)

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> if (result.resultCode == RESULT_OK) startVpnService() }

    private var stagedPackages by mutableStateOf<List<VirtualAppEntry>>(emptyList())
    private var importProgress by mutableStateOf<Int?>(null)
    private var importStatus by mutableStateOf<String?>(null)
    private var runtimeStatus by mutableStateOf("Runtime QEMU belum dipasang.")
    private var runtimeCheck by mutableStateOf<QemuRuntimeCheck?>(null)

    private val packagePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(::stagePackage) }

    private val runtimePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { selected ->
            lifecycleScope.launch {
                runtimeStatus = "Memasang runtime QEMU…"
                runtimeStatus = withContext(Dispatchers.IO) {
                    VirtualEngineRuntime.installZip(this@MainActivity, selected)
                }
                runtimeCheck = null
            }
        }
    }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* no-op: cosmetic permission only */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsRepository(this)
        hostsManager = HostsListManager(this)
        eventLog = EventLogManager(this)
        virtualHostDiagnostics = readVirtualHostDiagnostics(this)
        requestedTab = intent?.getStringExtra(EXTRA_TAB)
        refreshStagedPackages()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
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

                            AppTab.VIRTUAL -> VirtualScreen(
                                files = stagedPackages,
                                host = virtualHostDiagnostics,
                                importProgress = importProgress,
                                importStatus = importStatus,
                                runtimeStatus = runtimeStatus,
                                runtimeCheck = runtimeCheck,
                                onInstallRuntime = { runtimePicker.launch(arrayOf("application/zip", "application/octet-stream")) },
                                onTestRuntime = {
                                    lifecycleScope.launch {
                                        runtimeStatus = "Menguji QEMU di penyimpanan privat…"
                                        val result = withContext(Dispatchers.IO) { VirtualEngineRuntime.check(this@MainActivity) }
                                        runtimeCheck = result
                                        runtimeStatus = result.output
                                    }
                                },
                                onImport = {
                                    packagePicker.launch(arrayOf(
                                        "application/vnd.android.package-archive",
                                        "application/octet-stream"
                                    ))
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


    private fun refreshStagedPackages() {
        val dir = File(filesDir, "virtual-imports")
        stagedPackages = dir.listFiles()?.filter { it.isFile && (it.name.endsWith(".apk", true) || it.name.endsWith(".apks", true)) }?.sortedBy { it.name.lowercase() }?.map { file -> describeImportedPackage(file) } ?: emptyList()
    }


    private fun describeImportedPackage(file: File): VirtualAppEntry {
        val isApks = file.name.endsWith(".apks", true)
        val packageInfo: PackageInfo? = if (isApks) null else runCatching {
            packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }.getOrNull()
        val appInfo = packageInfo?.applicationInfo
        if (appInfo != null) {
            appInfo.sourceDir = file.absolutePath
            appInfo.publicSourceDir = file.absolutePath
        }
        val label = runCatching { appInfo?.loadLabel(packageManager)?.toString() }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension
        val icon = runCatching { appInfo?.loadIcon(packageManager)?.toBitmapIcon() }.getOrNull()
        return VirtualAppEntry(file.name, label, packageInfo?.packageName, if (isApks) "APKS • paket terpisah" else "APK", icon)
    }

    private fun stagePackage(uri: Uri) {
        lifecycleScope.launch {
            importProgress = 0
            importStatus = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val metadata = contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null, null, null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                            val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                            val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else -1L
                            name to size
                        } else null
                    }
                    val displayName = metadata?.first?.takeIf { it.isNotBlank() }
                        ?: "package-${System.currentTimeMillis()}.apk"
                    val totalBytes = metadata?.second ?: -1L
                    val safeName = displayName.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
                    require(safeName.endsWith(".apk", true) || safeName.endsWith(".apks", true)) {
                        "Pilih file APK atau APKS."
                    }
                    val dir = File(filesDir, "virtual-imports").apply { mkdirs() }
                    val destination = File(dir, "${System.currentTimeMillis()}-$safeName")
                    try {
                        contentResolver.openInputStream(uri)?.use { input ->
                            destination.outputStream().buffered().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var copied = 0L
                                var lastReported = -1
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    output.write(buffer, 0, count)
                                    copied += count
                                    val percent = if (totalBytes > 0L) {
                                        ((copied * 100L / totalBytes).toInt()).coerceIn(0, 99)
                                    } else 0
                                    if (percent != lastReported) {
                                        lastReported = percent
                                        withContext(Dispatchers.Main) { importProgress = percent }
                                    }
                                }
                            }
                        } ?: error("File tidak dapat dibaca.")
                        destination
                    } catch (error: Exception) {
                        destination.delete()
                        throw error
                    }
                }
            }
            result.onSuccess {
                refreshStagedPackages()
                importProgress = 100
                importStatus = "Selesai • file berhasil diimpor. Aplikasi tersimpan dan siap dipasang setelah mesin virtual tersedia."
                delay(3500)
                importProgress = null
            }.onFailure { error ->
                importProgress = null
                importStatus = "Impor gagal: ${error.message ?: "File tidak dapat diproses."}"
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
