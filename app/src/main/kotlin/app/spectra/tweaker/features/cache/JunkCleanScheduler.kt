// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.cache

import android.app.NotificationManager
import android.content.Context
import android.text.format.Formatter
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Daily / weekly background clean, modelled on LTE Cleaner's scheduled worker. */
object JunkCleanScheduler {
    private const val WORK_NAME = "spectra_junk_clean_periodic"

    /** hours <= 0 cancels the schedule. */
    fun schedule(context: Context, hours: Int) {
        val wm = WorkManager.getInstance(context)
        if (hours <= 0) { wm.cancelUniqueWork(WORK_NAME); return }
        val request = PeriodicWorkRequestBuilder<JunkCleanWorker>(hours.toLong(), TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .setRequiresDeviceIdle(true)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

class JunkCleanWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            AppPreferences.init(applicationContext)
            if (AppPreferences.get(AppPreferences.JUNK_SCHEDULE_HOURS, 0).first() <= 0) return Result.success()

            var freed = 0L
            if (JunkCleanerHelper.hasAllFilesAccess()) {
                val options = readOptions()
                val items = JunkCleanerHelper.scan(applicationContext, options)
                freed += JunkCleanerHelper.delete(items, options.whitelist).freedBytes
            }
            if (AppPreferences.get(AppPreferences.JUNK_SCHEDULE_TRIM_CACHES, false).first() &&
                CacheCleanerHelper.isShizukuReady()
            ) {
                freed += CacheCleanerHelper.clearAllCaches(applicationContext, emptyList()).freedBytes
            }
            if (AppPreferences.get(AppPreferences.JUNK_CLEAR_CLIPBOARD, false).first()) {
                JunkCleanerHelper.clearClipboard(applicationContext)
            }
            if (freed > 0L) notifyFreed(freed)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private suspend fun readOptions(): JunkScanOptions {
        val cats = buildSet {
            if (AppPreferences.get(AppPreferences.JUNK_CAT_LOGS_TEMP, true).first()) add(JunkCategory.LOGS_TEMP)
            if (AppPreferences.get(AppPreferences.JUNK_CAT_EMPTY, true).first()) add(JunkCategory.EMPTY)
            if (AppPreferences.get(AppPreferences.JUNK_CAT_ADS, true).first()) add(JunkCategory.ADS)
            if (AppPreferences.get(AppPreferences.JUNK_CAT_APK, false).first()) add(JunkCategory.APK)
            // Orphan folders are never removed unattended — too destructive to run silently.
        }
        val whitelist = AppPreferences.get(AppPreferences.JUNK_WHITELIST, "").first()
            .lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val custom = JunkRules.parseCustomRules(AppPreferences.get(AppPreferences.JUNK_CUSTOM_RULES, "").first())
        return JunkScanOptions(cats, whitelist, custom)
    }

    private fun notifyFreed(bytes: Long) {
        val nm = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(applicationContext, SpectraApp.CHANNEL_ALERTS)
            .setContentTitle("Spectra cleaned your device")
            .setContentText("Freed ${Formatter.formatShortFileSize(applicationContext, bytes)}")
            .setSmallIcon(android.R.drawable.stat_notify_sdcard)
            .setAutoCancel(true)
            .build()
        nm.notify(0x5C1EA, notif)
    }
}
