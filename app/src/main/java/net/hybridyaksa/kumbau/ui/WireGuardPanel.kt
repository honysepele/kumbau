package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
fun WireGuardPanel(
    configured: Boolean,
    connected: Boolean,
    busy: Boolean,
    logs: List<String>,
    onImport: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth(), corner = 22) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("WireGuard VPN", color = KumbauColor.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    connected -> "Tunnel aktif"
                    configured -> "Konfigurasi siap · belum tersambung"
                    else -> "Impor file .conf untuk menyiapkan koneksi"
                },
                color = if (connected) KumbauColor.Jade else KumbauColor.TextSecondary,
                fontSize = 11.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onImport, enabled = !busy) { Text("Impor .conf") }
                if (connected) {
                    Button(onClick = onDisconnect, enabled = !busy) { Text("Putuskan") }
                } else {
                    Button(onClick = onConnect, enabled = configured && !busy) { Text(if (busy) "Memproses…" else "Hubungkan") }
                }
            }
            if (logs.isNotEmpty()) {
                Text("LOG KONEKSI", color = KumbauColor.TextTertiary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                LazyColumn(Modifier.fillMaxWidth().height(112.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(logs) { entry ->
                        Text("• $entry", color = KumbauColor.TextSecondary, fontSize = 10.sp)
                    }
                }
            }
            Text(
                "WireGuard dan DNS Defense adalah mode terpisah. Mengaktifkan salah satu akan mematikan mode VPN lainnya.",
                color = KumbauColor.TextTertiary,
                fontSize = 10.sp
            )
        }
    }
}
