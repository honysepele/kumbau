package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hybridyaksa.kumbau.scan.AppRisk
import net.hybridyaksa.kumbau.scan.RiskLevel
import net.hybridyaksa.kumbau.scan.ScanResult

/** App risk scan plus an honest summary of what Kumbau does and does not protect. */
@Composable
fun ScanScreen(
    scanning: Boolean,
    result: ScanResult?,
    onScan: () -> Unit,
    onOpenApp: (String) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 56.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { GlassTopBar(title = "Pindai Keamanan") }
            item { PrivacyCard(result?.privateDnsMode) }
            item { ScanCard(scanning, result, onScan) }
            if (result != null) {
                items(result.risks, key = { it.packageName }) { RiskRow(it, onOpenApp) }
            }
        }
    }
}

@Composable
private fun PrivacyCard(privateDnsMode: String?) {
    GlassPanel(Modifier.fillMaxWidth(), corner = 22) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Privasi jaringan", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            val (text, color) = when (privateDnsMode) {
                "hostname" -> "DNS pribadi: aktif dengan nama host. Android akan memakai server itu dan melewati (atau memutus) Kumbau. Matikan di Pengaturan > Jaringan > DNS pribadi." to KumbauColor.Danger
                "opportunistic" -> "DNS pribadi: otomatis. Umumnya aman bersama Kumbau." to KumbauColor.Warn
                "off" -> "DNS pribadi: mati. Baik untuk Kumbau." to KumbauColor.Jade
                else -> "DNS pribadi: belum diperiksa. Jalankan pemindaian." to KumbauColor.TextSecondary
            }
            Text(text, color = color, fontSize = 11.sp)
            Text(
                "Kumbau memblokir domain iklan, pelacak, dan malware, tetapi tidak menyembunyikan alamat IP. " +
                    "Menyembunyikan IP butuh VPN penuh ke server (bukan DNS-only), dan tidak ada aplikasi yang membuat HP aman 100%.",
                color = KumbauColor.TextTertiary,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun ScanCard(scanning: Boolean, result: ScanResult?, onScan: () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 22) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Pindai aplikasi terpasang", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (result != null) {
                val high = result.risks.count { it.level == RiskLevel.HIGH }
                val medium = result.risks.count { it.level == RiskLevel.MEDIUM }
                Text(
                    "${result.scanned} aplikasi diperiksa \u00B7 $high tinggi \u00B7 $medium sedang \u00B7 ${result.risks.size - high - medium} rendah",
                    color = KumbauColor.TextSecondary,
                    fontSize = 11.sp
                )
            }
            Text(
                "Pemindai heuristik: memeriksa sumber pemasangan dan izin berbahaya (aksesibilitas, SMS, pembaca notifikasi, admin perangkat, dll). " +
                    "Ini bukan pengenalan tanda tangan malware: hasil rendah bukan jaminan aman, hasil tinggi berarti perlu dicek. Ketuk aplikasi untuk membuka pengaturannya dan menghapusnya bila perlu.",
                color = KumbauColor.TextTertiary,
                fontSize = 10.sp
            )
            Surface(
                onClick = { if (!scanning) onScan() },
                shape = RoundedCornerShape(18.dp),
                color = KumbauColor.Jade.copy(alpha = if (scanning) 0.10f else 0.24f),
            ) {
                Text(
                    if (scanning) "Memindai\u2026" else "Pindai sekarang",
                    color = KumbauColor.Jade,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp)
                )
            }
        }
    }
}

@Composable
private fun RiskRow(risk: AppRisk, onOpenApp: (String) -> Unit) {
    val accent = when (risk.level) {
        RiskLevel.HIGH -> KumbauColor.Danger
        RiskLevel.MEDIUM -> KumbauColor.Warn
        RiskLevel.LOW -> KumbauColor.Jade
    }
    val label = when (risk.level) {
        RiskLevel.HIGH -> "Tinggi"
        RiskLevel.MEDIUM -> "Sedang"
        RiskLevel.LOW -> "Rendah"
    }
    GlassPanel(Modifier.fillMaxWidth(), corner = 18) {
        Column(
            Modifier.fillMaxWidth().clickable { onOpenApp(risk.packageName) }.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(risk.label, color = KumbauColor.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(risk.packageName, color = KumbauColor.TextTertiary, fontSize = 10.sp, maxLines = 1)
                }
                Surface(shape = RoundedCornerShape(10.dp), color = accent.copy(alpha = 0.18f)) {
                    Text(
                        label,
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            risk.reasons.forEach {
                Text("\u2022 $it", color = KumbauColor.TextSecondary, fontSize = 11.sp)
            }
        }
    }
}
