// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flagship

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Re-applies saved Oplus effects after boot (debug.* props do not survive a reboot). */
class OplusEffectsRestoreWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        if (OplusEffectsHelper.restoreOnBoot()) Result.success()
        else if (runAttemptCount >= MAX_ATTEMPTS) Result.failure()
        else Result.retry()
    } catch (_: Exception) {
        if (runAttemptCount >= MAX_ATTEMPTS) Result.failure() else Result.retry()
    }

    companion object {
        const val MAX_ATTEMPTS = 5
    }
}
