package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun YaksaProxyPanel(
    configured: Boolean,
    endpoint: String,
    logs: List<String>,
    busy: Boolean,
    onImport: () -> Unit,
    onTest: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth(), corner = 22) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("HYBRID YAKSA PROXY", color = KumbauColor.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(if (configured) "Profil terimpor · $endpoint" else "Impor profil .cof dari Termux Yaksa",
                color = if (configured) KumbauColor.Jade else KumbauColor.TextSecondary, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onImport, enabled = !busy) { Text("Impor .cof") }
                Button(onClick = onTest, enabled = configured && !busy) { Text(if (busy) "Menguji…" else "Tes proxy") }
            }
            Text("HTTP Proxy untuk aplikasi/jaringan yang mendukung proxy. Ini bukan tunnel VPN Android dan tidak mengalihkan otomatis trafik game atau semua aplikasi.",
                color = KumbauColor.TextTertiary, fontSize = 10.sp)
            Text("STATUS PROFIL", color = KumbauColor.TextTertiary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(logs) { line -> Text("• $line", color = KumbauColor.TextSecondary, fontSize = 10.sp) }
            }
        }
    }
}
