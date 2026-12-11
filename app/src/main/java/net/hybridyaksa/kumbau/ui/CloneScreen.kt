package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Image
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
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(clonedApps, key = { it.packageName }) { app ->
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Image(app.icon.asImageBitmap(), contentDescription = app.label, modifier = Modifier.size(48.dp).clickable(enabled = !busy) { onLaunch(app.packageName) })
                            Text(app.label, color = KumbauColor.TextPrimary, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 12.sp, modifier = Modifier.clickable(enabled = !busy) { onLaunch(app.packageName) })
                            Text("Hapus", color = KumbauColor.Danger, fontSize = 9.sp, modifier = Modifier.clickable(enabled = !busy) { pendingDelete = app })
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
                            Text("Persentase tahapan proses; BlackBox belum menyediakan progres pemasangan per file.", color = KumbauColor.TextTertiary, fontSize = 9.sp, textAlign = TextAlign.Center)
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
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("OPTIMASI PERFORMA ROOT", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        when (rootAvailable) {
                            true -> "Akses root asli terdeteksi. Mode performa Android akan diaktifkan langsung dari dalam Kumbau."
                            false -> "Root asli tidak terdeteksi. Aktifkan Magisk/SuperSU atau solusi root perangkat; Root Virtual Kumbau tidak dapat menggantikannya."
                            null -> "Sedang memeriksa izin root perangkat…"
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
                    ) { Text("Periksa / minta izin root") }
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
                    Text("Izin root ini hanya untuk Kumbau di Android utama. Aplikasi di ruang BlackBox, termasuk GameGuardian, belum menerima root host; daemon GameGuardian tidak dapat dijalankan oleh Root Virtual.", color = KumbauColor.Warn, fontSize = 10.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showBooster = false }) { Text("Selesai") } },
            containerColor = KumbauColor.Surface,
            tonalElevation = 0.dp
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Pengaturan Clone", color = KumbauColor.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("FITUR CLONE", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Jalankan salinan aplikasi di ruang BlackBox terpisah dari aplikasi asli. Data clone dikelola di ruang virtual Kumbau.", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                    Text("Clone aplikasi: membuat salinan aplikasi terpasang. Impor APK: memasang satu file APK ke ruang clone. Hapus: menghapus salinan dan datanya, bukan aplikasi asli.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                    Text("ROOT VIRTUAL hanya emulasi userspace; tidak memberi akses kernel atau root sungguhan ke HP.", color = KumbauColor.Warn, fontSize = 10.sp)
                    Divider(color = KumbauColor.GlassStroke)
                    Text("GAME BOOSTER", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Game Booster menjalankan mode performa Android melalui akses root asli jika tersedia. Root Virtual hanya emulasi dan tidak menggantikan root perangkat.", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                    Divider(color = KumbauColor.GlassStroke)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("ROOT VIRTUAL", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text(if (virtualRootEnabled) "Aktif" else "Nonaktif", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                        }
                        Switch(checked = virtualRootEnabled, onCheckedChange = onToggleVirtualRoot)
                    }
                    Divider(color = KumbauColor.GlassStroke)
                    Text("IZIN ROOT APLIKASI CLONE", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    if (clonedApps.isEmpty()) {
                        Text("Belum ada aplikasi clone.", color = KumbauColor.TextTertiary, fontSize = 11.sp)
                    } else {
                        clonedApps.forEach { app ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(app.label, color = KumbauColor.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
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
