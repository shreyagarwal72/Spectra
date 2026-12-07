// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.applock

import android.content.Context
import android.content.Intent
import android.view.inputmethod.InputMethodManager
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages per-app lock state and session-level unlock grants.
 * Integrates with SpectraAccessibilityService for foreground package detection.
 *
 * An unlocked app stays unlocked for as long as it is the app in use. The grace period only starts
 * when the user LEAVES it, so a dialog or new screen inside the app never re-prompts mid-use.
 */
object AppLockManager {

    private const val PREFS_NAME = "spectra_applock"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LOCKED_PACKAGES = "locked_packages"
    private const val UNLOCK_GRACE_MS = 30_000L
    private const val IME_CACHE_MS = 60_000L
    private const val SYSTEM_UI = "com.android.systemui"

    /** When each package was unlocked. */
    private val sessionUnlocks = ConcurrentHashMap<String, Long>()

    /** When the user last switched away from each package. */
    private val leftAt = ConcurrentHashMap<String, Long>()

    @Volatile
    private var lastForeground: String? = null

    /** Package the gate is currently asking to unlock; stops the accessibility events launching it twice. */
    @Volatile
    var gatePackage: String? = null

    // The accessibility service calls in on every window change; keep that path off SharedPreferences
    // copies and binder calls.
    @Volatile
    private var lockedCache: Set<String>? = null

    @Volatile
    private var enabledCache: Boolean? = null

    @Volatile
    private var imePackages: Set<String> = emptySet()

    @Volatile
    private var imeCachedAt = 0L

    fun isEnabled(context: Context): Boolean =
        enabledCache ?: prefs(context).getBoolean(KEY_ENABLED, false).also { enabledCache = it }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        enabledCache = enabled
        if (!enabled) clearSessions()
    }

    fun getLockedPackages(context: Context): Set<String> =
        lockedCache ?: (prefs(context).getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet())
            .also { lockedCache = it }

    fun isPackageLocked(context: Context, packageName: String): Boolean =
        packageName in getLockedPackages(context)

    fun togglePackage(context: Context, packageName: String): Boolean {
        val current = getLockedPackages(context).toMutableSet()
        val added = if (packageName in current) {
            current.remove(packageName)
            sessionUnlocks.remove(packageName)
            leftAt.remove(packageName)
            false
        } else {
            current.add(packageName)
            true
        }
        prefs(context).edit().putStringSet(KEY_LOCKED_PACKAGES, current).apply()
        lockedCache = current
        return added
    }

    fun markUnlocked(packageName: String) {
        sessionUnlocks[packageName] = System.currentTimeMillis()
        leftAt.remove(packageName)
    }

    /** Forget every unlock grant (screen off): the grace period must not survive a locked phone. */
    fun clearSessions() {
        sessionUnlocks.clear()
        leftAt.clear()
        lastForeground = null
    }

    /** Keyboards and the system UI show windows over an app without the user leaving it. */
    private fun isTransientWindow(context: Context, packageName: String): Boolean {
        if (packageName == SYSTEM_UI) return true
        val now = System.currentTimeMillis()
        if (now - imeCachedAt > IME_CACHE_MS) {
            imePackages = runCatching {
                context.getSystemService(InputMethodManager::class.java)
                    ?.enabledInputMethodList
                    ?.map { it.packageName }
                    ?.toSet()
            }.getOrNull() ?: emptySet()
            imeCachedAt = now
        }
        return packageName in imePackages
    }

    fun onForegroundPackageChanged(context: Context, packageName: String) {
        if (!isEnabled(context)) return
        if (packageName == context.packageName) return
        if (isTransientWindow(context, packageName)) return

        val now = System.currentTimeMillis()
        val previous = lastForeground
        lastForeground = packageName
        if (previous != null && previous != packageName) leftAt[previous] = now

        if (!isPackageLocked(context, packageName)) return
        if (gatePackage == packageName) return

        val unlockedAt = sessionUnlocks[packageName]
        if (unlockedAt != null) {
            val left = leftAt[packageName]
            val stillInUse = left == null || left < unlockedAt
            if (stillInUse || (left != null && now - left < UNLOCK_GRACE_MS)) {
                // Back within the grace period: from here on it counts as in use again.
                leftAt.remove(packageName)
                return
            }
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
