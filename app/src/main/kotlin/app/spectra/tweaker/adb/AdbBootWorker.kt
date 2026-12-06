// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.adb

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import kotlinx.coroutines.flow.first

/**
 * Re-opens the ADB connection after a reboot (ADB sessions never survive one), if the user turned
 * "Reconnect after reboot" on. With WRITE_SECURE_SETTINGS granted once, it also switches USB and
 * Wireless debugging on first. Wireless debugging still needs Wi-Fi to be connected at that moment.
 */
class AdbBootWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        SpectraAdb.init(ctx)
        if (!AppPreferences.get(AppPreferences.ADB_AUTO_CONNECT, false).first()) return Result.success()
        if (SpectraAdb.isConnected() || ShizukuManager.isShizukuReady()) return Result.success()

        if (ctx.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED) {
            runCatching {
                Settings.Global.putInt(ctx.contentResolver, Settings.Global.ADB_ENABLED, 1)
                Settings.Global.putInt(ctx.contentResolver, "adb_wifi_enabled", 1)
            }
        }

        val connected = SpectraAdb.connectWireless(10_000L) || SpectraAdb.connectLoopback()
        if (!connected) return if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.success()

        if (AppPreferences.get(AppPreferences.ADB_START_SHIZUKU, false).first() && !ShizukuManager.isRunning()) {
            SpectraAdb.startShizuku()
        }
        return Result.success()
    }

    private companion object {
        const val MAX_ATTEMPTS = 4
    }
}
