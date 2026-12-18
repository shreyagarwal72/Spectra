// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.freezer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object AutoFreezeScheduler {
    const val WORK_NAME = "spectra_auto_freeze"

    fun shouldSchedule(settings: FreezerSettings): Boolean =
        settings.autoFreeze && settings.autoFreezePackages.isNotEmpty()

    fun schedule(context: Context, delayMinutes: Int) {
        val req = OneTimeWorkRequestBuilder<AutoFreezeWorker>()
            .setInitialDelay(delayMinutes.coerceAtLeast(1).toLong(), TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, req)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}

class AutoFreezeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val state = FreezerStore.load()
        val settings = state.settings
        if (!AutoFreezeScheduler.shouldSchedule(settings)) return Result.success()

        val active = if (settings.skipActive) ActiveAppDetector.activePackages(applicationContext) else emptySet()
        val targets = settings.autoFreezePackages.filterNot { it in active }
        if (targets.isNotEmpty()) {
            FreezerManager.freezeBatch(applicationContext, targets, settings.mode, settings.forceStop)
        }
        return Result.success()
    }
}

class AutoFreezeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SCREEN_OFF -> {
                CoroutineScope(Dispatchers.IO).launch {
                    val settings = FreezerStore.load().settings
                    if (AutoFreezeScheduler.shouldSchedule(settings)) {
                        AutoFreezeScheduler.schedule(context, settings.autoFreezeDelayMin)
                    }
                }
            }
            Intent.ACTION_SCREEN_ON -> AutoFreezeScheduler.cancel(context)
            Intent.ACTION_BOOT_COMPLETED -> {
                CoroutineScope(Dispatchers.IO).launch {
                    FreezerManager.reconcile(context)
                }
            }
        }
    }
}
