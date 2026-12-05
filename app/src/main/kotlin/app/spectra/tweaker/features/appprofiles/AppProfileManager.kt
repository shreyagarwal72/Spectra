// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appprofiles

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShellInputValidator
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

    // Secure/system/global keys the extended profile fields can change, as "namespace/key".
    private val EXTRA_KEYS = listOf(
        "secure/accessibility_display_daltonizer_enabled",
        "secure/accessibility_display_daltonizer",
        "secure/reduce_bright_colors_activated",
        "secure/default_input_method",
        "system/accelerometer_rotation",
        "system/user_rotation",
        "system/font_scale",
        "global/window_animation_scale",
        "global/transition_animation_scale",
        "global/animator_duration_scale",
    ) + OsTweakCatalog.all.map { it.settingId }
    private const val IME_KEY = "secure/default_input_method"
    private val IME_REGEX = Regex("^[A-Za-z0-9_.$/\\-]+$")

    // Extended keys the currently applied profile has changed (restored when the app is left).
    private val touched = mutableSetOf<String>()

    private class Snapshot(
        val refreshMin: String?,
        val refreshPeak: String?,
        val mediaVolume: Int?,
        val brightness: Int?,
        val brightnessMode: Int?,
        val ringer: Int?,
        val dndFilter: Int?,
        val extras: Map<String, String>,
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
                    val snap = snapshot ?: takeSnapshot(context).also { snapshot = it }
                    // Undo the previous profile's extended settings before applying the new ones.
                    restoreExtras(snap.extras)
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
            extras = if (shizuku) readExtras() else emptyMap(),
        )
    }

    /** Reads every extended key in one shell call. Unset keys come back as "null". */
    private fun readExtras(): Map<String, String> {
        val script = EXTRA_KEYS.joinToString("; ") { k ->
            val (ns, key) = k.split("/")
            "echo \"$k=\$(settings get $ns $key)\""
        }
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput(script)
        if (!ok) return emptyMap()
        val map = HashMap<String, String>()
        for (line in out.lines()) {
            val eq = line.indexOf('=')
            if (eq > 0) map[line.substring(0, eq)] = line.substring(eq + 1).trim()
        }
        return map
    }

    private fun applyExtras(p: AppProfile) {
        if (!ShizukuManager.isReady()) return
        val cmds = mutableListOf<String>()
        fun put(ns: String, key: String, value: String) {
            touched.add("$ns/$key")
            cmds.add("settings put $ns $key $value")
        }
        if (p.grayscale != AppProfile.UNCHANGED) {
            // Daltonizer type 0 is monochromacy, i.e. grayscale.
            put("secure", "accessibility_display_daltonizer", "0")
            put("secure", "accessibility_display_daltonizer_enabled", if (p.grayscale == 1) "1" else "0")
        }
        if (p.extraDim != AppProfile.UNCHANGED) {
            put("secure", "reduce_bright_colors_activated", if (p.extraDim == 1) "1" else "0")
        }
        if (p.rotation == AppProfile.ROTATION_AUTO) {
            put("system", "accelerometer_rotation", "1")
        } else if (p.rotation == 0 || p.rotation == 1) {
            put("system", "accelerometer_rotation", "0")
            put("system", "user_rotation", p.rotation.toString())
        }
        if (p.fontScale > 0) {
            put("system", "font_scale", String.format(java.util.Locale.US, "%.2f", p.fontScale / 100f))
        }
        if (p.animSpeed >= 0) {
            val scale = String.format(java.util.Locale.US, "%.1f", p.animSpeed / 100f)
            put("global", "window_animation_scale", scale)
            put("global", "transition_animation_scale", scale)
            put("global", "animator_duration_scale", scale)
        }
        // Skip options for another OS, e.g. One UI values imported on a different phone.
        val os = ProfileOs.detect(android.os.Build.MANUFACTURER)
        OsTweakCatalog.forOs(os).forEach { tweak ->
            val value = p.tweaks[tweak.id] ?: return@forEach
            if (tweak.accepts(value)) put(tweak.namespace, tweak.key, ShellInputValidator.quote(value))
        }
        if (p.ime.isNotBlank() && IME_REGEX.matches(p.ime)) {
            touched.add(IME_KEY)
            cmds.add("ime set ${ShellInputValidator.quote(p.ime)}")
        }
        if (cmds.isNotEmpty()) ShizukuProcessHelper.runCommand(cmds.joinToString(" ; "))
    }

    private fun restoreExtras(saved: Map<String, String>) {
        if (touched.isEmpty()) return
        val keys = touched.toList()
        touched.clear()
        if (!ShizukuManager.isReady()) return
        val cmds = keys.mapNotNull { k ->
            val value = saved[k] ?: return@mapNotNull null
            val (ns, key) = k.split("/")
            when {
                k == IME_KEY ->
                    if (value != "null" && IME_REGEX.matches(value)) "ime set ${ShellInputValidator.quote(value)}" else null
                value == "null" || value.isBlank() -> "settings delete $ns $key"
                else -> "settings put $ns $key ${ShellInputValidator.quote(value)}"
            }
        }
        if (cmds.isNotEmpty()) ShizukuProcessHelper.runCommand(cmds.joinToString(" ; "))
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
        applyExtras(p)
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
                    ShizukuProcessHelper.runCommand("settings put system $key ${ShellInputValidator.quote(value)}")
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
        restoreExtras(s.extras)
    }
}
