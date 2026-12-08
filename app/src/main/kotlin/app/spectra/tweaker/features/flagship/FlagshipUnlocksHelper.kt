// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flagship

import app.spectra.tweaker.features.systemsettings.SettingsNamespace
import app.spectra.tweaker.features.systemsettings.SystemSettingsRepository
import android.os.Build
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class OemCategory(val label: String) {
    OPLUS("ColorOS / OxygenOS"),
    XIAOMI("Xiaomi / HyperOS"),
    SAMSUNG("Samsung One UI"),
    PIXEL("Pixel / AOSP"),
    UNIVERSAL("Universal"),
}

enum class FlagshipPreviewKind { BLUR, STACK, REFRESH, BRIGHTNESS, CPU, WINDOWS, VULKAN, SPEED, MATTE, HORIZON, CAPSULE }

data class FlagshipTweak(
    val id: String,
    val title: String,
    val subtitle: String,
    val oem: OemCategory,
    val enableCmd: String,
    val resetCmd: String,
    val readCmd: String? = null,
    val expectedEnabledValue: String = "1",
    val requiresSystemUiReload: Boolean = false,
    val preview: FlagshipPreviewKind? = null,
)

object FlagshipUnlocksHelper {

    fun detectDefaultOem(): OemCategory {
        val brand = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        return when {
            listOf("oppo", "oneplus", "realme").any { it in brand } -> OemCategory.OPLUS
            listOf("xiaomi", "redmi", "poco").any { it in brand } -> OemCategory.XIAOMI
            "samsung" in brand -> OemCategory.SAMSUNG
            "google" in brand -> OemCategory.PIXEL
            else -> OemCategory.UNIVERSAL
        }
    }

    val allTweaks: List<FlagshipTweak> = listOf(
        // ColorOS / OxygenOS (Z Tweaks + Oplus Flagship Unlocks)
        FlagshipTweak(
            id = "oplus_screen_blur",
            title = "Screen & QS Gaussian Blur",
            subtitle = "Unlock flagship drawer & control center blur (Z Tweaks)",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system oplus_customize_screen_blur 1",
            resetCmd = "settings put system oplus_customize_screen_blur 0",
            readCmd = "settings get system oplus_customize_screen_blur",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_material_blur",
            title = "System Material Blur",
            subtitle = "Enable translucent material blur across SystemUI",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system system_material_blur_enable 1 && settings put system system_material_blur_changed_by_user 1",
            resetCmd = "settings put system system_material_blur_enable 0 && settings put system system_material_blur_changed_by_user 0",
            readCmd = "settings get system system_material_blur_enable",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_matte_notif",
            preview = FlagshipPreviewKind.MATTE,
            title = "Matte Notification Shade",
            subtitle = "Enable frosted matte notification cards",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system oplus_customize_matte_notification 1",
            resetCmd = "settings put system oplus_customize_matte_notification 0",
            readCmd = "settings get system oplus_customize_matte_notification",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_material_stroke",
            title = "Material Contour Glow",
            subtitle = "Enable luminous edge stroke borders on cards & sheets",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system system_material_stroke_enable 1",
            resetCmd = "settings put system system_material_stroke_enable 0",
            readCmd = "settings get system system_material_stroke_enable",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_anim_blur",
            title = "App Launch Animation Blur",
            subtitle = "Blur wallpaper & background during app open/close transitions",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system animationBlurrySwitch 1",
            resetCmd = "settings put system animationBlurrySwitch 0",
            readCmd = "settings get system animationBlurrySwitch",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_gauss_level",
            title = "SystemUI Gauss Blur Override",
            subtitle = "Force high-quality SystemUI Gaussian blur level",
            oem = OemCategory.OPLUS,
            enableCmd = "setprop debug.systemui.gaussblur_level 1",
            resetCmd = "setprop debug.systemui.gaussblur_level 0",
            readCmd = "getprop debug.systemui.gaussblur_level",
            expectedEnabledValue = "1",
            requiresSystemUiReload = true,
        ),
        FlagshipTweak(
            id = "oplus_keyguard_anim",
            title = "Lockscreen Widget Animation",
            subtitle = "Unlock flagship lockscreen widget motion level",
            oem = OemCategory.OPLUS,
            enableCmd = "setprop debug.keyguard.widget.anim_level 1",
            resetCmd = "setprop debug.keyguard.widget.anim_level 0",
            readCmd = "getprop debug.keyguard.widget.anim_level",
            expectedEnabledValue = "1",
            requiresSystemUiReload = true,
        ),
        FlagshipTweak(
            id = "oplus_capsule_stroke",
            preview = FlagshipPreviewKind.CAPSULE,
            title = "Live Capsule Stroke Animation",
            subtitle = "Enable fluid stroke glow on Live Alerts / Capsule",
            oem = OemCategory.OPLUS,
            enableCmd = "setprop debug.capsule.stroke.anim.enable true",
            resetCmd = "setprop debug.capsule.stroke.anim.enable false",
            readCmd = "getprop debug.capsule.stroke.anim.enable",
            expectedEnabledValue = "true",
            requiresSystemUiReload = true,
        ),
        FlagshipTweak(
            id = "oplus_horizon_light",
            preview = FlagshipPreviewKind.HORIZON,
            title = "Horizon / Edge Notification Light",
            subtitle = "Enable curved edge ambient glow for incoming alerts",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system oplus_customize_aod_curved_display_notification_switch 1",
            resetCmd = "settings put system oplus_customize_aod_curved_display_notification_switch 0",
            readCmd = "settings get system oplus_customize_aod_curved_display_notification_switch",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_full_screen_aod",
            title = "Full-Screen AOD",
            subtitle = "Let Always-On Display use the whole screen (wallpaper AOD). Needs AOD turned on in Settings",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put secure full_screen_aod 1 && " +
                "settings put secure panoramic_aod_enable 1 && settings put secure oplus_keyguard_panoramic_aod_support 1",
            resetCmd = "settings put secure full_screen_aod 0 && settings put secure panoramic_aod_enable 0 && " +
                "settings put secure oplus_keyguard_panoramic_aod_support 0",
            readCmd = "settings get secure full_screen_aod",
            expectedEnabledValue = "1",
            requiresSystemUiReload = true,
        ),

        // Xiaomi / HyperOS
        FlagshipTweak(
            id = "xiaomi_blur",
            preview = FlagshipPreviewKind.BLUR,
            title = "HyperOS Advanced Blur",
            subtitle = "Enable Control Center & folder background blur",
            oem = OemCategory.XIAOMI,
            enableCmd = "settings put system background_blur_enable 1",
            resetCmd = "settings put system background_blur_enable 0",
            readCmd = "settings get system background_blur_enable",
            expectedEnabledValue = "1",
            requiresSystemUiReload = true,
        ),
        FlagshipTweak(
            id = "xiaomi_stacked_recents",
            preview = FlagshipPreviewKind.STACK,
            title = "Stacked Recents Layout",
            subtitle = "Switch recent apps view to flagship card stack style",
            oem = OemCategory.XIAOMI,
            enableCmd = "settings put global task_stack_view_layout_style 1",
            resetCmd = "settings put global task_stack_view_layout_style 0",
            readCmd = "settings get global task_stack_view_layout_style",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "xiaomi_120hz",
            preview = FlagshipPreviewKind.REFRESH,
            title = "Global 120Hz Refresh Rate",
            subtitle = "Force 120Hz across HyperOS / MIUI apps",
            oem = OemCategory.XIAOMI,
            enableCmd = "settings put system user_refresh_rate 120 && settings put system min_refresh_rate 120.0",
            resetCmd = "settings delete system user_refresh_rate && settings put system min_refresh_rate 0.0",
            readCmd = "settings get system user_refresh_rate",
            expectedEnabledValue = "120",
        ),

        // Samsung One UI
        FlagshipTweak(
            id = "samsung_extra_brightness",
            preview = FlagshipPreviewKind.BRIGHTNESS,
            title = "Extra Brightness Mode",
            subtitle = "Unlock peak manual outdoor display brightness",
            oem = OemCategory.SAMSUNG,
            enableCmd = "settings put system screen_extra_brightness 1",
            resetCmd = "settings put system screen_extra_brightness 0",
            readCmd = "settings get system screen_extra_brightness",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "samsung_enhanced_cpu",
            preview = FlagshipPreviewKind.CPU,
            title = "Enhanced CPU Responsiveness",
            subtitle = "Enable One UI high-responsiveness processing profile",
            oem = OemCategory.SAMSUNG,
            enableCmd = "settings put global sem_enhanced_cpu_responsiveness 1",
            resetCmd = "settings put global sem_enhanced_cpu_responsiveness 0",
            readCmd = "settings get global sem_enhanced_cpu_responsiveness",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "samsung_adaptive_120",
            preview = FlagshipPreviewKind.REFRESH,
            title = "Adaptive High Refresh Rate",
            subtitle = "Force One UI motion smoothness mode to High (2)",
            oem = OemCategory.SAMSUNG,
            enableCmd = "settings put secure refresh_rate_mode 2",
            resetCmd = "settings put secure refresh_rate_mode 0",
            readCmd = "settings get secure refresh_rate_mode",
            expectedEnabledValue = "2",
        ),

        // Pixel / AOSP
        FlagshipTweak(
            id = "pixel_window_blurs",
            preview = FlagshipPreviewKind.BLUR,
            title = "System Window Blurs",
            subtitle = "Enable AOSP translucent window blur rendering",
            oem = OemCategory.PIXEL,
            enableCmd = "settings put global disable_window_blurs 0",
            resetCmd = "settings put global disable_window_blurs 1",
            readCmd = "settings get global disable_window_blurs",
            expectedEnabledValue = "0",
        ),
        FlagshipTweak(
            id = "pixel_desktop_mode",
            preview = FlagshipPreviewKind.WINDOWS,
            title = "External Display Desktop Mode",
            subtitle = "Unlock desktop windowing on secondary HDMI/Miracast screens (pair with Force Resizeable & Freeform)",
            oem = OemCategory.PIXEL,
            enableCmd = "settings put global force_desktop_mode_on_external_displays 1",
            resetCmd = "settings put global force_desktop_mode_on_external_displays 0",
            readCmd = "settings get global force_desktop_mode_on_external_displays",
            expectedEnabledValue = "1",
        ),

        // Universal Android
        FlagshipTweak(
            id = "univ_force_120hz",
            preview = FlagshipPreviewKind.REFRESH,
            title = "Force Peak 120Hz Refresh Rate",
            subtitle = "Lock min & peak refresh rate to 120Hz on supported panels",
            oem = OemCategory.UNIVERSAL,
            enableCmd = "settings put system min_refresh_rate 120.0 && settings put system peak_refresh_rate 120.0",
            resetCmd = "settings put system min_refresh_rate 0.0 && settings delete system peak_refresh_rate",
            readCmd = "settings get system min_refresh_rate",
            expectedEnabledValue = "120.0",
        ),
        FlagshipTweak(
            id = "univ_freeform",
            preview = FlagshipPreviewKind.WINDOWS,
            title = "Force Resizeable & Freeform Windows",
            subtitle = "Allow any app to open in split-screen or floating windows",
            oem = OemCategory.UNIVERSAL,
            enableCmd = "settings put global force_resizable_activities 1 && settings put global enable_freeform_support 1",
            resetCmd = "settings put global force_resizable_activities 0 && settings put global enable_freeform_support 0",
            readCmd = "settings get global enable_freeform_support",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "univ_skiavk",
            preview = FlagshipPreviewKind.VULKAN,
            title = "SkiaVK Vulkan UI Renderer",
            subtitle = "Switch HWUI 2D rendering pipeline to Vulkan",
            oem = OemCategory.UNIVERSAL,
            enableCmd = "setprop debug.hwui.renderer skiavk",
            resetCmd = "setprop debug.hwui.renderer \"\"",
            readCmd = "getprop debug.hwui.renderer",
            expectedEnabledValue = "skiavk",
        ),
        FlagshipTweak(
            id = "univ_snappy_anim",
            preview = FlagshipPreviewKind.SPEED,
            title = "0.5× Expressive Animation Speed",
            subtitle = "Snappier window, transition & animator scales",
            oem = OemCategory.UNIVERSAL,
            enableCmd = "settings put global window_animation_scale 0.5 && settings put global transition_animation_scale 0.5 && settings put global animator_duration_scale 0.5",
            resetCmd = "settings put global window_animation_scale 1.0 && settings put global transition_animation_scale 1.0 && settings put global animator_duration_scale 1.0",
            readCmd = "settings get global window_animation_scale",
            expectedEnabledValue = "0.5",
        ),
    )

    suspend fun readStates(tweaks: List<FlagshipTweak>): Map<String, Boolean> = withContext(Dispatchers.IO) {
        val result = mutableMapOf<String, Boolean>()
        for (tweak in tweaks) {
            val cmd = tweak.readCmd
            if (cmd == null) {
                result[tweak.id] = false
                continue
            }
            val (ok, out) = ShizukuProcessHelper.runCommandWithOutput(cmd)
            result[tweak.id] = ok && out.trim().equals(tweak.expectedEnabledValue, ignoreCase = true)
        }
        result
    }

    // Exact reset: original values are saved before a tweak is first applied and put back on disable.
    private class Op(val kind: String, val ns: String, val key: String, val value: String = "") {
        fun id() = if (kind == "settings") "settings:$ns:$key" else "prop:$key"
    }

    private val settingsRe = Regex("""^settings put (system|secure|global) (\S+) (.+)$""")
    private val propRe = Regex("""^setprop (\S+) (.+)$""")

    private fun parseOps(cmd: String): List<Op> = cmd.split("&&").map { it.trim() }.mapNotNull { part ->
        settingsRe.matchEntire(part)?.let { Op("settings", it.groupValues[1], it.groupValues[2], it.groupValues[3].trim().trim('"', '\'')) }
            ?: propRe.matchEntire(part)?.let { Op("prop", "", it.groupValues[1], it.groupValues[2].trim().trim('"', '\'')) }
    }

    private fun quote(v: String) = "'" + v.replace("'", "'\\''") + "'"

    private suspend fun loadSnapshot(): JSONObject = try {
        JSONObject(AppPreferences.get(AppPreferences.FLAGSHIP_SNAPSHOT_JSON, "{}").first())
    } catch (_: Exception) {
        JSONObject()
    }

    private suspend fun saveSnapshot(o: JSONObject) =
        AppPreferences.set(AppPreferences.FLAGSHIP_SNAPSHOT_JSON, o.toString())

    private fun readCurrent(op: Op): String? {
        if (op.kind == "settings") {
            // Shared privilege ladder (API, WRITE_SECURE_SETTINGS, Shizuku/ADB/root shell). "null" keeps the old meaning.
            val ns = SettingsNamespace.fromShell(op.ns) ?: return null
            if (!SystemSettingsRepository.hasShell() && !SystemSettingsRepository.hasSecurePermission()) return null
            return SystemSettingsRepository.readBlocking(ns, op.key) ?: "null"
        }
        val cmd = "getprop ${op.key}"
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput(cmd)
        return if (ok) out.trim() else null
    }

    private suspend fun snapshot(tweak: FlagshipTweak) {
        val snap = loadSnapshot()
        var changed = false
        for (op in parseOps(tweak.enableCmd)) {
            if (snap.has(op.id())) continue
            val cur = readCurrent(op) ?: continue
            snap.put(op.id(), if (op.kind == "settings" && cur == "null") JSONObject.NULL else cur)
            changed = true
        }
        if (changed) saveSnapshot(snap)
    }

    private suspend fun restore(tweak: FlagshipTweak): Boolean {
        val snap = loadSnapshot()
        val ops = parseOps(tweak.enableCmd)
        if (ops.none { snap.has(it.id()) }) return ShizukuProcessHelper.runCommand(tweak.resetCmd)
        var allOk = true
        for (op in ops) {
            val id = op.id()
            if (!snap.has(id)) continue
            val cmd = when {
                op.kind == "settings" && snap.isNull(id) -> "settings delete ${op.ns} ${op.key}"
                op.kind == "settings" -> "settings put ${op.ns} ${op.key} ${quote(snap.getString(id))}"
                else -> "setprop ${op.key} ${quote(snap.optString(id, ""))}"
            }
            if (ShizukuProcessHelper.runCommand(cmd)) {
                snap.remove(id)
                // The original is back, so System Tuner's backup for this key is no longer needed.
                if (op.kind == "settings") SettingsNamespace.fromShell(op.ns)?.let { SystemSettingsRepository.dropBackup(it, op.key) }
            } else allOk = false
        }
        saveSnapshot(snap)
        return allOk
    }

    /** Human-readable reason for the most recent failed apply/restore, or null. */
    @Volatile var lastError: String? = null

    /** True when the last failure was ColorOS/OxygenOS refusing WRITE_SETTINGS to the shell (permission monitoring). */
    @Volatile var permissionBlocked: Boolean = false

    const val PERMISSION_HINT =
        "Android is blocking settings writes. Turn on \"Disable permission monitoring\" in Developer Options, reboot, then try again."

    private fun isBlocked(text: String) =
        text.contains("WRITE_SETTINGS") || text.contains("SecurityException") || text.contains("was not granted")

    /** Writes and deletes a throwaway setting. Returns false (and sets [permissionBlocked]) if writes are refused. */
    suspend fun probeSettingsWrite(): Boolean = withContext(Dispatchers.IO) {
        val (code, out, err) = ShizukuProcessHelper.runCommandDetailed("settings put system spectra_probe 1")
        val text = "$out\n$err"
        val ok = code == 0 && !isBlocked(text)
        permissionBlocked = !ok && isBlocked(text)
        if (ok) ShizukuProcessHelper.runCommand("settings delete system spectra_probe")
        ok
    }

    private suspend fun applyOne(tweak: FlagshipTweak, enable: Boolean): Boolean {
        lastError = null
        if (!enable) return restore(tweak)
        snapshot(tweak)
        // Also record originals in the shared layer so System Tuner's undo and "Restore all" cover Flagship keys.
        SystemSettingsRepository.backupBeforeCommand(tweak.enableCmd)
        val (code, out, err) = ShizukuProcessHelper.runCommandDetailed(tweak.enableCmd)
        val text = "$out\n$err"
        if (isBlocked(text)) {
            permissionBlocked = true
            lastError = PERMISSION_HINT
            return false
        }
        if (code != 0) {
            lastError = "${tweak.title}: " + (text.trim().lines().firstOrNull { it.isNotBlank() }?.take(100) ?: "command failed")
            return false
        }
        // Read back: a write that "succeeds" but is ignored by the system must not look like success.
        val ignored = parseOps(tweak.enableCmd).firstOrNull { readCurrent(it)?.equals(it.value, ignoreCase = true) == false }
        if (ignored != null) {
            lastError = "${tweak.title}: the system ignored ${ignored.key}"
            return false
        }
        permissionBlocked = false
        return true
    }

    /** Dumps device info and every blur/material/glass/stroke/AOD key the phone knows, for troubleshooting. */
    suspend fun diagnostics(): String = withContext(Dispatchers.IO) {
        val pattern = "blur|material|glass|stroke|gauss|aod|capsule|oplus_customize"
        val cmds = listOf(
            "getprop ro.product.model", "getprop ro.build.display.id", "getprop ro.build.version.release",
            "getprop ro.build.version.oplusrom", "getprop ro.build.version.oplusrom.display",
            "settings list system | grep -iE '$pattern'",
            "settings list secure | grep -iE '$pattern'",
            "settings list global | grep -iE '$pattern'",
            "getprop | grep -iE '$pattern'",
        )
        val sb = StringBuilder("Spectra Oplus diagnostics\nwrite access: ${probeSettingsWrite()}\n")
        for (c in cmds) {
            sb.append("\n$ ").append(c).append('\n')
            sb.append(ShizukuProcessHelper.runCommandDetailed(c).let { it.second.ifBlank { it.third.ifBlank { "(none)" } } }).append('\n')
        }
        sb.toString()
    }

    suspend fun applyTweak(tweak: FlagshipTweak, enable: Boolean): Boolean = withContext(Dispatchers.IO) {
        applyOne(tweak, enable)
    }

    suspend fun applyBatch(tweaks: List<FlagshipTweak>, enable: Boolean): Int = withContext(Dispatchers.IO) {
        var success = 0
        for (tweak in tweaks) if (applyOne(tweak, enable)) success++
        success
    }

    private fun systemUiPid(): String =
        ShizukuProcessHelper.runCommandWithOutput("pidof com.android.systemui").second.trim()

    /** Tries each command in turn and succeeds only once SystemUI is running again under a new PID. */
    private suspend fun restartSystemUi(cmds: List<String>): Boolean = withContext(Dispatchers.IO) {
        val before = systemUiPid()
        if (before.isEmpty()) return@withContext cmds.any { ShizukuProcessHelper.runCommand(it) }
        for (cmd in cmds) {
            ShizukuProcessHelper.runCommand(cmd)
            var waited = 0L
            while (waited < 8_000L) {
                delay(500)
                waited += 500
                val now = systemUiPid()
                if (now.isNotEmpty() && now != before) return@withContext true
            }
        }
        false
    }

    suspend fun reloadSystemUi(): Boolean = restartSystemUi(
        listOf(
            "am crash com.android.systemui",
            "am force-stop com.android.systemui",
            "pkill -f com.android.systemui",
            "killall com.android.systemui",
            "su -c 'killall com.android.systemui'",
        ),
    )

    suspend fun forceStopSystemUi(): Boolean = restartSystemUi(
        listOf(
            "am force-stop com.android.systemui",
            "pkill -f com.android.systemui",
            "killall com.android.systemui",
        ),
    )
}
