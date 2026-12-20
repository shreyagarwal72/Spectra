// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker

import app.spectra.tweaker.features.systemsettings.SettingsPersistence
import app.spectra.tweaker.features.systemsettings.SystemSettingsRepository
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.appupdater.SelfUpdateNotifications
import app.spectra.tweaker.features.appupdater.SelfUpdateScheduler
import app.spectra.tweaker.features.appupdater.SelfUpdater
import app.spectra.tweaker.features.widgets.WidgetRefresher
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.adb.SpectraAdb
import app.spectra.tweaker.utils.SpectraSounds

class SpectraApp : Application() {

    override fun onCreate() {
        super.onCreate()

        ShizukuManager.initialize()
        createNotificationChannels()
        AppPreferences.init(this)
        SpectraSounds.init(this)
        SpectraAdb.init(this)
        SpectraAdb.startSupervisor()
        // Shared settings layer: load backups and kept values before any feature touches settings.
        SystemSettingsRepository.init(this)
        SettingsPersistence.init(this)

        // Built-in updater: keep the background check scheduled, and tell the user once after an update landed
        SelfUpdateScheduler.sync(this)
        if (SelfUpdater.consumeJustUpdated(this)) SelfUpdateNotifications.updated(this)
        WidgetRefresher.observe(this)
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

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATES,
                "App updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "New Spectra versions, update progress and what's new" }
        )
    }

    companion object {
        const val CHANNEL_UPDATES = "app_updates"
        const val CHANNEL_FOREGROUND = "foreground_service"
        const val CHANNEL_ALERTS = "alerts"
    }
}
