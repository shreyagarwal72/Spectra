// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.features.flagship

import android.os.Build
import com.coolappstore.spectra.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class OemCategory(val label: String) {
    OPLUS("ColorOS / OxygenOS"),
    XIAOMI("Xiaomi / HyperOS"),
    SAMSUNG("Samsung One UI"),
    PIXEL("Pixel / AOSP"),
    UNIVERSAL("Universal"),
}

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
        // ── ColorOS / OxygenOS (Z Tweaks + Oplus Flagship Unlocks) ────────────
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
            enableCmd = "settings put system system_material_blur_enable 1",
            resetCmd = "settings put system system_material_blur_enable 0",
            readCmd = "settings get system system_material_blur_enable",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_matte_notif",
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
            title = "Horizon / Edge Notification Light",
            subtitle = "Enable curved edge ambient glow for incoming alerts",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system oplus_customize_aod_curved_display_notification_switch 1",
            resetCmd = "settings put system oplus_customize_aod_curved_display_notification_switch 0",
            readCmd = "settings get system oplus_customize_aod_curved_display_notification_switch",
            expectedEnabledValue = "1",
        ),

        // ── Xiaomi / HyperOS ──────────────────────────────────────────────────
        FlagshipTweak(
            id = "xiaomi_blur",
            title = "HyperOS Advanced Blur",
            subtitle = "Enable Control Center & folder background blur",
            oem = OemCategory.XIAOMI,
            enableCmd = "settings put system background_blur_enable 1 && setprop persist.sys.background_blur_supported true",
            resetCmd = "settings put system background_blur_enable 0 && setprop persist.sys.background_blur_supported false",
            readCmd = "settings get system background_blur_enable",
            expectedEnabledValue = "1",
            requiresSystemUiReload = true,
        ),
        FlagshipTweak(
            id = "xiaomi_stacked_recents",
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
            title = "Global 120Hz Refresh Rate",
            subtitle = "Force 120Hz across HyperOS / MIUI apps",
            oem = OemCategory.XIAOMI,
            enableCmd = "settings put system user_refresh_rate 120 && settings put system min_refresh_rate 120.0",
            resetCmd = "settings delete system user_refresh_rate && settings put system min_refresh_rate 0.0",
            readCmd = "settings get system user_refresh_rate",
            expectedEnabledValue = "120",
        ),

        // ── Samsung One UI ────────────────────────────────────────────────────
        FlagshipTweak(
            id = "samsung_extra_brightness",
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
            title = "Adaptive High Refresh Rate",
            subtitle = "Force One UI motion smoothness mode to High (2)",
            oem = OemCategory.SAMSUNG,
            enableCmd = "settings put secure refresh_rate_mode 2",
            resetCmd = "settings put secure refresh_rate_mode 0",
            readCmd = "settings get secure refresh_rate_mode",
            expectedEnabledValue = "2",
        ),

        // ── Pixel / AOSP ──────────────────────────────────────────────────────
        FlagshipTweak(
            id = "pixel_window_blurs",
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
            title = "External Display Desktop Mode",
            subtitle = "Unlock desktop windowing on secondary HDMI/Miracast screens",
            oem = OemCategory.PIXEL,
            enableCmd = "settings put global force_desktop_mode_on_external_displays 1 && settings put global enable_freeform_support 1",
            resetCmd = "settings put global force_desktop_mode_on_external_displays 0 && settings put global enable_freeform_support 0",
            readCmd = "settings get global force_desktop_mode_on_external_displays",
            expectedEnabledValue = "1",
        ),

        // ── Universal Android ─────────────────────────────────────────────────
        FlagshipTweak(
            id = "univ_force_120hz",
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
            title = "SkiaVK Vulkan UI Renderer",
            subtitle = "Switch HWUI 2D rendering pipeline to Vulkan",
            oem = OemCategory.UNIVERSAL,
            enableCmd = "setprop debug.hwui.renderer skiavk",
            resetCmd = "setprop debug.hwui.renderer skiagl",
            readCmd = "getprop debug.hwui.renderer",
            expectedEnabledValue = "skiavk",
        ),
        FlagshipTweak(
            id = "univ_snappy_anim",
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

    suspend fun applyTweak(tweak: FlagshipTweak, enable: Boolean): Boolean = withContext(Dispatchers.IO) {
        ShizukuProcessHelper.runCommand(if (enable) tweak.enableCmd else tweak.resetCmd)
    }

    suspend fun applyBatch(tweaks: List<FlagshipTweak>, enable: Boolean): Int = withContext(Dispatchers.IO) {
        var success = 0
        for (tweak in tweaks) {
            if (ShizukuProcessHelper.runCommand(if (enable) tweak.enableCmd else tweak.resetCmd)) {
                success++
            }
        }
        success
    }

    suspend fun reloadSystemUi(): Boolean = withContext(Dispatchers.IO) {
        val (ok, _) = ShizukuProcessHelper.runCommandWithOutput("am crash com.android.systemui")
        if (ok) return@withContext true
        ShizukuProcessHelper.runCommand("killall com.android.systemui || su -c 'killall com.android.systemui'")
    }
}
