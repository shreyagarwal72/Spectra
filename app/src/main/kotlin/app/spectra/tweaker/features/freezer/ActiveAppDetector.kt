// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.freezer

import android.app.usage.UsageStatsManager
import android.content.Context
import android.media.session.MediaSessionManager

/**
 * Pure decision helper + Android signal reader for determining whether an app is currently active
 * (foreground, active media session, or ongoing notification).
 */
object ActiveAppDetector {
    fun isActive(
        pkg: String,
        foregroundPkgs: Set<String>,
        mediaPkgs: Set<String>,
        ongoingNotificationPkgs: Set<String>,
    ): Boolean = pkg in foregroundPkgs || pkg in mediaPkgs || pkg in ongoingNotificationPkgs

    fun activePackages(context: Context): Set<String> {
        val out = HashSet<String>()
        runCatching {
            val usm = context.getSystemService(UsageStatsManager::class.java)
            val now = System.currentTimeMillis()
            usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 60_000L, now)
                ?.maxByOrNull { it.lastTimeUsed }
                ?.packageName
                ?.let { out += it }
        }
        runCatching {
            val msm = context.getSystemService(MediaSessionManager::class.java)
            msm?.getActiveSessions(null)?.forEach { controller ->
                controller.packageName?.let { out += it }
            }
        }
        return out
    }
}
