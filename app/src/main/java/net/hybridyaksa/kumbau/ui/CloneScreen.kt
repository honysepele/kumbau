package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hybridyaksa.kumbau.CloneApp
import net.hybridyaksa.kumbau.CloneEngine
import net.hybridyaksa.kumbau.QemuGuest
import androidx.compose.ui.platform.LocalContext
import net.hybridyaksa.kumbau.RootGameBooster

@Composable
fun CloneScreen(
    clonedApps: List<CloneApp>,
    availableApps: List<CloneApp>,
    busy: Boolean,
    initialLoading: Boolean,
    status: String?,
    importProgress: Int?,
    onClone: (String) -> Unit,
    onImportApk: () -> Unit,
    onLaunch: (String) -> Unit,
    onRemove: (String) -> Unit,
    onRefresh: () -> Unit,
    virtualRootStatus: String,
    virtualRootEnabled: Boolean,
    virtualRootGrants: Set<String>,
    onToggleVirtualRoot: (Boolean) -> Unit,
    onToggleRootGrant: (String, Boolean) -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    var showGoogleServices by remember { mutableStateOf(false) }
    var gmsSupported by remember { mutableStateOf<Boolean?>(null) }
    var gmsInstalled by remember { mutableStateOf(false) }
    var gmsBusy by remember { mutableStateOf(false) }
    var gmsMessage by remember { mutableStateOf("Periksa dukungan Google Services…") }
    var showBooster by remember { mutableStateOf(false) }
    var rootAvailable by remember { mutableStateOf<Boolean?>(null) }
    var performanceMode by remember { mutableStateOf(false) }
    var boosterBusy by remember { mutableStateOf(false) }
    var boosterStatus by remember { mutableStateOf("Memeriksa akses root perangkat…") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(showBooster) {
        if (showBooster && rootAvailable == null) {
            val state = withContext(Dispatchers.IO) { RootGameBooster.inspect() }
            rootAvailable = state.rootAvailable
            performanceMode = state.performanceMode
            boosterStatus = state.message
        }
    }
    var showPicker by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CloneApp?>(null) }
    var pendingRootPermission by remember { mutableStateOf<CloneApp?>(null) }
    val appContext = LocalContext.current.applicationContext
    var guestRunning by remember { mutableStateOf(QemuGuest.isRunning()) }
    var guestBusy by remember { mutableStateOf(false) }
    var guestStatus by remember { mutableStateOf("Guest Linux belum dijalankan.") }
    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        if (initialLoading) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = KumbauColor.Jade, strokeWidth = 3.dp)
                Spacer(Modifier.height(14.dp))
                Text("Memuat ruang clone…", color = KumbauColor.TextSecondary, fontSize = 12.sp)
            }
        } else {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(20.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("KUMBAU", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                Text("Clone aplikasi", color = KumbauColor.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showBooster = true }, modifier = Modifier.weight(1f)) { Text("Game Booster", color = KumbauColor.Jade, maxLines = 1, fontSize = 11.sp) }
                    TextButton(onClick = { showSettings = true }, modifier = Modifier.weight(1f)) { Text("Pengaturan", color = KumbauColor.Jade, maxLines = 1, fontSize = 11.sp) }
                    TextButton(onClick = onRefresh, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Muat ulang", color = KumbauColor.Jade, maxLines = 1, fontSize = 11.sp) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Button(
                    onClick = { showPicker = true },
                    enabled = !busy,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KumbauColor.Jade, contentColor = KumbauColor.Void)
                ) { Text("＋  Clone aplikasi", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                OutlinedButton(
                    onClick = onImportApk,
                    enabled = !busy,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(15.dp)
                ) { Text("Impor APK", color = KumbauColor.TextPrimary, fontSize = 12.sp) }
            }
            OutlinedButton(
                onClick = { showGoogleServices = true },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = RoundedCornerShape(13.dp)
            ) { Text("Google Services  ·  ${if (gmsInstalled) "Terpasang" else "Kelola layanan"}", color = KumbauColor.Jade, fontSize = 11.sp) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Aplikasi hasil clone", color = KumbauColor.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("${clonedApps.size} aplikasi", color = KumbauColor.TextTertiary, fontSize = 11.sp)
            }
            if (clonedApps.isEmpty() && !busy) {
                GlassPanel(Modifier.fillMaxWidth(), corner = 18) {
                    Column(Modifier.fillMaxWidth().padding(25.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            status?.takeIf { it.isNotBlank() } ?: "Belum ada aplikasi clone",
                            color = if (status != null) KumbauColor.Warn else KumbauColor.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            if (status != null) "Periksa status mesin clone, lalu coba Muat ulang." else "Tambahkan aplikasi dengan tombol di atas.",
                            color = KumbauColor.TextTertiary,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(clonedApps, key = { it.packageName }) { app ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = KumbauColor.GlassFill,
                            border = androidx.compose.foundation.BorderStroke(1.dp, KumbauColor.GlassStroke),
                            tonalElevation = 0.dp
                        ) {
                            Column(
                                Modifier.fillMaxWidth().clickable(enabled = !busy) {
                                    if (virtualRootEnabled && app.packageName !in virtualRootGrants) pendingRootPermission = app
                                    else onLaunch(app.packageName)
                                }.padding(horizontal = 7.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Image(app.icon.asImageBitmap(), contentDescription = app.label, modifier = Modifier.size(50.dp))
                                Text(app.label, color = KumbauColor.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 12.sp, minLines = 2)
                                Text("BUKA", color = KumbauColor.Jade, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("Hapus", color = KumbauColor.Danger, fontSize = 9.sp, modifier = Modifier.clickable(enabled = !busy) { pendingDelete = app })
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (busy && !initialLoading) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Memproses", color = KumbauColor.TextPrimary, fontSize = 16.sp) },
            text = {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (importProgress == null) {
                        CircularProgressIndicator(color = KumbauColor.Jade, strokeWidth = 3.dp)
                    } else {
                        LinearProgressIndicator(
                            progress = { importProgress.coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = KumbauColor.Jade
                        )
                        Text("$importProgress%", color = KumbauColor.TextTertiary, fontSize = 11.sp)
                        if (status?.contains("BlackBox") == true || status?.contains("clone", ignoreCase = true) == true) {
                            Text("Persentase tahapan proses; mesin clone belum menyediakan progres pemasangan per file.", color = KumbauColor.TextTertiary, fontSize = 9.sp, textAlign = TextAlign.Center)
                        }
                    }
                    Text(status?.takeIf { it.isNotBlank() } ?: "Menyiapkan ruang clone…", color = KumbauColor.TextSecondary, textAlign = TextAlign.Center, fontSize = 12.sp)
                }
            },
            confirmButton = {},
            containerColor = KumbauColor.Surface,
            tonalElevation = 0.dp
        )
    }


    if (showBooster) {
        AlertDialog(
            onDismissRequest = { if (!boosterBusy) showBooster = false },
            title = { Text("Game Booster", color = KumbauColor.TextPrimary) },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("OPTIMASI PERFORMA ROOT", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        when (rootAvailable) {
                            true -> "Akses root asli terdeteksi. Mode performa Android akan diaktifkan langsung dari dalam Kumbau."
                            false -> "Root perangkat belum tersedia. Tombol uji hanya dapat memunculkan permintaan jika daemon su sudah terpasang; Kumbau tidak bisa me-root HP sendiri."
                            null -> "Sedang memeriksa keberadaan su dan izin root perangkat…"
                        },
                        color = KumbauColor.TextSecondary, fontSize = 11.sp
                    )
                    GlassPanel(Modifier.fillMaxWidth(), corner = 14) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(if (performanceMode) "MODE PERFORMA AKTIF" else "MODE PERFORMA NORMAL", color = if (performanceMode) KumbauColor.Jade else KumbauColor.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(boosterStatus, color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                boosterStatus = "Meminta pemeriksaan izin root…"
                                val state = withContext(Dispatchers.IO) { RootGameBooster.inspect() }
                                rootAvailable = state.rootAvailable
                                performanceMode = state.performanceMode
                                boosterStatus = state.message
                            }
                        },
                        enabled = !boosterBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Uji akses root · Magisk / SuperSU") }
                    Button(
                        onClick = {
                            scope.launch {
                                boosterBusy = true
                                boosterStatus = if (performanceMode) "Mengembalikan mode normal…" else "Mengaktifkan mode performa…"
                                val result = withContext(Dispatchers.IO) { RootGameBooster.setPerformanceMode(!performanceMode) }
                                result.onSuccess {
                                    performanceMode = it.performanceMode
                                    rootAvailable = it.rootAvailable
                                    boosterStatus = it.message
                                }.onFailure { boosterStatus = "Gagal: ${it.message ?: "perintah root ditolak"}" }
                                boosterBusy = false
                            }
                        },
                        enabled = rootAvailable == true && !boosterBusy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = KumbauColor.Jade, contentColor = KumbauColor.Void)
                    ) {
                        if (boosterBusy) CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                        else Text(if (performanceMode) "Nonaktifkan mode performa" else "Aktifkan mode performa", fontWeight = FontWeight.Bold)
                    }
                    Text("Menggunakan Android fixed-performance mode melalui su. Tidak melakukan overclock atau mengubah tegangan/frekuensi CPU/GPU di luar batas perangkat.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                    Text("Mode ini dapat meningkatkan panas dan konsumsi baterai. Dukungan perintah bergantung pada kernel dan versi Android.", color = KumbauColor.Warn, fontSize = 10.sp)
                    Text("PENTING: akses root Kumbau di Android utama tidak otomatis diteruskan ke aplikasi clone. GameGuardian masih memerlukan integrasi hook proses su di mesin clone; saat ini belum tersedia. Root Virtual hanya emulasi dan tidak dapat menjalankan daemon GameGuardian.", color = KumbauColor.Warn, fontSize = 10.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showBooster = false }) { Text("Selesai") } },
            containerColor = KumbauColor.Surface,
            tonalElevation = 0.dp
        )
    }


    if (showGoogleServices) {
        LaunchedEffect(showGoogleServices) {
            if (showGoogleServices) {
                gmsMessage = "Memeriksa Google Play Services di HP utama…"
                val supported = withContext(Dispatchers.IO) { CloneEngine.googleServicesSupported() }
                val installed = withContext(Dispatchers.IO) { CloneEngine.googleServicesInstalled() }
                gmsSupported = supported
                gmsInstalled = installed
                gmsMessage = when {
                    installed -> "Google Services sudah terpasang di ruang clone."
                    supported -> "Google Play Services tersedia di HP utama dan siap dipasang ke ruang clone."
                    else -> "Google Play Services tidak ditemukan/ tidak aktif di HP utama."
                }
            }
        }
        AlertDialog(
            onDismissRequest = { if (!gmsBusy) showGoogleServices = false },
            title = { Text("Google Services", color = KumbauColor.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("GOOGLE PLAY SERVICES · KUMBAU", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(gmsMessage, color = KumbauColor.TextSecondary, fontSize = 11.sp)
                    Text("Kumbau akan memasang komponen Google yang tersedia pada HP utama ke ruang clone: Google Play Services, Google Services Framework, dan Play Store beserta komponen pendukung yang tersedia.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                    if (gmsBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = KumbauColor.Jade)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = gmsSupported == true && !gmsInstalled && !gmsBusy,
                    onClick = {
                        scope.launch {
                            gmsBusy = true
                            gmsMessage = "Memasang Google Services ke ruang clone…"
                            val result = withContext(Dispatchers.IO) { CloneEngine.installGoogleServices() }
                            gmsBusy = false
                            if (result.isSuccess) {
                                gmsInstalled = true
                                gmsMessage = "Google Services berhasil dipasang. Muat ulang daftar aplikasi clone."
                                onRefresh()
                            } else {
                                gmsMessage = "Gagal memasang: ${result.exceptionOrNull()?.message ?: "kesalahan tidak diketahui"}"
                            }
                        }
                    }
                ) { Text("Pasang") }
            },
            dismissButton = {
                TextButton(onClick = { showGoogleServices = false }) { Text("Tutup") }
            },
            containerColor = KumbauColor.Surface,
            tonalElevation = 0.dp
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Virtual Root Manager", color = KumbauColor.TextPrimary) },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("PENGELOLA RUANG CLONE", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Aplikasi berjalan di ruang Kumbau terpisah. Tampilan grid menyesuaikan lebar layar agar nama dan ikon tidak terpotong.", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                    GlassPanel(Modifier.fillMaxWidth(), corner = 14) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("KUMBAU DAEMON", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("Aktif · layanan internal mesin clone", color = KumbauColor.TextPrimary, fontSize = 12.sp)
                            Text("Daemon ini membantu layanan internal Kumbau. Ini bukan daemon root dan tidak memberi UID 0 ke aplikasi clone.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        }
                    }
                    Text("Clone aplikasi: membuat salinan aplikasi terpasang. Impor APK: memasang satu file APK ke ruang clone. Hapus: menghapus salinan dan datanya, bukan aplikasi asli.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                    Text("STATUS PERANGKAT: NON-ROOT. UID 0 yang ditampilkan di sandbox hanya identitas simulasi [EMULATED], bukan UID 0 Android. Kumbau tidak memperoleh akses kernel, SELinux, atau partisi sistem.", color = KumbauColor.Warn, fontSize = 10.sp)
                    Divider(color = KumbauColor.GlassStroke)
                    Text("LINUX GUEST ROOT · QEMU", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(if (guestRunning) "Guest aktif. UID 0 hanya berlaku di mesin Linux virtual." else "Siapkan runtime QEMU, kernel Image, dan initrd.img sebelum menjalankan guest.", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                    Text(guestStatus, color = KumbauColor.TextTertiary, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(enabled = !guestBusy && !guestRunning, onClick = {
                            guestBusy = true
                            guestStatus = "Menjalankan guest QEMU…"
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { QemuGuest.start(appContext) }
                                guestRunning = QemuGuest.isRunning()
                                guestStatus = result.getOrElse { it.message ?: "Gagal menjalankan guest." }
                                guestBusy = false
                            }
                        }) { Text(if (guestBusy) "Memulai…" else "Jalankan guest") }
                        TextButton(enabled = !guestBusy && guestRunning, onClick = {
                            QemuGuest.stop()
                            guestRunning = false
                            guestStatus = "Guest dihentikan."
                        }) { Text("Hentikan") }
                    }
                    Divider(color = KumbauColor.GlassStroke)
                    Text("GAME BOOSTER", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Game Booster menjalankan mode performa Android melalui akses root asli jika tersedia. Root Virtual hanya emulasi dan tidak menggantikan root perangkat.", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                    Divider(color = KumbauColor.GlassStroke)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("ROOT VIRTUAL · USERSpace", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text(if (virtualRootEnabled) "Aktif · simulasi lokal" else "Nonaktif", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                        }
                        Switch(checked = virtualRootEnabled, onCheckedChange = onToggleVirtualRoot)
                    }
                    Divider(color = KumbauColor.GlassStroke)
                    Text("IZIN VIRTUAL ROOT PER APLIKASI", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Atur izin Virtual Root per aplikasi clone. Ini adalah persetujuan manual Kumbau, bukan dialog permintaan su asli dari game. Hook Runtime.exec dan IPC belum aktif.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                    if (clonedApps.isEmpty()) {
                        Text("Belum ada aplikasi clone.", color = KumbauColor.TextTertiary, fontSize = 11.sp)
                    } else {
                        clonedApps.forEach { app ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(app.label, color = KumbauColor.TextPrimary, fontSize = 12.sp, maxLines = 1)
                                    Text(app.packageName, color = KumbauColor.TextTertiary, fontSize = 9.sp, maxLines = 1)
                                }
                                Switch(
                                    checked = app.packageName in virtualRootGrants,
                                    onCheckedChange = { onToggleRootGrant(app.packageName, it) },
                                    enabled = virtualRootEnabled
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Selesai") } },
            containerColor = KumbauColor.Surface,
            tonalElevation = 0.dp
        )
    }

    pendingRootPermission?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingRootPermission = null },
            title = { Text("Permintaan Izin Root Virtual", color = KumbauColor.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(app.label, color = KumbauColor.Jade, fontWeight = FontWeight.SemiBold)
                    Text("Izinkan aplikasi clone ini memakai perintah sandbox Virtual Root Kumbau. Persetujuan ini tidak memberikan UID 0 Android atau akses kernel.", color = KumbauColor.TextSecondary, fontSize = 12.sp)
                    Text("Hanya izin internal Kumbau. Ini bukan dialog su asli dan belum mengaktifkan hook Runtime.exec untuk menangkap permintaan dari aplikasi clone. Aplikasi tidak memperoleh root perangkat.", color = KumbauColor.Warn, fontSize = 10.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onToggleRootGrant(app.packageName, true)
                    pendingRootPermission = null
                    onLaunch(app.packageName)
                }) { Text("Izinkan Virtual & Buka", color = KumbauColor.Jade) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        pendingRootPermission = null
                        onLaunch(app.packageName)
                    }) { Text("Buka tanpa izin") }
                    TextButton(onClick = { pendingRootPermission = null }) { Text("Batal") }
                }
            },
            containerColor = KumbauColor.Surface,
            tonalElevation = 0.dp
        )
    }

    pendingDelete?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus aplikasi clone?", color = KumbauColor.TextPrimary) },
            text = { Text("Data aplikasi ${app.label} di ruang clone akan ikut dihapus. Aplikasi asli di HP tidak terpengaruh.", color = KumbauColor.TextSecondary) },
            confirmButton = { TextButton(onClick = { pendingDelete = null; onRemove(app.packageName) }) { Text("Hapus", color = KumbauColor.Danger) } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Batal") } },
            containerColor = KumbauColor.Surface,
            tonalElevation = 0.dp
        )
    }

    if (showPicker) {
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Pilih aplikasi", color = KumbauColor.TextPrimary) },
            text = {
                if (availableApps.isEmpty()) {
                    Text("Tidak ada aplikasi yang bisa diklon.", color = KumbauColor.TextSecondary)
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(availableApps, key = { it.packageName }) { app ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    showPicker = false
                                    onClone(app.packageName)
                                }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(app.icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(38.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(app.label, color = KumbauColor.TextPrimary, fontSize = 13.sp)
                                    Text(app.packageName, color = KumbauColor.TextTertiary, fontSize = 9.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPicker = false }) { Text("Tutup") } },
            containerColor = KumbauColor.Surface,
            tonalElevation = 0.dp
        )
    }
}
