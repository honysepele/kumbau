package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    Box(Modifier.fillMaxSize()) {
        VoidBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 56.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.settings_title),
                    color = KumbauColor.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp
                )
            }

            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 24) {
                    Column(Modifier.padding(18.dp)) {
                        Text(stringResource(R.string.section_stats), color = KumbauColor.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            onClick = onResetStats,
                            shape = RoundedCornerShape(14.dp),
                            color = KumbauColor.Danger.copy(alpha = 0.12f),
                        ) {
                            Text(
                                stringResource(R.string.settings_reset_stats),
                                color = KumbauColor.Danger,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            item {
                GlassPanel(Modifier.fillMaxWidth(), corner = 24) {
                    Column(
                        Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(R.drawable.logo_kumbau),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.app_name), color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(stringResource(R.string.app_version_label), color = KumbauColor.TextTertiary, fontSize = 11.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.by_line), color = KumbauColor.TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
