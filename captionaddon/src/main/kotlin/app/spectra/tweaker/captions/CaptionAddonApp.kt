// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.captions

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class CaptionAddonApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Live Caption",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Offline on-device captioning"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "live_caption"
    }
}
