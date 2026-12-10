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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
fun VirtualScreen(
    files: List<VirtualAppEntry>,
    host: VirtualHostDiagnostics,
    importProgress: Int?,
    importStatus: String?,
    onImport: () -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    VoidBackdrop()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("KUMBAU VIRTUAL", color = KumbauColor.Jade, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text(if (showSettings) "Pengaturan ruang virtual" else "Aplikasi", color = KumbauColor.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { showSettings = !showSettings }) {
                Text(if (showSettings) "Selesai" else "⚙ Pengaturan", color = KumbauColor.Jade, fontWeight = FontWeight.SemiBold)
            }
        }

        if (showSettings) {
            GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 22) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Status mesin virtual", color = KumbauColor.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    DiagnosticRow("Status", "Belum tersedia")
                    DiagnosticRow("Root virtual (su)", "Belum tersedia")
                    Text("Mesin Android tamu belum terpasang. Karena itu instalasi paket ke ruang virtual dan menjalankan aplikasi belum dapat dilakukan. HP asli tetap tanpa root.", color = KumbauColor.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
            GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Kompatibilitas perangkat", color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    DiagnosticRow("Android host", "Android ${host.androidRelease} • API ${host.apiLevel}")
                    DiagnosticRow("Arsitektur", host.supportedAbis.joinToString().ifBlank { "Tidak diketahui" })
                    DiagnosticRow("ARM 64-bit", if (host.isArm64) "Didukung" else "Tidak terdeteksi")
                    DiagnosticRow("RAM total", host.totalMemoryMb.toMemoryLabel())
                    DiagnosticRow("RAM tersedia", host.availableMemoryMb.toMemoryLabel())
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Aplikasi saya", color = KumbauColor.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("${files.size} aplikasi", color = KumbauColor.TextSecondary, fontSize = 12.sp)
            }

            Button(onClick = onImport, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = KumbauColor.Jade, contentColor = Color(0xFF07110F))) {
                Text("＋  Tambah aplikasi", fontWeight = FontWeight.Bold)
            }

            if (importProgress != null) {
                GlassPanel(Modifier.fillMaxWidth(), corner = 16) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Mengimpor aplikasi", color = KumbauColor.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("$importProgress%", color = KumbauColor.Jade, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(progress = { importProgress / 100f }, modifier = Modifier.fillMaxWidth(), color = KumbauColor.Jade, trackColor = KumbauColor.Surface)
                        Text("Menyalin file APK/APKS…", color = KumbauColor.TextSecondary, fontSize = 11.sp)
                    }
                }
            }
            if (importStatus != null) {
                GlassPanel(Modifier.fillMaxWidth(), corner = 16) {
                    Text(importStatus, Modifier.padding(14.dp), color = KumbauColor.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }

            if (files.isEmpty()) {
                GlassPanel(Modifier.fillMaxWidth(), corner = 18) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Belum ada aplikasi", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Tekan Tambah aplikasi untuk memilih file APK atau APKS.", color = KumbauColor.TextTertiary, fontSize = 12.sp)
                    }
                }
            } else {
                files.forEach { app ->
                    GlassPanel(Modifier.fillMaxWidth(), corner = 17) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("APP", color = KumbauColor.Jade, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(app.appName, color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(app.packageName ?: app.fileName, color = KumbauColor.TextSecondary, fontSize = 10.sp, maxLines = 2)
                                Text("Impor selesai • siap dipasang saat mesin virtual tersedia", color = KumbauColor.Warn, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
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
