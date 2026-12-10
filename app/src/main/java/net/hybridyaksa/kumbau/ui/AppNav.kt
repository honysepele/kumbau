package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.hybridyaksa.kumbau.R

enum class AppTab(val iconRes: Int, val labelRes: Int) {
    HOME(R.drawable.ic_home, R.string.tab_home),
    BLOCKLIST(R.drawable.ic_list, R.string.tab_blocklist),
    LOGS(R.drawable.ic_alert, R.string.tab_logs),
    SETTINGS(R.drawable.ic_settings, R.string.tab_settings),
}

@Composable
fun KumbauBottomNav(current: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationBar(
        containerColor = KumbauColor.Surface,
        tonalElevation = 0.dp,
    ) {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = current == tab,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        painterResource(tab.iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                label = { Text(stringResource(tab.labelRes), fontSize = 10.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = KumbauColor.Jade,
                    selectedTextColor = KumbauColor.Jade,
                    unselectedIconColor = KumbauColor.TextTertiary,
                    unselectedTextColor = KumbauColor.TextTertiary,
                    indicatorColor = KumbauColor.GlassFillStrong,
                )
            )
        }
    }
}
