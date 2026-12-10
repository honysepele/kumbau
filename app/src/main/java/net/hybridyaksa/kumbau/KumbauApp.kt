package net.hybridyaksa.kumbau

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class KumbauApp : Application() {

    companion object {
        const val CHANNEL_ID = "kumbau_protection"
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
}
