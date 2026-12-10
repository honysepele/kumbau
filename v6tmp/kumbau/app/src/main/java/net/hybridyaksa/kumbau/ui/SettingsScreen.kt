package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hybridyaksa.kumbau.R

@Composable
fun SettingsScreen(
    onResetStats: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 56.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { GlassTopBar(title = stringResource(R.string.settings_title)) }

            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(interactionSource = interaction, indication = null, onClick = onResetStats)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassIconTile(R.drawable.ic_refresh, KumbauColor.Danger, size = 32.dp, iconSize = 17.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_reset_stats), color = KumbauColor.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                            Text(stringResource(R.string.section_stats), color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        }
                    }
                }
            }

            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 20) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(R.drawable.logo_kumbau),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.app_name), color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(stringResource(R.string.app_version_label), color = KumbauColor.TextTertiary, fontSize = 10.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.by_line), color = KumbauColor.TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
