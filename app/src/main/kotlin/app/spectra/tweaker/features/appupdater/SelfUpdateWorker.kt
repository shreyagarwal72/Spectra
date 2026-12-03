// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Periodic background pass: check GitHub, and (when allowed) download + install the new Spectra build. */
class SelfUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val c = applicationContext
        AppPreferences.init(c)
        // The screen drives updates itself while it is visible
        if (SelfUpdater.isForeground(c)) return Result.success()

        val includePre = AppPreferences.get(AppPreferences.UPDATER_INCLUDE_PRE, false).first()
        val autoInstall = AppPreferences.get(AppPreferences.UPDATER_AUTO_INSTALL, true).first()

        val info = when (val r = SelfUpdater.fetch(c, includePre)) {
            is SelfUpdater.Fetch.Ok -> r.info
            is SelfUpdater.Fetch.Fail -> return Result.retry()
        }
        if (!info.hasUpdate) return Result.success()

        if (!autoInstall) {
            if (SelfUpdater.shouldNotify(c, info.version)) {
                SelfUpdateNotifications.available(c, info)
                SelfUpdater.markNotified(c, info.version)
            }
            return Result.success()
        }

        return when (val o = SelfUpdater.runUpdate(c, info, interactive = false)) {
            is SelfUpdater.Outcome.Started -> Result.success()
            is SelfUpdater.Outcome.NeedsPermission -> {
                if (SelfUpdater.shouldNotify(c, info.version)) {
                    SelfUpdateNotifications.needsPermission(c, info)
                    SelfUpdater.markNotified(c, info.version)
                }
                Result.success()
            }
            is SelfUpdater.Outcome.Failed -> {
                if (SelfUpdater.shouldNotify(c, info.version)) {
                    SelfUpdateNotifications.failed(c, o.message)
                    SelfUpdater.markNotified(c, info.version)
                }
                Result.retry()
            }
        }
    }
}

object SelfUpdateScheduler {
    private const val PERIODIC = "spectra_self_update_periodic"
    private const val ONCE = "spectra_self_update_once"

    /** Re-reads the preferences and (re)schedules or cancels the periodic check. Call after any updater setting changes. */
    fun sync(context: Context) {
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            AppPreferences.init(app)
            val enabled = AppPreferences.get(AppPreferences.UPDATER_AUTO_CHECK, true).first()
            val hours = AppPreferences.get(AppPreferences.UPDATER_INTERVAL_HOURS, 12).first().coerceAtLeast(1)
            val wifiOnly = AppPreferences.get(AppPreferences.UPDATER_WIFI_ONLY, true).first()
            val wm = WorkManager.getInstance(app)
            if (!enabled) {
                wm.cancelUniqueWork(PERIODIC)
                return@launch
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .setRequiresStorageNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<SelfUpdateWorker>(hours.toLong(), TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }

    /** One immediate background pass (used right after the user turns auto-install on). */
    fun runOnce(context: Context) {
        val request = OneTimeWorkRequestBuilder<SelfUpdateWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(ONCE, ExistingWorkPolicy.REPLACE, request)
    }
}
