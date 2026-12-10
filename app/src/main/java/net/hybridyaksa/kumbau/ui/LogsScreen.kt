package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hybridyaksa.kumbau.R
import net.hybridyaksa.kumbau.data.LogCategory
import net.hybridyaksa.kumbau.data.LogEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen(
    networkLogs: List<LogEntry>,
    malwareLogs: List<LogEntry>,
    onRefresh: () -> Unit,
    onClear: () -> Unit,
) {
    var tab by remember { mutableStateOf(LogCategory.TRACKER) }

    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(56.dp))
            Text(
                stringResource(R.string.logs_title),
                color = KumbauColor.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp
            )
            Spacer(Modifier.height(16.dp))

            SegmentedSwitch(
                selected = tab,
                onSelect = { tab = it },
                onRefresh = onRefresh,
                onClear = onClear,
            )

            Spacer(Modifier.height(8.dp))
            Text(
                if (tab == LogCategory.TRACKER) stringResource(R.string.logs_network_desc)
                else stringResource(R.string.logs_malware_desc),
                color = KumbauColor.TextTertiary,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(12.dp))

            val entries = if (tab == LogCategory.TRACKER) networkLogs else malwareLogs

            if (entries.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.logs_empty), color = KumbauColor.TextTertiary, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries) { entry -> LogRow(entry) }
                }
            }
        }
    }
}

@Composable
private fun SegmentedSwitch(
    selected: LogCategory,
    onSelect: (LogCategory) -> Unit,
    onRefresh: () -> Unit,
    onClear: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GlassPanel(Modifier.weight(1f), corner = 16) {
            Row(Modifier.padding(4.dp)) {
                SegmentButton(
                    Modifier.weight(1f),
                    label = stringResource(R.string.logs_tab_network),
                    accent = KumbauColor.Jade,
                    isSelected = selected == LogCategory.TRACKER,
                    onClick = { onSelect(LogCategory.TRACKER) }
                )
                SegmentButton(
                    Modifier.weight(1f),
                    label = stringResource(R.string.logs_tab_malware),
                    accent = KumbauColor.Danger,
                    isSelected = selected == LogCategory.MALWARE,
                    onClick = { onSelect(LogCategory.MALWARE) }
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        GlassIconButton(R.drawable.ic_refresh, onRefresh, size = 34.dp)
        Spacer(Modifier.width(6.dp))
        GlassIconButton(R.drawable.ic_clear, onClear, tint = KumbauColor.TextSecondary, size = 34.dp)
    }
}

@Composable
private fun SegmentButton(modifier: Modifier, label: String, accent: Color, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) accent.copy(alpha = 0.18f) else Color.Transparent,
    ) {
        Text(
            label,
            color = if (isSelected) accent else KumbauColor.TextTertiary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
        )
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    val accent = if (entry.category == LogCategory.MALWARE) KumbauColor.Danger else KumbauColor.Jade
    GlassPanel(Modifier.fillMaxWidth(), corner = 16) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(entry.domain, color = KumbauColor.TextPrimary, fontSize = 12.sp, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(formatTime(entry.timestampMs), color = KumbauColor.TextTertiary, fontSize = 11.sp)
            }
            Spacer(Modifier.width(8.dp))
            if (entry.category == LogCategory.MALWARE) {
                Icon(painterResource(R.drawable.ic_alert), contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            } else {
                // Image logo replaces the old shield-check glyph.
                Image(painterResource(R.drawable.logo_kumbau), contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

private val timeFormatter = SimpleDateFormat("HH:mm:ss, dd MMM", Locale("id", "ID"))
private fun formatTime(ms: Long): String = timeFormatter.format(Date(ms))
