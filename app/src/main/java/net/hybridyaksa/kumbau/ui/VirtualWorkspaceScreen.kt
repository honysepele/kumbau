package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class WorkspaceMode { CLONE, ANDROID_GUEST }

/** Keeps the existing BlackBox Clone workspace and provides a separate Android Guest view. */
@Composable
fun VirtualWorkspaceScreen(
    mode: WorkspaceMode,
    onModeChange: (WorkspaceMode) -> Unit,
    cloneContent: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (mode == WorkspaceMode.CLONE) {
                Button(
                    onClick = { onModeChange(WorkspaceMode.CLONE) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KumbauColor.Jade,
                        contentColor = KumbauColor.Void
                    )
                ) { Text("Clone", fontWeight = FontWeight.Bold) }
            } else {
                OutlinedButton(onClick = { onModeChange(WorkspaceMode.CLONE) }, modifier = Modifier.weight(1f)) {
                    Text("Clone", color = KumbauColor.TextPrimary)
                }
            }
            if (mode == WorkspaceMode.ANDROID_GUEST) {
                Button(
                    onClick = { onModeChange(WorkspaceMode.ANDROID_GUEST) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KumbauColor.Jade,
                        contentColor = KumbauColor.Void
                    )
                ) { Text("Android Guest", fontWeight = FontWeight.Bold) }
            } else {
                OutlinedButton(onClick = { onModeChange(WorkspaceMode.ANDROID_GUEST) }, modifier = Modifier.weight(1f)) {
                    Text("Android Guest", color = KumbauColor.TextPrimary)
                }
            }
        }
        when (mode) {
            WorkspaceMode.CLONE -> cloneContent()
            WorkspaceMode.ANDROID_GUEST -> AndroidGuestStatusScreen()
        }
    }
}

@Composable
private fun AndroidGuestStatusScreen() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("ANDROID GUEST", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
        Text("Android virtual di dalam Kumbau", color = KumbauColor.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        GlassPanel(Modifier.fillMaxWidth(), corner = 18) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("BELUM SIAP BOOT", color = KumbauColor.Warn, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Mode ini disiapkan terpisah dari Clone. Runtime QEMU dan image Android ARM64 lengkap belum berhasil boot di perangkat, jadi Kumbau belum menampilkan status guest aktif atau tombol mulai palsu.",
                    color = KumbauColor.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
        Text("Yang tetap tersedia", color = KumbauColor.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text("• Kernel dan partisi milik guest (terpisah dari HP utama)\n• Penyimpanan guest persisten\n• Tampilan guest tertanam di Kumbau\n• Root guest dan izin per aplikasi setelah broker siap", color = KumbauColor.TextSecondary, fontSize = 11.sp)
        Spacer(Modifier.height(2.dp))
        Text("Beralih kembali ke tab Clone kapan saja. Daftar dan data clone tidak dihapus.", color = KumbauColor.Jade, fontSize = 11.sp)
    }
}
