// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.privileged

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import app.spectra.tweaker.features.applock.AppLockManager
import app.spectra.tweaker.features.flows.FlowEngine
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.utils.PermissionManager
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.delay

/**
 * Foreground-app detection for App Lock and app flows when accessibility is off. It reads usage
 * events, so it needs only Usage access and keeps working after a reboot without Shizuku.
 */
object ForegroundWatcher {
    private const val ACTIVE_MS = 700L
    private const val IDLE_MS = 3_000L

    suspend fun run(context: Context) {
        val usage = context.getSystemService(UsageStatsManager::class.java) ?: return
        val power = context.getSystemService(PowerManager::class.java) ?: return
        var since = System.currentTimeMillis()
        var current: String? = null
        while (true) {
            val lock = AppLockManager.isEnabled(context) && Settings.canDrawOverlays(context)
            val flows = FlowEngine.getInstance()?.watchesApps() == true
            val needed = SpectraAccessibilityService.instance == null && (lock || flows) &&
                power.isInteractive && PermissionManager.hasUsageStatsPermission(context)
            if (!needed) {
                since = System.currentTimeMillis()
                current = null
                delay(IDLE_MS)
                continue
            }
            try {
                val now = System.currentTimeMillis()
                val events = usage.queryEvents(since, now)
                val event = UsageEvents.Event()
                while (events != null && events.getNextEvent(event)) {
                    since = event.timeStamp + 1
                    if (event.eventType != UsageEvents.Event.ACTIVITY_RESUMED) continue
                    val pkg = event.packageName ?: continue
                    if (pkg == current) continue
                    val previous = current
                    current = pkg
                    if (lock) AppLockManager.onForegroundPackageChanged(context, pkg)
                    if (flows) {
                        previous?.let { FlowEngine.onAppClosed(it) }
                        FlowEngine.onAppOpened(pkg)
                    }
                }
            } catch (e: Exception) {
                SpectraLog.w("ForegroundWatcher", "Could not read usage events", e)
            }
            delay(ACTIVE_MS)
        }
    }
}
