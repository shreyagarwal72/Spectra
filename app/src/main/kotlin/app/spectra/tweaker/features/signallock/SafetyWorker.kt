// SPDX-License-Identifier: MIT
// Adapted from BandLock 1.x (c) BandLock contributors, https://github.com/nourddinak/BandLock
package app.spectra.tweaker.features.signallock

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

/** Every 15 min: re-check even if the watcher service was killed, and try to bring it back. */
class SafetyWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        if (!Store.get(applicationContext).now.lockOn) return Result.success()
        Engine.tick(applicationContext)
        LockService.start(applicationContext)
        return Result.success()
    }
}
