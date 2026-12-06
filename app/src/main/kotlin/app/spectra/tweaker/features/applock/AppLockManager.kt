// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.applock

import android.content.Context
import android.content.Intent
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages per-app lock state and session-level unlock grants.
 * Integrates with SpectraAccessibilityService for foreground package detection.
 */
object AppLockManager {

    private const val PREFS_NAME = "spectra_applock"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LOCKED_PACKAGES = "locked_packages"
    private const val UNLOCK_GRACE_MS = 30_000L

    private val sessionUnlocks = ConcurrentHashMap<String, Long>()

    /** Package the gate is currently asking to unlock; stops the accessibility events launching it twice. */
    @Volatile
    var gatePackage: String? = null

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (!enabled) sessionUnlocks.clear()
    }

    fun getLockedPackages(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()

    fun isPackageLocked(context: Context, packageName: String): Boolean =
        packageName in getLockedPackages(context)

    fun togglePackage(context: Context, packageName: String): Boolean {
        val current = getLockedPackages(context).toMutableSet()
        val added = if (packageName in current) {
            current.remove(packageName)
            sessionUnlocks.remove(packageName)
            false
        } else {
            current.add(packageName)
            true
        }
        prefs(context).edit().putStringSet(KEY_LOCKED_PACKAGES, current).apply()
        return added
    }

    fun markUnlocked(packageName: String) {
        sessionUnlocks[packageName] = System.currentTimeMillis()
    }

    /** Forget every unlock grant (screen off): the grace period must not survive a locked phone. */
    fun clearSessions() {
        sessionUnlocks.clear()
    }

    fun onForegroundPackageChanged(context: Context, packageName: String) {
        if (!isEnabled(context)) return
        if (packageName == context.packageName) return
        if (!isPackageLocked(context, packageName)) return
        if (gatePackage == packageName) return

        val lastUnlock = sessionUnlocks[packageName]
        if (lastUnlock != null && System.currentTimeMillis() - lastUnlock < UNLOCK_GRACE_MS) {
            return
        }

        val intent = Intent(context, AppLockGateActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
            putExtra(AppLockGateActivity.EXTRA_TARGET_PACKAGE, packageName)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
