package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.hybridyaksa.kumbau.R
import java.io.File

@Composable
fun SettingsScreen(
    onResetStats: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    superuserStatus: String,
    onConnectSuperuser: () -> Unit,
    virtualRootStatus: String,
    onInitializeVirtualRoot: () -> Unit,
) {
    val context = LocalContext.current
    var memoryUsed by remember { mutableLongStateOf(0L) }
    var memoryMax by remember { mutableLongStateOf(0L) }
    var temporaryBytes by remember { mutableLongStateOf(0L) }
    var cleanupMessage by remember { mutableStateOf<String?>(null) }

    fun folderBytes(file: File): Long =
        if (!file.exists()) 0L else if (file.isFile) file.length()
        else file.listFiles()?.sumOf(::folderBytes) ?: 0L

    LaunchedEffect(Unit) {
        while (true) {
            val runtime = Runtime.getRuntime()
            memoryUsed = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
            memoryMax = runtime.maxMemory().coerceAtLeast(1L)
            temporaryBytes = folderBytes(File(context.filesDir, "clone-imports")) + folderBytes(context.cacheDir)
            delay(2000)
        }
    }

    fun formatMb(bytes: Long) = "${bytes / (1024 * 1024)} MB"

    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 56.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { GlassTopBar(title = stringResource(R.string.settings_title)) }
            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Live memory", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("RAM proses Kumbau: ${formatMb(memoryUsed)} / ${formatMb(memoryMax)}", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                        LinearProgressIndicator(
                            progress = (memoryUsed.toFloat() / memoryMax.coerceAtLeast(1L)).coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth(),
                            color = KumbauColor.Jade
                        )
                        Text("Cache + file impor sementara: ${formatMb(temporaryBytes)}", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                        Text("Angka diperbarui otomatis setiap 2 detik. RAM adalah pemakaian proses, bukan total RAM perangkat.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        Text("Bersihkan cache sementara", color = KumbauColor.Jade, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable {
                            val cache = context.cacheDir
                            val removed = cache.listFiles()?.sumOf { file -> if (file.isDirectory) { val size = folderBytes(file); file.deleteRecursively(); size } else { val size = file.length(); file.delete(); size } } ?: 0L
                            val imports = File(context.filesDir, "clone-imports")
                            val importBytes = folderBytes(imports)
                            imports.deleteRecursively()
                            cleanupMessage = "Cache sementara dibersihkan: ${formatMb(removed + importBytes)}. Data aplikasi clone tidak dihapus."
                        })
                        cleanupMessage?.let { Text(it, color = KumbauColor.TextSecondary, fontSize = 10.sp) }
                    }
                }
            }

            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Virtual Root Engine (Eksperimental)", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Sandbox userspace dengan perintah terbatas untuk pengujian internal Kumbau. Belum terhubung sebagai penyedia su untuk aplikasi BlackBox.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        Text(virtualRootStatus, color = KumbauColor.TextSecondary, fontSize = 11.sp)
                        Text("Inisialisasi dan uji sandbox", color = KumbauColor.Jade, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable(onClick = onInitializeVirtualRoot))
                        Text("Identitas root yang ditampilkan hanya simulasi. Tidak mengubah UID Android, tidak menjalankan perintah host, dan tidak memberi hak istimewa nyata kepada aplikasi clone.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                    }
                }
            }

            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Layanan SuperSU / Superuser", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Koneksi opsional ke layanan su pada Android utama. Tombol ini dapat memunculkan dialog izin dari SuperSU atau Magisk.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        Text(superuserStatus, color = KumbauColor.TextSecondary, fontSize = 11.sp)
                        Text("Hubungkan / periksa akses root", color = KumbauColor.Jade, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable(onClick = onConnectSuperuser))
                        Text("Catatan: akses ini hanya untuk host yang memang sudah root. Tidak memberi root virtual kepada aplikasi clone dan tidak me-root perangkat.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                    }
                }
            }
            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Izin Android", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Kumbau meminta izin sesuai fungsi. Izin notifikasi tidak dimunculkan otomatis saat aplikasi dibuka.", color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        ActionRow("Izinkan notifikasi", "Untuk status perlindungan VPN", onRequestNotificationPermission)
                        ActionRow("Pengaturan izin aplikasi", "Kelola izin Android dari halaman sistem", onOpenAppSettings)
                    }
                }
            }
            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onResetStats).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassIconTile(R.drawable.ic_refresh, KumbauColor.Danger, size = 32.dp, iconSize = 17.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_reset_stats), color = KumbauColor.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                            Text(stringResource(R.string.section_stats), color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        }
                    }
                }
            }
            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(painter = painterResource(R.drawable.logo_kumbau), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.app_name), color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(stringResource(R.string.app_version_label), color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.by_line), color = KumbauColor.TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 5.dp)) {
        Text(title, color = KumbauColor.Jade, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(subtitle, color = KumbauColor.TextTertiary, fontSize = 10.sp)
    }
}
