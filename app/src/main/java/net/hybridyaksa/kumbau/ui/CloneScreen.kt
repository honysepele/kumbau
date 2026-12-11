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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hybridyaksa.kumbau.CloneApp

@Composable
fun CloneScreen(
    clonedApps: List<CloneApp>,
    availableApps: List<CloneApp>,
    busy: Boolean,
    status: String?,
    importProgress: Int?,
    onClone: (String) -> Unit,
    onImportApk: () -> Unit,
    onLaunch: (String) -> Unit,
    onRemove: (String) -> Unit,
    onRefresh: () -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CloneApp?>(null) }
    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        Column(
            Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("KUMBAU", color = KumbauColor.Jade, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Text("Clone aplikasi", color = KumbauColor.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onRefresh) { Text("Muat ulang", color = KumbauColor.Jade) }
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
            if (clonedApps.isEmpty()) {
                GlassPanel(Modifier.fillMaxWidth(), corner = 18) {
                    Column(Modifier.fillMaxWidth().padding(25.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Ruang clone masih kosong", color = KumbauColor.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Pilih aplikasi dari HP atau impor APK untuk membuat salinan terpisah.", color = KumbauColor.TextTertiary, fontSize = 11.sp, textAlign = TextAlign.Center)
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

    if (busy) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Sedang memproses", color = KumbauColor.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = KumbauColor.Jade, modifier = Modifier.align(Alignment.CenterHorizontally))
                    Text(status?.takeIf { it.isNotBlank() } ?: "Memuat ruang clone…", color = KumbauColor.TextSecondary, textAlign = TextAlign.Center)
                    importProgress?.let { progress ->
                        LinearProgressIndicator(progress = { progress.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth(), color = KumbauColor.Jade)
                        Text("$progress%", color = KumbauColor.TextTertiary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {},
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
