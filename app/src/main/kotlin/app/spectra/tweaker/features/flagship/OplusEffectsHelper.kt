// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flagship

import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class OplusPreviewStyle { GLASS, CONTOUR }

/** A user-facing Oplus effect that maps onto one or more [FlagshipTweak]s by id. */
data class OplusEffect(
    val id: String,
    val title: String,
    val description: String,
    val style: OplusPreviewStyle,
    val tweakIds: List<String>,
    /** Applied too, but their failure does not fail the effect (unverified extras). */
    val optionalTweakIds: List<String> = emptyList(),
)

data class HiddenAiApp(
    val packageName: String,
    val title: String,
    val description: String,
)

/** [uiRestarted] is null when no restart was requested. */
data class EffectResult(val applied: Boolean, val uiRestarted: Boolean?)

object OplusEffectsHelper {

    private const val AOD_TWEAK_ID = "oplus_full_screen_aod"

    val effects: List<OplusEffect> = listOf(
        OplusEffect(
            id = "glass_panels",
            title = "Glass Panels",
            description = "Control centre, notification shade, volume panel and power menu blur what is behind them. " +
                "On ColorOS 17 notification cards also turn into see-through glass.",
            style = OplusPreviewStyle.GLASS,
            tweakIds = listOf("oplus_material_blur", "oplus_screen_blur"),
            optionalTweakIds = listOf("oplus_gauss_level"),
        ),
        OplusEffect(
            id = "contour_glow",
            title = "Contour Glow",
            description = "Glass tiles and cards get a bright edge highlight.",
            style = OplusPreviewStyle.CONTOUR,
            tweakIds = listOf("oplus_material_stroke"),
        ),
    )

    val hiddenAiApps: List<HiddenAiApp> = listOf(
        HiddenAiApp(
            packageName = "com.oplus.aimemory",
            title = "Mind Space",
            description = "Saves and sorts screenshots, notes and links, and finds them with AI.",
        ),
    )

    private const val BOOT_WAIT_MS = 90_000L
    private const val BOOT_POLL_MS = 2_000L

    private fun tweaksFor(effect: OplusEffect): List<FlagshipTweak> =
        FlagshipUnlocksHelper.allTweaks.filter { it.id in effect.tweakIds }

    private fun optionalFor(effect: OplusEffect): List<FlagshipTweak> =
        FlagshipUnlocksHelper.allTweaks.filter { it.id in effect.optionalTweakIds }

    /** Tweak ids already shown as effect cards or the AOD picker; the plain tweak list hides them. */
    val coveredTweakIds: Set<String> =
        effects.flatMap { it.tweakIds + it.optionalTweakIds }.toSet() + AOD_TWEAK_ID

    suspend fun readStates(): Map<String, Boolean> = withContext(Dispatchers.IO) {
        val all = FlagshipUnlocksHelper.readStates(effects.flatMap { tweaksFor(it) })
        effects.associate { fx ->
            val tweaks = tweaksFor(fx)
            fx.id to (tweaks.isNotEmpty() && tweaks.all { all[it.id] == true })
        }
    }

    /** Applies or disables one effect (disable restores the saved original values). */
    suspend fun setEffect(effect: OplusEffect, enable: Boolean, restartUi: Boolean): EffectResult {
        val tweaks = tweaksFor(effect)
        val ok = FlagshipUnlocksHelper.applyBatch(tweaks, enable) == tweaks.size
        if (!ok) return EffectResult(false, null)
        val keepError = FlagshipUnlocksHelper.lastError
        FlagshipUnlocksHelper.applyBatch(optionalFor(effect), enable)
        FlagshipUnlocksHelper.lastError = keepError
        val desired = desiredIds().toMutableSet()
        if (enable) desired.add(effect.id) else desired.remove(effect.id)
        AppPreferences.set(AppPreferences.OPLUS_FX_DESIRED, desired.joinToString(","))
        return EffectResult(true, if (restartUi) FlagshipUnlocksHelper.reloadSystemUi() else null)
    }

    /** Restores every Oplus effect and the AOD style to the values saved before Spectra changed them. */
    suspend fun resetToStock(restartUi: Boolean): EffectResult {
        val tweaks = (effects.flatMap { tweaksFor(it) + optionalFor(it) } +
            FlagshipUnlocksHelper.allTweaks.filter { it.id == AOD_TWEAK_ID }).distinctBy { it.id }
        val ok = FlagshipUnlocksHelper.applyBatch(tweaks, false) == tweaks.size
        AppPreferences.set(AppPreferences.OPLUS_FX_DESIRED, "")
        return EffectResult(ok, if (restartUi) FlagshipUnlocksHelper.reloadSystemUi() else null)
    }

    suspend fun desiredIds(): Set<String> =
        AppPreferences.get(AppPreferences.OPLUS_FX_DESIRED, "").first()
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    /** Re-applies saved effects after boot. Returns false if Shizuku never came up (caller may retry). */
    suspend fun restoreOnBoot(): Boolean {
        if (!AppPreferences.get(AppPreferences.OPLUS_FX_RESTORE_ON_BOOT, true).first()) return true
        val desired = desiredIds()
        if (desired.isEmpty()) return true
        var waited = 0L
        while (!ShizukuManager.isReady() && waited < BOOT_WAIT_MS) {
            delay(BOOT_POLL_MS)
            waited += BOOT_POLL_MS
        }
        if (!ShizukuManager.isReady()) return false
        val tweaks = effects.filter { it.id in desired }.flatMap { tweaksFor(it) }
        return FlagshipUnlocksHelper.applyBatch(tweaks, true) == tweaks.size
    }

    // Hidden AI apps
    suspend fun isInstalled(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("pm path $packageName")
        ok && out.trim().startsWith("package:")
    }

    suspend fun removeApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        // Per-user uninstall: the APK stays on /system and can be restored with `pm install-existing`.
        if (!app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(packageName)) return false
        return ShizukuProcessHelper.runCommand("pm uninstall -k --user 0 ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(packageName)}")
    }

    suspend fun restoreApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        if (!app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(packageName)) return false
        return ShizukuProcessHelper.runCommand("pm install-existing ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(packageName)}")
    }
}
