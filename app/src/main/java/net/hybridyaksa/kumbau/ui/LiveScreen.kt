package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.hybridyaksa.kumbau.R
import net.hybridyaksa.kumbau.data.LiveMonitor
import net.hybridyaksa.kumbau.data.LogCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Real-time DNS feed: every lookup the VPN sees, newest first, refreshed twice a second. */
@Composable
fun LiveScreen(
    protecting: Boolean,
    overlayEnabled: Boolean,
    onToggleOverlay: (Boolean) -> Unit,
) {
    var filter by remember { mutableStateOf<LogCategory?>(null) }
    var paused by remember { mutableStateOf(false) }
    var events by remember { mutableStateOf<List<LiveMonitor.Event>>(emptyList()) }
    var totals by remember { mutableStateOf(Triple(0L, 0L, 0L)) }
    var qps by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(filter, paused) {
        while (true) {
            if (!paused) events = LiveMonitor.snapshot(200, filter)
            totals = LiveMonitor.totals()
            qps = LiveMonitor.queriesPerSecond()
            delay(500)
        }
    }

    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 56.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { GlassTopBar(title = "Log Live") }

            item {
                GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 22) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Stat("Diblokir", totals.first.toString(), KumbauColor.Jade)
                            Stat("Ancaman", totals.second.toString(), KumbauColor.Danger)
                            Stat("Diizinkan", totals.third.toString(), KumbauColor.Violet)
                            Stat("Query/dtk", String.format(Locale.US, "%.1f", qps), KumbauColor.Warn)
                        }
                        Text(
                            if (protecting) "Menampilkan sesi VPN saat ini."
                            else "Proteksi mati. Aktifkan di Beranda untuk melihat lalu lintas DNS.",
                            color = KumbauColor.TextTertiary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Jendela melayang", color = KumbauColor.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Tetap tampil di atas aplikasi lain, bahkan setelah Kumbau ditutup. Aktif selama proteksi menyala.",
                                color = KumbauColor.TextTertiary,
                                fontSize = 10.sp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = overlayEnabled,
                            onCheckedChange = onToggleOverlay,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = KumbauColor.Jade.copy(alpha = 0.6f),
                                checkedThumbColor = Color.White,
                            )
                        )
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("Semua", filter == null, KumbauColor.TextPrimary) { filter = null }
                        Pill("Blokir", filter == LogCategory.TRACKER, KumbauColor.Jade) { filter = LogCategory.TRACKER }
                        Pill("Ancaman", filter == LogCategory.MALWARE, KumbauColor.Danger) { filter = LogCategory.MALWARE }
                        Pill("Izin", filter == LogCategory.ALLOWED, KumbauColor.Violet) { filter = LogCategory.ALLOWED }
                    }
                    GlassIconButton(
                        if (paused) R.drawable.ic_refresh else R.drawable.ic_check_circle,
                        { paused = !paused },
                        tint = if (paused) KumbauColor.Warn else KumbauColor.Jade,
                        size = 32.dp,
                    )
                    Spacer(Modifier.width(6.dp))
                    GlassIconButton(
                        R.drawable.ic_clear,
                        { LiveMonitor.clearEvents(); events = emptyList() },
                        tint = KumbauColor.TextSecondary,
                        size = 32.dp,
                    )
                }
            }

            if (events.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 28.dp), contentAlignment = Alignment.Center) {
                        Text("Belum ada lalu lintas DNS", color = KumbauColor.TextTertiary, fontSize = 13.sp)
                    }
                }
            } else {
                items(events) { LiveRow(it) }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, accent: Color) {
    Column {
        Text(value, color = accent, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1)
        Text(label, color = KumbauColor.TextTertiary, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
    ) {
        Text(
            label,
            color = if (selected) accent else KumbauColor.TextTertiary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

private val rowTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

@Composable
private fun LiveRow(e: LiveMonitor.Event) {
    val accent = when (e.category) {
        LogCategory.TRACKER -> KumbauColor.Jade
        LogCategory.MALWARE -> KumbauColor.Danger
        LogCategory.ALLOWED -> KumbauColor.Violet
    }
    GlassPanel(Modifier.fillMaxWidth(), corner = 14) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(10.dp))
            Text(e.domain, color = KumbauColor.TextPrimary, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(rowTime.format(Date(e.timeMs)), color = KumbauColor.TextTertiary, fontSize = 10.sp)
        }
    }
}
