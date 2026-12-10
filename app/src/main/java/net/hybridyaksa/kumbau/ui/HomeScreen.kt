package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import net.hybridyaksa.kumbau.R
import net.hybridyaksa.kumbau.data.LogCategory
import net.hybridyaksa.kumbau.data.LogEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HomeUiState(
    val protecting: Boolean = false,
    val blocked: Long = 0,
    val allowed: Long = 0,
    val malwareBlocked: Long = 0,
    val domainTotal: Int = 0,
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    recentBlocked: List<LogEntry>,
    recentAllowed: List<LogEntry>,
    manualBlocked: Set<String>,
    onToggleProtection: () -> Unit,
    onRequestBlockedList: () -> Unit,
    onRequestAllowedList: () -> Unit,
    onAddManualBlock: (String) -> Unit,
) {
    var sheet by remember { mutableStateOf<LogCategory?>(null) }

    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 56.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { HeaderBlock() }
            item { StatusCard(state.protecting, state.malwareBlocked, onToggleProtection) }
            item {
                StatsRow(
                    blocked = state.blocked,
                    allowed = state.allowed,
                    domainTotal = state.domainTotal,
                    onClickBlocked = { onRequestBlockedList(); sheet = LogCategory.TRACKER },
                    onClickAllowed = { onRequestAllowedList(); sheet = LogCategory.ALLOWED },
                )
            }
        }
    }

    when (sheet) {
        LogCategory.TRACKER -> DomainListDialog(
            title = stringResource(R.string.stat_blocked),
            entries = recentBlocked,
            manualBlocked = manualBlocked,
            showAddButton = false,
            onAdd = {},
            onDismiss = { sheet = null },
        )
        LogCategory.ALLOWED -> DomainListDialog(
            title = stringResource(R.string.stat_allowed),
            entries = recentAllowed,
            manualBlocked = manualBlocked,
            showAddButton = true,
            onAdd = onAddManualBlock,
            onDismiss = { sheet = null },
        )
        else -> Unit
    }
}

@Composable
private fun HeaderBlock() {
    Column {
        Text(
            stringResource(R.string.app_name),
            color = KumbauColor.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 26.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.tagline), color = KumbauColor.TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun StatusCard(protecting: Boolean, malwareBlocked: Long, onToggle: () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 28) {
        Column(Modifier.padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(10.dp).clip(CircleShape)
                        .background(if (protecting) KumbauColor.Jade else KumbauColor.Off)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (protecting) stringResource(R.string.status_protected)
                    else stringResource(R.string.status_unprotected),
                    color = KumbauColor.TextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                )
                if (malwareBlocked > 0) {
                    Spacer(Modifier.width(10.dp))
                    Surface(shape = RoundedCornerShape(10.dp), color = KumbauColor.Danger.copy(alpha = 0.18f)) {
                        Text(
                            "$malwareBlocked ancaman",
                            color = KumbauColor.Danger,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Real logo image — the "shiny" app mark — instead of a flat vector glyph.
                Image(
                    painter = painterResource(R.drawable.logo_kumbau),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(52.dp)
                )

                Surface(
                    onClick = onToggle,
                    shape = RoundedCornerShape(18.dp),
                    color = if (protecting) KumbauColor.Jade.copy(alpha = 0.18f) else KumbauColor.GlassFillStrong,
                ) {
                    Text(
                        if (protecting) stringResource(R.string.action_stop)
                        else stringResource(R.string.action_start),
                        color = if (protecting) KumbauColor.Jade else KumbauColor.TextPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsRow(
    blocked: Long,
    allowed: Long,
    domainTotal: Int,
    onClickBlocked: () -> Unit,
    onClickAllowed: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCell(Modifier.weight(1f).fillMaxHeight(), stringResource(R.string.stat_blocked), blocked.toString(), KumbauColor.Jade, R.drawable.ic_block, onClickBlocked)
        StatCell(Modifier.weight(1f).fillMaxHeight(), stringResource(R.string.stat_allowed), allowed.toString(), KumbauColor.Violet, R.drawable.ic_check_circle, onClickAllowed)
        StatCell(Modifier.weight(1f).fillMaxHeight(), stringResource(R.string.stat_domains), domainTotal.toString(), KumbauColor.TextSecondary, R.drawable.ic_globe, null)
    }
}

@Composable
private fun StatCell(modifier: Modifier, label: String, value: String, accent: Color, iconRes: Int, onClick: (() -> Unit)?) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val cellModifier = if (onClick != null) {
        Modifier
            .fillMaxHeight()
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(14.dp)
    } else {
        Modifier.fillMaxHeight().padding(14.dp)
    }
    GlassPanel(modifier, corner = 20) {
        Column(cellModifier, verticalArrangement = Arrangement.SpaceBetween) {
            Icon(painterResource(iconRes), contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Column {
                Text(value, color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, maxLines = 1)
                Text(label, color = KumbauColor.TextTertiary, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun DomainListDialog(
    title: String,
    entries: List<LogEntry>,
    manualBlocked: Set<String>,
    showAddButton: Boolean,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 24) {
            Column(Modifier.padding(18.dp).heightIn(max = 460.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    IconButton(onClick = onDismiss) {
                        Icon(painterResource(R.drawable.ic_clear), null, tint = KumbauColor.TextTertiary, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (entries.isEmpty()) {
                    Text(stringResource(R.string.logs_empty), color = KumbauColor.TextTertiary, fontSize = 12.sp)
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(entries) { entry ->
                            val alreadyManual = manualBlocked.contains(entry.domain.lowercase())
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.domain, color = KumbauColor.TextSecondary, fontSize = 12.sp, maxLines = 1)
                                    Text(formatTime(entry.timestampMs), color = KumbauColor.TextTertiary, fontSize = 10.sp)
                                }
                                if (showAddButton) {
                                    if (alreadyManual) {
                                        Icon(painterResource(R.drawable.ic_check_circle), null, tint = KumbauColor.Jade, modifier = Modifier.size(16.dp))
                                    } else {
                                        IconButton(onClick = { onAdd(entry.domain) }, modifier = Modifier.size(28.dp)) {
                                            Icon(painterResource(R.drawable.ic_plus), null, tint = KumbauColor.Jade, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale("id", "ID"))
private fun formatTime(ms: Long): String = timeFormatter.format(Date(ms))
