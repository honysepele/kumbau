package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import net.hybridyaksa.kumbau.R

enum class HomeRoute { MAIN, BLOCKED, ALLOWED, DOMAIN }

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
    onToggleProtection: () -> Unit,
    onOpen: (HomeRoute) -> Unit,
    wireGuardConfigured: Boolean,
    wireGuardConnected: Boolean,
    wireGuardBusy: Boolean,
    wireGuardLogs: List<String>,
    onImportWireGuard: () -> Unit,
    onConnectWireGuard: () -> Unit,
    onDisconnectWireGuard: () -> Unit,
    yaksaConfigured: Boolean,
    yaksaEndpoint: String,
    yaksaLogs: List<String>,
    yaksaBusy: Boolean,
    onImportYaksa: () -> Unit,
    onTestYaksa: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 56.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { HeaderBlock() }
            item { StatusCard(state.protecting, state.malwareBlocked, onToggleProtection) }
            item {
                StatsRow(
                    blocked = state.blocked,
                    allowed = state.allowed,
                    domainTotal = state.domainTotal,
                    onOpen = onOpen,
                )
            }
            item {
                YaksaProxyPanel(
                    configured = yaksaConfigured,
                    endpoint = yaksaEndpoint,
                    logs = yaksaLogs,
                    busy = yaksaBusy,
                    onImport = onImportYaksa,
                    onTest = onTestYaksa,
                )
            }
            item {
                WireGuardPanel(
                    configured = wireGuardConfigured,
                    connected = wireGuardConnected,
                    busy = wireGuardBusy,
                    logs = wireGuardLogs,
                    onImport = onImportWireGuard,
                    onConnect = onConnectWireGuard,
                    onDisconnect = onDisconnectWireGuard,
                )
            }
        }
    }
}

@Composable
private fun HeaderBlock() {
    Column {
        Text(
            stringResource(R.string.app_name),
            color = KumbauColor.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp
        )
        Spacer(Modifier.height(3.dp))
        Text(stringResource(R.string.tagline), color = KumbauColor.TextSecondary, fontSize = 11.sp)
    }
}

@Composable
private fun StatusCard(protecting: Boolean, malwareBlocked: Long, onToggle: () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 26) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(8.dp).clip(CircleShape)
                        .background(if (protecting) KumbauColor.Jade else KumbauColor.Off)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (protecting) stringResource(R.string.status_protected)
                    else stringResource(R.string.status_unprotected),
                    color = KumbauColor.TextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
                if (malwareBlocked > 0) {
                    Spacer(Modifier.width(10.dp))
                    Surface(shape = RoundedCornerShape(10.dp), color = KumbauColor.Danger.copy(alpha = 0.18f)) {
                        Text(
                            "$malwareBlocked ancaman",
                            color = KumbauColor.Danger,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_kumbau),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(48.dp)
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
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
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
    onOpen: (HomeRoute) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatCell(Modifier.weight(1f).fillMaxHeight(), stringResource(R.string.stat_blocked), blocked.toString(), KumbauColor.Jade, R.drawable.ic_block) { onOpen(HomeRoute.BLOCKED) }
        StatCell(Modifier.weight(1f).fillMaxHeight(), stringResource(R.string.stat_allowed), allowed.toString(), KumbauColor.Violet, R.drawable.ic_check_circle) { onOpen(HomeRoute.ALLOWED) }
        StatCell(Modifier.weight(1f).fillMaxHeight(), stringResource(R.string.stat_domains), domainTotal.toString(), KumbauColor.Warn, R.drawable.ic_globe) { onOpen(HomeRoute.DOMAIN) }
    }
}

@Composable
private fun StatCell(modifier: Modifier, label: String, value: String, accent: Color, iconRes: Int, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    GlassPanel(modifier, corner = 20) {
        Column(
            Modifier.fillMaxHeight()
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                GlassIconTile(iconRes, accent, size = 30.dp, iconSize = 17.dp)
                Icon(painterResource(R.drawable.ic_chevron_right), null, tint = KumbauColor.TextTertiary, modifier = Modifier.size(13.dp))
            }
            Column {
                Text(value, color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, maxLines = 1)
                Text(label, color = KumbauColor.TextTertiary, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}
