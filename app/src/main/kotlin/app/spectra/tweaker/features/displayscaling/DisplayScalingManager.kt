// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.displayscaling

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import app.spectra.tweaker.features.powermenu.PowerMenuTrigger
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

data class DisplayScalingResult(
    val success: Boolean,
    val usedWriteSecureFallback: Boolean = false,
)

data class WidthPreset(
    val id: String,
    val name: String,
    val widthDp: Int,
)

/**
 * Full Display Scaling backend inspired by CustomAnimator:
 * - Global Smallest Width (dp) & DPI conversion + application
 * - Dual backend: Shizuku (`wm density`), Root fallback, and `WRITE_SECURE_SETTINGS` (`display_density_forced`)
 * - Saved width presets
 * - Per-app Smallest Width overrides + Android 12+ `FORCE_RESIZE_APP` compat sync
 */
object DisplayScalingManager {
    private const val DISPLAY_DENSITY_FORCED = "display_density_forced"
    private const val PRESETS_PREFS = "display_scaling_presets"
    private const val KEY_PRESETS = "presets_json"
    private const val PER_APP_PREFS = "display_scaling_per_app"
    private const val KEY_OVERRIDES = "overrides_json"
    private const val STATE_PREFS = "display_scaling_state"
    private const val KEY_APPLIED = "applied"
    private const val KEY_BASELINE_DENSITY = "baseline_density"
    private const val KEY_RESIZABLE_PACKAGES = "resizable_packages"
    private const val NO_DENSITY = -1
    private const val FORCE_RESIZE_CHANGE = "FORCE_RESIZE_APP"

    const val MIN_DENSITY = 72
    const val MAX_DENSITY = 1000
    const val MIN_SMALLEST_WIDTH = 320
    const val MAX_SMALLEST_WIDTH = 1024
    const val PER_APP_MAX_WIDTH = 2048

    private val resizeLock = Any()

    fun hasWriteSecureSettings(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    fun canApply(context: Context): Boolean =
        ShizukuManager.isReady() || hasWriteSecureSettings(context) || PowerMenuTrigger.hasRoot()

    fun backendLabel(context: Context): String = when {
        ShizukuManager.isReady() -> "${ShizukuManager.backendName()} Ready"
        hasWriteSecureSettings(context) -> "Secure Settings Ready"
        PowerMenuTrigger.hasRoot() -> "Root Ready"
        else -> "Permission Needed"
    }

    private fun densityWidthProduct(context: Context): Float {
        val cfg = context.applicationContext.resources.configuration
        return cfg.densityDpi.toFloat() * cfg.smallestScreenWidthDp.coerceAtLeast(1)
    }

    fun getSmallestWidth(context: Context): Int =
        context.applicationContext.resources.configuration.smallestScreenWidthDp

    fun getDensityDpi(context: Context): Int =
        context.applicationContext.resources.displayMetrics.densityDpi

    fun densityForSmallestWidth(context: Context, widthDp: Int): Int =
        (densityWidthProduct(context) / widthDp.coerceAtLeast(1))
            .roundToInt()
            .coerceIn(MIN_DENSITY, MAX_DENSITY)

    fun smallestWidthForDensity(context: Context, density: Int): Int =
        (densityWidthProduct(context) / density.coerceAtLeast(1)).roundToInt()

    fun getForcedDensity(context: Context): Int? = runCatching {
        Settings.Secure.getString(context.contentResolver, DISPLAY_DENSITY_FORCED)?.trim()?.toIntOrNull()
    }.getOrNull()

    fun setSmallestWidth(context: Context, widthDp: Int): DisplayScalingResult {
        if (widthDp <= 0) return applyDensity(context, null)
        val targetDensity = densityForSmallestWidth(context, widthDp)
        return applyDensity(context, targetDensity)
    }

    fun applyDensity(context: Context, density: Int?): DisplayScalingResult {
        val cr = context.contentResolver
        return try {
            if (density == null) {
                if (ShizukuManager.isReady() && ShizukuProcessHelper.runCommand("wm density reset")) {
                    return DisplayScalingResult(success = true, usedWriteSecureFallback = false)
                }
                if (PowerMenuTrigger.hasRoot() && runRoot("wm density reset")) {
                    return DisplayScalingResult(success = true, usedWriteSecureFallback = false)
                }
                if (hasWriteSecureSettings(context)) {
                    val ok = Settings.Secure.putString(cr, DISPLAY_DENSITY_FORCED, null) &&
                        Settings.Secure.getString(cr, DISPLAY_DENSITY_FORCED) == null
                    return DisplayScalingResult(success = ok, usedWriteSecureFallback = true)
                }
                DisplayScalingResult(success = false)
            } else {
                val target = density.coerceIn(MIN_DENSITY, MAX_DENSITY)
                if (ShizukuManager.isReady() && ShizukuProcessHelper.runCommand("wm density $target")) {
                    return DisplayScalingResult(success = true, usedWriteSecureFallback = false)
                }
                if (PowerMenuTrigger.hasRoot() && runRoot("wm density $target")) {
                    return DisplayScalingResult(success = true, usedWriteSecureFallback = false)
                }
                if (hasWriteSecureSettings(context)) {
                    val targetStr = target.toString()
                    val ok = Settings.Secure.putString(cr, DISPLAY_DENSITY_FORCED, targetStr) &&
                        Settings.Secure.getString(cr, DISPLAY_DENSITY_FORCED) == targetStr
                    return DisplayScalingResult(success = ok, usedWriteSecureFallback = true)
                }
                DisplayScalingResult(success = false)
            }
        } catch (_: Exception) {
            DisplayScalingResult(success = false)
        }
    }

    private fun runRoot(cmd: String): Boolean = runCatching {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        p.waitFor() == 0
    }.getOrDefault(false)

    // ---- Saved Width Presets ---------------------------------------------------------------

    fun getPresets(context: Context): List<WidthPreset> = runCatching {
        val prefs = context.applicationContext.getSharedPreferences(PRESETS_PREFS, Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString(KEY_PRESETS, "[]") ?: "[]")
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(WidthPreset(o.getString("id"), o.getString("name"), o.getInt("widthDp")))
            }
        }
    }.getOrDefault(emptyList())

    fun savePreset(context: Context, name: String, widthDp: Int): List<WidthPreset> {
        val current = getPresets(context).toMutableList()
        current.add(WidthPreset(UUID.randomUUID().toString(), name.trim(), widthDp))
        persistPresets(context, current)
        return current
    }

    fun deletePreset(context: Context, id: String): List<WidthPreset> {
        val current = getPresets(context).filterNot { it.id == id }
        persistPresets(context, current)
        return current
    }

    private fun persistPresets(context: Context, presets: List<WidthPreset>) {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("widthDp", p.widthDp)
            })
        }
        context.applicationContext.getSharedPreferences(PRESETS_PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PRESETS, arr.toString()).apply()
    }

    // ---- Per-App Width Overrides -----------------------------------------------------------

    fun getPerAppOverrides(context: Context): Map<String, Int> = runCatching {
        val prefs = context.applicationContext.getSharedPreferences(PER_APP_PREFS, Context.MODE_PRIVATE)
        val json = JSONObject(prefs.getString(KEY_OVERRIDES, "{}") ?: "{}")
        val result = linkedMapOf<String, Int>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = json.optInt(k, 0)
            if (v in MIN_SMALLEST_WIDTH..PER_APP_MAX_WIDTH) result[k] = v
        }
        result
    }.getOrDefault(emptyMap())

    fun setPerAppWidth(context: Context, packageName: String, widthDp: Int?): Map<String, Int> {
        val current = getPerAppOverrides(context).toMutableMap()
        if (widthDp == null || widthDp !in MIN_SMALLEST_WIDTH..PER_APP_MAX_WIDTH) {
            current.remove(packageName)
        } else {
            current[packageName] = widthDp
        }
        persistPerAppOverrides(context, current)
        PerAppDisplayScalingWatcher.refresh(context)
        return current
    }

    fun clearAllPerApp(context: Context): Map<String, Int> {
        persistPerAppOverrides(context, emptyMap())
        PerAppDisplayScalingWatcher.refresh(context)
        return emptyMap()
    }

    private fun persistPerAppOverrides(context: Context, overrides: Map<String, Int>) {
        val json = JSONObject()
        overrides.forEach { (pkg, w) -> json.put(pkg, w) }
        context.applicationContext.getSharedPreferences(PER_APP_PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_OVERRIDES, json.toString()).apply()
    }

    fun syncResizeOverrides(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (!ShizukuManager.isReady()) return
        synchronized(resizeLock) {
            val store = context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
            val wanted = getPerAppOverrides(context).keys
            val applied = store.getStringSet(KEY_RESIZABLE_PACKAGES, emptySet()).orEmpty()
            val added = (wanted - applied).filter {
                ShizukuProcessHelper.runCommand("am compat enable $FORCE_RESIZE_CHANGE $it")
            }
            val removed = (applied - wanted).filter {
                ShizukuProcessHelper.runCommand("am compat reset $FORCE_RESIZE_CHANGE $it")
            }
            if (added.isNotEmpty() || removed.isNotEmpty()) {
                store.edit().putStringSet(KEY_RESIZABLE_PACKAGES, applied + added - removed.toSet()).apply()
            }
        }
    }

    internal fun recordBaseline(context: Context, density: Int?) {
        context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_APPLIED, true)
            .putInt(KEY_BASELINE_DENSITY, density ?: NO_DENSITY)
            .commit()
    }

    internal fun hasRecordedBaseline(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_APPLIED, false)

    internal fun recordedBaseline(context: Context): Int? =
        context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_BASELINE_DENSITY, NO_DENSITY)
            .takeIf { it != NO_DENSITY }

    internal fun clearRecordedBaseline(context: Context) {
        context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_APPLIED)
            .remove(KEY_BASELINE_DENSITY)
            .commit()
    }
}

/**
 * Driven by [app.spectra.tweaker.services.SpectraAccessibilityService] on foreground window changes
 * to apply per-app Smallest Width overrides and restore the baseline density on exit.
 */
object PerAppDisplayScalingWatcher {
    @Volatile private var overrides: Map<String, Int> = emptyMap()
    @Volatile private var appliedPackage: String? = null
    @Volatile private var baselineDensity: Int? = null

    fun refresh(context: Context) {
        overrides = DisplayScalingManager.getPerAppOverrides(context)
    }

    fun onForegroundAppChanged(context: Context, packageName: String) {
        val targetWidthDp = overrides[packageName]
        if (targetWidthDp == null) {
            if (appliedPackage != null) restoreBaseline(context)
            return
        }
        if (appliedPackage == packageName) return
        if (appliedPackage == null) {
            baselineDensity = DisplayScalingManager.getForcedDensity(context)
            DisplayScalingManager.recordBaseline(context, baselineDensity)
        }
        val targetDensity = DisplayScalingManager.densityForSmallestWidth(context, targetWidthDp)
        val res = DisplayScalingManager.applyDensity(context, targetDensity)
        if (res.success) {
            appliedPackage = packageName
        } else if (appliedPackage == null) {
            DisplayScalingManager.clearRecordedBaseline(context)
        }
    }

    fun recoverStaleState(context: Context) {
        refresh(context)
        DisplayScalingManager.syncResizeOverrides(context)
        if (appliedPackage != null) return
        if (!DisplayScalingManager.hasRecordedBaseline(context)) return
        val baseline = DisplayScalingManager.recordedBaseline(context)
        if (DisplayScalingManager.applyDensity(context, baseline).success) {
            DisplayScalingManager.clearRecordedBaseline(context)
        }
    }

    fun restoreBaseline(context: Context) {
        if (appliedPackage == null) return
        val res = DisplayScalingManager.applyDensity(context, baselineDensity)
        if (res.success) DisplayScalingManager.clearRecordedBaseline(context)
        appliedPackage = null
        baselineDensity = null
    }
}
