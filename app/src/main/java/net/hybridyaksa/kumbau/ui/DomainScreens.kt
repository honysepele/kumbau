package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hybridyaksa.kumbau.R
import net.hybridyaksa.kumbau.data.LogEntry
import net.hybridyaksa.kumbau.data.normalizeSourceUrl
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class DomainRow(val domain: String, val hits: Int, val lastMs: Long)

/** Full-screen page (not a popup) listing blocked or allowed domains, refreshed automatically by the host. */
@Composable
fun DomainListScreen(
    title: String,
    desc: String,
    entries: List<LogEntry>,
    manualBlocked: Set<String>,
    accent: Color,
    showAddButton: Boolean,
    onAdd: (String) -> Unit,
    onBack: () -> Unit,
) {
    val rows = remember(entries) {
        entries.groupBy { it.domain.lowercase() }
            .map { (d, list) -> DomainRow(d, list.size, list.maxOf { it.timestampMs }) }
            .sortedByDescending { it.lastMs }
    }

    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(52.dp))
            GlassTopBar(title = title, onBack = onBack)
            Spacer(Modifier.height(8.dp))
            Text(desc, color = KumbauColor.TextTertiary, fontSize = 11.sp)
            Spacer(Modifier.height(12.dp))

            if (rows.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.logs_empty), color = KumbauColor.TextTertiary, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rows, key = { it.domain }) { row ->
                        DomainRowItem(row, accent, showAddButton, manualBlocked.contains(row.domain), onAdd)
                    }
                }
            }
        }
    }
}

@Composable
private fun DomainRowItem(row: DomainRow, accent: Color, showAdd: Boolean, alreadyBlocked: Boolean, onAdd: (String) -> Unit) {
    GlassPanel(Modifier.fillMaxWidth(), corner = 18) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(row.domain, color = KumbauColor.TextPrimary, fontSize = 13.sp, maxLines = 1)
                Text(
                    stringResource(R.string.domain_hits_fmt, row.hits, formatTime(row.lastMs)),
                    color = KumbauColor.TextTertiary, fontSize = 11.sp
                )
            }
            if (showAdd) {
                Spacer(Modifier.width(8.dp))
                if (alreadyBlocked) {
                    GlassIconTile(R.drawable.ic_check_circle, KumbauColor.Jade, size = 30.dp, iconSize = 16.dp)
                } else {
                    GlassIconButton(R.drawable.ic_plus, { onAdd(row.domain) }, size = 30.dp)
                }
            }
        }
    }
}

data class DomainUiState(
    val trackerSources: List<String> = emptyList(),
    val malwareSources: List<String> = emptyList(),
    val updating: Boolean = false,
    val domainTotal: Int = 0,
)

/** Full-screen "Domain" page: the blocklist sources live here, with a single "+" button to add one. */
@Composable
fun DomainScreen(
    state: DomainUiState,
    onAddTrackerSource: (String) -> Unit,
    onAddMalwareSource: (String) -> Unit,
    onRemoveTrackerSource: (String) -> Unit,
    onRemoveMalwareSource: (String) -> Unit,
    onBack: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 52.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassTopBar(title = stringResource(R.string.domain_title), onBack = onBack) {
                    GlassIconButton(
                        iconRes = if (adding) R.drawable.ic_clear else R.drawable.ic_plus,
                        onClick = { adding = !adding },
                    )
                }
            }
            item {
                Text(
                    if (state.updating) stringResource(R.string.domain_updating)
                    else stringResource(R.string.domain_total_fmt, state.domainTotal),
                    color = KumbauColor.TextTertiary,
                    fontSize = 11.sp
                )
            }
            if (adding) {
                item {
                    AddSourceCard(
                        onAdd = { url, malware ->
                            if (malware) onAddMalwareSource(url) else onAddTrackerSource(url)
                            adding = false
                        }
                    )
                }
            }
            item {
                SourcesCard(
                    title = stringResource(R.string.section_tracker_lists),
                    iconRes = R.drawable.ic_list,
                    accent = KumbauColor.Jade,
                    sources = state.trackerSources,
                    onRemove = onRemoveTrackerSource,
                )
            }
            item {
                SourcesCard(
                    title = stringResource(R.string.section_malware_lists),
                    iconRes = R.drawable.ic_alert,
                    accent = KumbauColor.Danger,
                    sources = state.malwareSources,
                    onRemove = onRemoveMalwareSource,
                )
            }
        }
    }
}

@Composable
private fun SourcesCard(title: String, iconRes: Int, accent: Color, sources: List<String>, onRemove: (String) -> Unit) {
    var pendingRemoval by remember { mutableStateOf<String?>(null) }
    GlassPanel(Modifier.fillMaxWidth(), corner = 26) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconTile(iconRes, accent, size = 30.dp, iconSize = 16.dp)
                Spacer(Modifier.width(12.dp))
                Text(title, color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(10.dp))
            if (sources.none { it.isNotBlank() }) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    GlassIconTile(R.drawable.ic_list, KumbauColor.TextTertiary, size = 40.dp, iconSize = 20.dp)
                    Text("Belum ada daftar domain", color = KumbauColor.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("Tekan + untuk menambahkan sumber blokir.", color = KumbauColor.TextTertiary, fontSize = 11.sp)
                }
            } else {
                sources.filter { it.isNotBlank() }.sorted().forEach { url ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(url, color = KumbauColor.TextSecondary, fontSize = 11.sp, maxLines = 2,
                            modifier = Modifier.weight(1f).padding(end = 8.dp))
                        GlassIconButton(R.drawable.ic_clear, { pendingRemoval = url }, size = 30.dp)
                    }
                }
            }
        }
    }
    pendingRemoval?.let { url ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text("Hapus sumber domain?", color = KumbauColor.TextPrimary) },
            text = { Text(url, color = KumbauColor.TextSecondary) },
            confirmButton = {
                TextButton(onClick = { onRemove(url); pendingRemoval = null }) {
                    Text("Hapus", color = KumbauColor.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) { Text("Batal") }
            },
            containerColor = KumbauColor.Surface,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 0.dp,
        )
    }
}

@Composable
private fun AddSourceCard(onAdd: (url: String, malware: Boolean) -> Unit) {
    var url by remember { mutableStateOf("") }
    var malware by remember { mutableStateOf(false) }

    GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 26) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KindChip(stringResource(R.string.kind_tracker), !malware, KumbauColor.Jade) { malware = false }
                KindChip(stringResource(R.string.kind_malware), malware, KumbauColor.Danger) { malware = true }
            }
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                placeholder = { Text("https://.../hosts", color = KumbauColor.TextTertiary, fontSize = 12.sp) },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = KumbauColor.GlassStroke,
                    unfocusedBorderColor = KumbauColor.GlassStrokeSoft,
                    focusedTextColor = KumbauColor.TextPrimary,
                    unfocusedTextColor = KumbauColor.TextPrimary,
                )
            )
            // The link is always added as typed (trimmed, https:// prepended when no scheme).
            // There is no pre-check: a broken link is simply skipped when the lists refresh.
            val canAdd = url.isNotBlank()
            Surface(
                onClick = { if (canAdd) onAdd(normalizeSourceUrl(url), malware) },
                enabled = canAdd,
                shape = RoundedCornerShape(18.dp),
                color = if (canAdd) KumbauColor.Jade.copy(alpha = 0.24f) else KumbauColor.GlassFill,
            ) {
                Text(
                    stringResource(R.string.btn_add),
                    color = if (canAdd) KumbauColor.Jade else KumbauColor.TextTertiary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp)
                )
            }
        }
    }
}

@Composable
private fun KindChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
    ) {
        Text(
            label,
            color = if (selected) accent else KumbauColor.TextTertiary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale("id", "ID"))
private fun formatTime(ms: Long): String = timeFormatter.format(Date(ms))
