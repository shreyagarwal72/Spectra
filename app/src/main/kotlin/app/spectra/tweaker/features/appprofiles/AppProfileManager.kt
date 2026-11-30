// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appprofiles

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Applies a per-app [AppProfile] when that app comes to the foreground and restores the user's
 * previous settings when they leave it. Foreground changes are reported by
 * SpectraAccessibilityService (window-state events); profiles are loaded from preferences.
 */
object AppProfileManager {
    private const val TAG = "AppProfiles"

    // Overlays and keyboards fire window events too; they must not count as "leaving the app".
    private val ignoredPackages = setOf("com.android.systemui", "android")

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val lock = Any()

    @Volatile private var profiles: Map<String, AppProfile> = emptyMap()
    private var started = false
    private var currentPkg: String? = null
    private var snapshot: Snapshot? = null

    private class Snapshot(
        val refreshMin: String?,
        val refreshPeak: String?,
        val mediaVolume: Int?,
        val brightness: Int?,
        val brightnessMode: Int?,
        val ringer: Int?,
        val dndFilter: Int?,
    )

    fun start(context: Context) {
        synchronized(lock) {
            if (started) return
            started = true
        }
        scope.launch {
            AppPreferences.get(AppPreferences.APP_PROFILES_JSON, "").collect { json ->
                profiles = AppProfileCodec.decode(json)
                    .filter { it.enabled && it.hasEffect }
                    .associateBy { it.packageName }
                // Re-evaluate the current app against the new profile set.
                val pkg = currentPkg
                if (pkg != null) apply(context.applicationContext, pkg, force = true)
            }
        }
    }

    /** Called for every window-state change with the window's package name. */
    fun onForegroundChanged(context: Context, packageName: String?) {
        if (packageName.isNullOrBlank() || packageName in ignoredPackages) return
        if (packageName.contains("inputmethod", ignoreCase = true)) return
        if (packageName == currentPkg) return
        scope.launch { apply(context.applicationContext, packageName, force = false) }
    }

    private fun apply(context: Context, pkg: String, force: Boolean) {
        synchronized(lock) {
            if (!force && pkg == currentPkg) return
            currentPkg = pkg
            val profile = profiles[pkg]
            try {
                if (profile != null) {
                    if (snapshot == null) snapshot = takeSnapshot(context)
                    applyProfile(context, profile)
                } else {
                    restore(context)
                }
            } catch (e: Exception) {
                SpectraLog.w(TAG, "Profile change failed for $pkg", e)
            }
        }
    }

    private fun takeSnapshot(context: Context): Snapshot {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(NotificationManager::class.java)
        val shizuku = ShizukuManager.isReady()
        fun get(key: String): String? =
            if (!shizuku) null else ShizukuProcessHelper.runCommandWithOutput("settings get system $key").let { (ok, out) ->
                if (ok) out.trim() else null
            }
        val cr = context.contentResolver
        return Snapshot(
            refreshMin = get("min_refresh_rate"),
            refreshPeak = get("peak_refresh_rate"),
            mediaVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC),
            brightness = runCatching { Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS) }.getOrNull(),
            brightnessMode = runCatching { Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE) }.getOrNull(),
            ringer = am.ringerMode,
            dndFilter = nm?.currentInterruptionFilter,
        )
    }

    private fun applyProfile(context: Context, p: AppProfile) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(NotificationManager::class.java)

        if (p.refreshRate > 0 && ShizukuManager.isReady()) {
            val hz = "${p.refreshRate}.0"
            ShizukuProcessHelper.runCommand(
                "settings put system min_refresh_rate $hz && settings put system peak_refresh_rate $hz"
            )
        }
        if (p.mediaVolume in 0..100) {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, max * p.mediaVolume / 100, 0)
        }
        if (p.brightness in 1..100 && Settings.System.canWrite(context)) {
            val cr = context.contentResolver
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, (255 * p.brightness / 100).coerceIn(1, 255))
        }
        if (p.dnd != AppProfile.UNCHANGED && nm?.isNotificationPolicyAccessGranted == true) {
            nm.setInterruptionFilter(
                if (p.dnd == 1) NotificationManager.INTERRUPTION_FILTER_NONE else NotificationManager.INTERRUPTION_FILTER_ALL
            )
        }
        if (p.ringer != AppProfile.UNCHANGED) {
            runCatching { am.ringerMode = p.ringer }
        }
    }

    private fun restore(context: Context) {
        val s = snapshot ?: return
        snapshot = null
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(NotificationManager::class.java)

        if (ShizukuManager.isReady()) {
            fun put(key: String, value: String?) {
                if (value == null) return
                if (value == "null" || value.isBlank()) {
                    ShizukuProcessHelper.runCommand("settings delete system $key")
                } else {
                    ShizukuProcessHelper.runCommand("settings put system $key $value")
                }
            }
            put("min_refresh_rate", s.refreshMin)
            put("peak_refresh_rate", s.refreshPeak)
        }
        s.mediaVolume?.let { runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) } }
        if (Settings.System.canWrite(context)) {
            val cr = context.contentResolver
            s.brightness?.let { runCatching { Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, it) } }
            s.brightnessMode?.let { runCatching { Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, it) } }
        }
        if (nm?.isNotificationPolicyAccessGranted == true) {
            s.dndFilter?.let { nm.setInterruptionFilter(it) }
        }
        s.ringer?.let { runCatching { am.ringerMode = it } }
    }
}
