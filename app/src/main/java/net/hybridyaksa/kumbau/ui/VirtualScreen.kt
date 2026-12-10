package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hybridyaksa.kumbau.VirtualAppEntry
import net.hybridyaksa.kumbau.VirtualHostDiagnostics
import net.hybridyaksa.kumbau.toMemoryLabel

@Composable
fun VirtualScreen(files: List<VirtualAppEntry>, host: VirtualHostDiagnostics, onImport: () -> Unit) {
    VoidBackdrop()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("KUMBAU VIRTUAL", color = KumbauColor.Jade, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("Ruang Aplikasi", color = KumbauColor.TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Dibuat oleh hoynsepele", color = KumbauColor.TextSecondary, fontSize = 13.sp)
        }
        GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 24) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("●", color = KumbauColor.Warn, fontSize = 12.sp)
                    Text("MESIN VIRTUAL BELUM AKTIF", color = KumbauColor.Warn, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                }
                Text("Android virtual terisolasi", color = KumbauColor.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("HP asli tetap tanpa root. Daftar di bawah menampilkan paket yang sudah diimpor; pemasangan dan menjalankan aplikasi menunggu mesin virtual.", color = KumbauColor.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Root virtual (su)", color = KumbauColor.TextSecondary, fontSize = 13.sp)
                    Text("Belum tersedia", color = KumbauColor.Warn, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Diagnostik perangkat host", color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text("Data ini dipakai untuk menilai kompatibilitas mesin virtual. Ini bukan bukti bahwa Android tamu sudah berjalan.", color = KumbauColor.TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
                DiagnosticRow("Android host", "Android ${host.androidRelease} • API ${host.apiLevel}")
                DiagnosticRow("Arsitektur", host.supportedAbis.joinToString().ifBlank { "Tidak diketahui" })
                DiagnosticRow("ARM 64-bit", if (host.isArm64) "Didukung perangkat" else "Tidak terdeteksi")
                DiagnosticRow("RAM total", host.totalMemoryMb.toMemoryLabel())
                DiagnosticRow("RAM tersedia", host.availableMemoryMb.toMemoryLabel())
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Aplikasi diimpor", color = KumbauColor.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("${files.size} file", color = KumbauColor.Jade, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Text("APK menampilkan nama aplikasi dan package ID dari metadata. APKS ditampilkan sebagai paket split. File belum dipasang ke Android virtual.", color = KumbauColor.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
            Button(onClick = onImport, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = KumbauColor.Jade, contentColor = Color(0xFF07110F))) {
                Text("＋  Impor APK / APKS", fontWeight = FontWeight.Bold)
            }
            if (files.isEmpty()) {
                GlassPanel(Modifier.fillMaxWidth(), corner = 18) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Belum ada aplikasi", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Pilih file APK atau APKS. Setelah impor, aplikasi akan muncul di daftar ini.", color = KumbauColor.TextTertiary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            } else {
                files.forEach { app ->
                    GlassPanel(Modifier.fillMaxWidth(), corner = 16) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("APK", color = KumbauColor.Jade, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 13.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(app.appName, color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(app.packageName ?: app.fileName, color = KumbauColor.TextSecondary, fontSize = 10.sp, maxLines = 2)
                                Text("${app.format} • Tersimpan, belum dipasang", color = KumbauColor.Warn, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
        GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tahap pengembangan", color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                RoadmapLine("01", "Impor & daftar aplikasi", "Aktif — metadata APK ditampilkan")
                RoadmapLine("02", "Mesin virtual & instalasi aplikasi", "Dalam pengembangan")
                RoadmapLine("03", "Root virtual su / Magisk", "Menunggu mesin dan pengujian")
                RoadmapLine("04", "Kompatibilitas GameGuardian", "Menunggu pengujian aplikasi/game")
            }
        }
        Text("File impor tetap berada di penyimpanan internal Kumbau. Jangan impor APK dari sumber yang tidak tepercaya.", color = KumbauColor.TextTertiary, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun RoadmapLine(number: String, title: String, status: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(number, color = KumbauColor.Jade, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = KumbauColor.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(status, color = KumbauColor.TextTertiary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = KumbauColor.TextSecondary, fontSize = 12.sp)
        Text(value, color = KumbauColor.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
