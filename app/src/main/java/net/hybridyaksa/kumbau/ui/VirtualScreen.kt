package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

@Composable
fun VirtualScreen(files: List<String>, onImport: () -> Unit) {
    VoidBackdrop()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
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
                Text(
                    "Fondasi ruang virtual sedang disiapkan. HP asli tetap tanpa root; aplikasi belum dijalankan di lingkungan virtual.",
                    color = KumbauColor.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Root virtual (su)", color = KumbauColor.TextSecondary, fontSize = 13.sp)
                    Text("Belum tersedia", color = KumbauColor.Warn, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Pustaka instalasi", color = KumbauColor.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("Impor APK/APKS ke penyimpanan privat Kumbau. File hanya disiapkan; belum dipasang atau dijalankan sampai mesin virtual tersedia.", color = KumbauColor.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
            Button(
                onClick = onImport,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KumbauColor.Jade, contentColor = Color(0xFF07110F))
            ) { Text("Impor APK / APKS", fontWeight = FontWeight.Bold) }
            if (files.isEmpty()) {
                GlassPanel(Modifier.fillMaxWidth(), corner = 18) {
                    Text("Belum ada file aplikasi yang diimpor.", color = KumbauColor.TextTertiary, fontSize = 13.sp, modifier = Modifier.padding(18.dp))
                }
            } else {
                files.forEach { file ->
                    GlassPanel(Modifier.fillMaxWidth(), corner = 16) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(file, color = KumbauColor.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("Tersimpan • menunggu mesin virtual", color = KumbauColor.Warn, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tahap pengembangan", color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                RoadmapLine("01", "Impor APK/APKS", "Aktif — simpan file secara privat")
                RoadmapLine("02", "Mesin virtual & clone aplikasi", "Dalam pengembangan")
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
