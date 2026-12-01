// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.renderer

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Re-applies the saved GPU renderer after boot. Runs in WorkManager because [RendererHelper.restoreOnBoot]
 * may wait up to 90 s for Shizuku, far longer than a BroadcastReceiver (goAsync) is allowed to live.
 */
class RendererRestoreWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        if (RendererHelper.restoreOnBoot()) Result.success()
        else if (runAttemptCount >= MAX_ATTEMPTS) Result.failure()
        else Result.retry()
    } catch (_: Exception) {
        if (runAttemptCount >= MAX_ATTEMPTS) Result.failure() else Result.retry()
    }

    companion object {
        const val MAX_ATTEMPTS = 5
    }
}
