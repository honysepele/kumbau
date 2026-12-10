package net.hybridyaksa.kumbau

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.hybridyaksa.kumbau.data.PrefsRepository
import net.hybridyaksa.kumbau.vpn.AdBlockVpnService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val repo = PrefsRepository(context)
        CoroutineScope(Dispatchers.IO).launch {
            val wasProtecting = repo.protectionEnabled()
            if (wasProtecting && VpnService.prepare(context) == null) {
                val svcIntent = Intent(context, AdBlockVpnService::class.java)
                    .setAction(AdBlockVpnService.ACTION_START)
                ContextCompat.startForegroundService(context, svcIntent)
            }
        }
    }
}
