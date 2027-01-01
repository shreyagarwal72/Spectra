// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker

import app.spectra.tweaker.i18n.SpectraTr
import app.spectra.tweaker.i18n.trText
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
import app.spectra.tweaker.features.timemachine.SettingsTimeMachine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SpectraApp : Application() {

    override fun onCreate() {
        super.onCreate()
        SpectraTr.init(this)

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

        // Settings Time Machine: daily snapshot once Shizuku is ready, if enabled.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            if (!AppPreferences.timeMachineAuto.first()) return@launch
            ShizukuManager.readyFlow.first { it }
            SettingsTimeMachine.autoSnapshotIfDue(this@SpectraApp)
        }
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
                trText("Background Service"),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = trText("Keeps gesture/haptic features running") }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS,
                trText("Alerts"),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = trText("App alerts and notifications") }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATES,
                trText("App updates"),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = trText("New Spectra versions, update progress and what's new") }
        )
    }

    companion object {
        const val CHANNEL_UPDATES = "app_updates"
        const val CHANNEL_FOREGROUND = "foreground_service"
        const val CHANNEL_ALERTS = "alerts"
    }
}
