// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.widgets

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.soundscapes.SoundscapesManager
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** The single place that pushes new state to every Spectra widget. */
object WidgetRefresher {
    private const val WORK = "spectra_widget_refresh"
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    /** Bumped on every change so running Glance sessions reload their data. */
    val tick = MutableStateFlow(0)

    suspend fun refreshAll(context: Context) {
        tick.update { it + 1 }
        val widgets = listOf(
            QuickTogglesWidget(), StatusWidget(), PrivateDnsWidget(), SoundscapesWidget(),
            BatteryWidget(), FreezerWidget(), LauncherWidget(),
        )
        widgets.forEach { widget ->
            runCatching { widget.updateAll(context) }
                .onFailure { SpectraLog.w("WidgetRefresher", "Widget update failed", it) }
        }
    }

    fun request(context: Context) {
        val app = context.applicationContext
        scope.launch { refreshAll(app) }
    }

    /** Called from SpectraApp: mirrors in-app and QS tile changes onto widgets. */
    fun observe(context: Context) {
        val app = context.applicationContext
        scope.launch {
            combine(
                AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false),
                AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false),
                AppPreferences.get(AppPreferences.CHARGE_LIMIT_PERCENT, 80),
                SoundscapesManager.isPlaying,
                SoundscapesManager.currentMode,
            ) { torch, dnd, limit, playing, mode -> listOf(torch, dnd, limit, playing, mode) }
                .distinctUntilChanged()
                .collect { refreshAll(app) }
        }
        // Private DNS lives in system settings, so watch it there (covers the app, tile and system UI).
        val dnsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = request(app)
        }
        listOf("private_dns_mode", "private_dns_specifier").forEach {
            app.contentResolver.registerContentObserver(Settings.Global.getUriFor(it), false, dnsObserver)
        }
        schedule(app)
    }

    fun schedule(context: Context) {
        val manager = WorkManager.getInstance(context)
        val minutes = WidgetConfigStore.refreshMinutes(context)
        if (minutes <= 0) {
            manager.cancelUniqueWork(WORK)
            return
        }
        manager.enqueueUniquePeriodicWork(
            WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<WidgetRefreshWorker>(minutes.toLong(), TimeUnit.MINUTES).build(),
        )
    }
}

class WidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        WidgetRefresher.refreshAll(applicationContext)
        return Result.success()
    }
}
