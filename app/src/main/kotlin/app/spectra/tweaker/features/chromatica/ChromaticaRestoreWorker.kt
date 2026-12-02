// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.chromatica

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Re-applies the saved Chromatica theme after boot (WorkManager: may wait for Shizuku). */
class ChromaticaRestoreWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        if (ChromaticaHelper.restoreOnBoot(applicationContext)) Result.success()
        else if (runAttemptCount >= 5) Result.failure() else Result.retry()
    } catch (_: Exception) {
        if (runAttemptCount >= 5) Result.failure() else Result.retry()
    }
}
