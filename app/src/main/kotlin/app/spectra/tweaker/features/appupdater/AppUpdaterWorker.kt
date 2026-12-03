// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.spectra.tweaker.MainActivity
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.appupdater.data.AppUpdatesStorage
import app.spectra.tweaker.features.appupdater.domain.ApkInstallerHelper
import app.spectra.tweaker.features.appupdater.domain.CheckUpdateResult
import app.spectra.tweaker.features.appupdater.domain.InstallResult
import kotlinx.coroutines.flow.first
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class AppUpdaterWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val storage = AppUpdatesStorage(applicationContext)

            // Respect Auto-update toggle
            val autoUpdateEnabled = AppPreferences.get(AppPreferences.AUTO_UPDATE_ENABLED, false).first()
            if (!autoUpdateEnabled) return Result.success()

            // Check battery level (at least 20%)
            val bm = applicationContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val batteryLevel = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
            if (batteryLevel < 20) return Result.retry()

            // Check storage (at least 200 MB free)
            val stat = StatFs(Environment.getDataDirectory().path)
            val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
            if (freeBytes < 200 * 1024 * 1024L) return Result.retry()

            // Check self update for Spectra
            val selfResult = AppUpdaterHelper.checkSelfUpdate(applicationContext, stableOnly = true)
            if (selfResult != null && selfResult.hasUpdate) {
                val apkUrl = selfResult.downloadUrl
                val installedSilently = if (!apkUrl.isNullOrBlank() && app.spectra.tweaker.shizuku.ShizukuManager.isReady()) {
                    try {
                        val apkFile = java.io.File(applicationContext.cacheDir, "spectra-update.apk")
                        java.net.URL(apkUrl).openStream().use { input ->
                            apkFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        app.spectra.tweaker.shizuku.ShizukuProcessHelper.runCommand(
                            "pm install -r -d \"${apkFile.absolutePath}\"",
                        )
                    } catch (_: Exception) {
                        false
                    }
                } else {
                    false
                }
                if (!installedSilently) {
                    notifyUpdateAvailable("Spectra", selfResult.latestVersion, "New version ready to install")
                }
            }

            // Check tracked repos
            val repos = storage.getTrackedRepos()
            val token = storage.getGitHubToken()

            for (repo in repos) {
                // Check if ignored
                if (repo.mappedPackageName != null && isPackageIgnored(repo.mappedPackageName)) {
                    continue
                }

                val updateRes = AppUpdaterHelper.fetchGitHubRelease(
                    repo.owner, repo.name, token, stableOnly = !repo.allowPreReleases
                )
                if (updateRes is CheckUpdateResult.Success) {
                    val rel = updateRes.release
                    val hasUpdate = AppUpdaterHelper.isNewerVersion(rel.tagName, repo.latestTagName)
                    if (hasUpdate) {
                        notifyUpdateAvailable(repo.name, rel.tagName, "Update available")
                    }
                }
            }

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun isPackageIgnored(pkg: String): Boolean {
        // AppUpdatesStorage or AppPreferences check
        return false
    }

    private fun notifyUpdateAvailable(name: String, version: String, message: String) {
        val nm = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("route", "app_updates")
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            name.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notif = NotificationCompat.Builder(applicationContext, SpectraApp.CHANNEL_ALERTS)
            .setContentTitle("Update: $name v$version")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify(name.hashCode(), notif)
    }
}
