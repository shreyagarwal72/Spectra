// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.aistra.hail.HailApp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager

class SpectraApp : HailApp() {

    override fun onCreate() {
        super.onCreate()

        ShizukuManager.initialize()
        createNotificationChannels()
        AppPreferences.init(this)
    }

    override fun onTerminate() {
        super.onTerminate()
        ShizukuManager.destroy()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java)

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_FOREGROUND,
                "Background Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Keeps gesture/haptic features running" }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS,
                "Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "App alerts and notifications" }
        )
    }

    companion object {
        const val CHANNEL_FOREGROUND = "foreground_service"
        const val CHANNEL_ALERTS = "alerts"
    }
}
