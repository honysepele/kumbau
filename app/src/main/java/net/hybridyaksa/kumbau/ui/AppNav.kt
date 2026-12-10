package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hybridyaksa.kumbau.R

enum class AppTab(val iconRes: Int, val iconFillRes: Int, val labelRes: Int) {
    HOME(R.drawable.ic_home, R.drawable.ic_home_fill, R.string.tab_home),
    VIRTUAL(R.drawable.ic_list, R.drawable.ic_list, R.string.tab_apps),
    LOGS(R.drawable.ic_log, R.drawable.ic_log_fill, R.string.tab_logs),
    SETTINGS(R.drawable.ic_settings, R.drawable.ic_settings_fill, R.string.tab_settings),
}

/** Floating iOS-glass tab bar. */
@Composable
fun KumbauBottomNav(current: AppTab, onSelect: (AppTab) -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 10.dp)) {
        GlassPanel(Modifier.fillMaxWidth(), strong = true, corner = 28) {
            Row(
                Modifier.fillMaxWidth().padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppTab.entries.forEach { tab ->
                    NavItem(tab, selected = current == tab, onClick = { onSelect(tab) })
                }
            }
        }
    }
}

@Composable
private fun RowScope.NavItem(tab: AppTab, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(22.dp)
    val color = if (selected) KumbauColor.Jade else KumbauColor.TextTertiary
    Column(
        Modifier
            .weight(1f)
            .clip(shape)
            .then(
                if (selected) Modifier.background(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))),
                    shape
                ) else Modifier
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painterResource(if (selected) tab.iconFillRes else tab.iconRes),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(tab.labelRes),
            color = color,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
