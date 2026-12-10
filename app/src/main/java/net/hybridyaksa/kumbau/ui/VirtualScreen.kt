package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    runtimeStatus: String,
    runtimeCheck: net.hybridyaksa.kumbau.QemuRuntimeCheck?,
    onInstallRuntime: () -> Unit,
    onTestRuntime: () -> Unit,
    onImport: () -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    VoidBackdrop()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("KUMBAU VIRTUAL", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                Text(if (showSettings) "Pengaturan virtual" else "Aplikasi", color = KumbauColor.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { showSettings = !showSettings }, modifier = Modifier.size(46.dp)) {
                Icon(Icons.Outlined.Settings, contentDescription = if (showSettings) "Tutup pengaturan" else "Pengaturan ruang virtual", tint = KumbauColor.Jade, modifier = Modifier.size(27.dp))
            }
        }

        if (showSettings) {
            SettingsVirtualContent(host, runtimeStatus, runtimeCheck, onInstallRuntime, onTestRuntime)
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Aplikasi saya", color = KumbauColor.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("${files.size} aplikasi", color = KumbauColor.TextSecondary, fontSize = 12.sp)
            }
            Button(onClick = onImport, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = KumbauColor.Jade, contentColor = Color(0xFF07110F))) {
                Text("＋  Tambah aplikasi", fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Belum ada aplikasi", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Tekan Tambah aplikasi untuk memilih file APK atau APKS.", color = KumbauColor.TextTertiary, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
            } else {
                files.chunked(4).forEach { appsRow ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        appsRow.forEach { app ->
                            Box(Modifier.weight(1f)) { AppGridItem(app) }
                        }
                        repeat(4 - appsRow.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsVirtualContent(\n    host: VirtualHostDiagnostics,\n    runtimeStatus: String,\n    runtimeCheck: net.hybridyaksa.kumbau.QemuRuntimeCheck?,\n    onInstallRuntime: () -> Unit,\n    onTestRuntime: () -> Unit\n) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 22) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Status mesin virtual", color = KumbauColor.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                StatusLine("Runtime QEMU", if (runtimeCheck?.executable == true) "Berhasil dijalankan" else "Belum terverifikasi")\n                StatusLine("Android Guest", "Belum tersedia")
                StatusLine("Root virtual", "Belum tersedia")
                Text("Runtime QEMU diuji terpisah. Android Guest, instalasi APK di Guest, dan root Guest tetap belum tersedia sampai boot dan uji root berhasil.", color = KumbauColor.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)\n                Button(onClick = onInstallRuntime, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = KumbauColor.Jade, contentColor = Color(0xFF07110F))) { Text("Pilih paket runtime QEMU (.zip)", fontWeight = FontWeight.Bold) }\n                Button(onClick = onTestRuntime, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = KumbauColor.Surface, contentColor = KumbauColor.TextPrimary)) { Text("Uji jalankan QEMU") }\n                Text(runtimeStatus, color = KumbauColor.TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
        GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Text("Kompatibilitas perangkat", color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                DiagnosticRow("Android host", "Android ${host.androidRelease} • API ${host.apiLevel}")
                DiagnosticRow("Arsitektur", host.supportedAbis.joinToString().ifBlank { "Tidak diketahui" })
                DiagnosticRow("ARM 64-bit", if (host.isArm64) "Didukung" else "Tidak terdeteksi")
                DiagnosticRow("RAM total", host.totalMemoryMb.toMemoryLabel())
                DiagnosticRow("RAM tersedia", host.availableMemoryMb.toMemoryLabel())
            }
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = KumbauColor.TextTertiary, fontSize = 11.sp)
        Text(value, color = KumbauColor.Warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = KumbauColor.TextTertiary, fontSize = 11.sp)
        Text(value, color = KumbauColor.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AppGridItem(app: VirtualAppEntry) {
    GlassPanel(Modifier.fillMaxWidth().height(112.dp), corner = 17) {
        Column(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically)) {
            if (app.icon != null) {
                Image(bitmap = app.icon.asImageBitmap(), contentDescription = app.appName, modifier = Modifier.size(43.dp))
            } else {
                Box(Modifier.size(43.dp), contentAlignment = Alignment.Center) {
                    Text(app.appName.take(1).uppercase(), color = KumbauColor.Jade, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(app.appName, color = KumbauColor.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 12.sp)
        }
    }
}
