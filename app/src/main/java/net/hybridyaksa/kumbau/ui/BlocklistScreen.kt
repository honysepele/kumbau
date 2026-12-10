package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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

data class BlocklistUiState(
    val trackerSources: List<String> = emptyList(),
    val malwareSources: List<String> = emptyList(),
    val updating: Boolean = false,
)

@Composable
fun BlocklistScreen(
    state: BlocklistUiState,
    onUpdateAll: () -> Unit,
    onAddTrackerSource: (String) -> Unit,
    onAddMalwareSource: (String) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 56.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.section_lists),
                    color = KumbauColor.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp
                )
            }
            item {
                SourceListCard(
                    title = stringResource(R.string.section_tracker_lists),
                    iconRes = R.drawable.ic_list,
                    dotColor = KumbauColor.Jade,
                    sources = state.trackerSources,
                    updating = state.updating,
                    onUpdate = onUpdateAll,
                    onAdd = onAddTrackerSource,
                )
            }
            item {
                SourceListCard(
                    title = stringResource(R.string.section_malware_lists),
                    iconRes = R.drawable.ic_alert,
                    dotColor = KumbauColor.Danger,
                    sources = state.malwareSources,
                    updating = state.updating,
                    onUpdate = onUpdateAll,
                    onAdd = onAddMalwareSource,
                )
            }
        }
    }
}

@Composable
private fun SourceListCard(
    title: String,
    iconRes: Int,
    dotColor: Color,
    sources: List<String>,
    updating: Boolean,
    onUpdate: () -> Unit,
    onAdd: (String) -> Unit,
) {
    var newUrl by remember { mutableStateOf("") }

    GlassPanel(Modifier.fillMaxWidth(), corner = 24) {
        Column(Modifier.padding(18.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(iconRes), null, tint = KumbauColor.TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(title, color = KumbauColor.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                }
                IconButton(onClick = onUpdate, enabled = !updating) {
                    if (updating) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = KumbauColor.Jade, strokeWidth = 2.dp)
                    } else {
                        Icon(painterResource(R.drawable.ic_refresh), null, tint = KumbauColor.Jade, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (sources.isEmpty()) {
                Text(stringResource(R.string.logs_empty), color = KumbauColor.TextTertiary, fontSize = 12.sp)
            }
            sources.forEach { url ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
                    Spacer(Modifier.width(10.dp))
                    Text(url, color = KumbauColor.TextSecondary, fontSize = 12.sp, maxLines = 1)
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newUrl,
                    onValueChange = { newUrl = it },
                    placeholder = { Text("https://.../hosts", color = KumbauColor.TextTertiary, fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = KumbauColor.GlassStroke,
                        unfocusedBorderColor = KumbauColor.GlassStrokeSoft,
                        focusedTextColor = KumbauColor.TextPrimary,
                        unfocusedTextColor = KumbauColor.TextPrimary,
                    )
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = {
                    if (newUrl.isNotBlank()) { onAdd(newUrl.trim()); newUrl = "" }
                }) {
                    Icon(painterResource(R.drawable.ic_plus), null, tint = KumbauColor.Jade)
                }
            }
        }
    }
}
