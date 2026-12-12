package net.hybridyaksa.kumbau

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.tegufy.blackbox.BlackBoxCore
import com.tegufy.blackbox.app.configuration.ClientConfiguration

class KumbauApp : Application() {
    companion object {
        const val CHANNEL_ID = "kumbau_status_v2"
        private const val OLD_CHANNEL_ID = "kumbau_protection"
        private const val LEGACY_CHANNEL_ID = "kumbau_status"
        private const val TAG = "KumbauApp"
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        runCatching {
            BlackBoxCore.get().doAttachBaseContext(base, object : ClientConfiguration() {
                override fun getHostPackageName(): String = base.packageName
                override fun isHideRoot(): Boolean = true
                override fun isEnableDaemonService(): Boolean = true
            })
        }.onFailure { Log.e(TAG, "Clone engine attach failed", it) }
    }

    override fun onCreate() {
        super.onCreate()
        runCatching { BlackBoxCore.get().doCreate() }
            .onFailure { Log.e(TAG, "Clone engine initialization failed", it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.deleteNotificationChannel(OLD_CHANNEL_ID)
            manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            val channel = NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }
}
