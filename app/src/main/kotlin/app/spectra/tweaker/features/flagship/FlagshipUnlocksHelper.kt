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
    ORIGINOS("OriginOS / FuntouchOS"),
    NOTHING("Nothing OS"),
    SAMSUNG("Samsung One UI"),
    PIXEL("Pixel / AOSP"),
    UNIVERSAL("Universal"),
}

enum class FlagshipPreviewKind { BLUR, STACK, REFRESH, BRIGHTNESS, CPU, WINDOWS, VULKAN, SPEED, CAPSULE }

enum class OplusAnimLevel(val value: String, val label: String, val summary: String) {
    FLAGSHIP("1", "Flagship · 1", "Full real-time Gaussian blur and flagship system animations."),
    MIDRANGE("2", "Midrange · 2", "Balanced transitions with lighter blur layers."),
    LOW_END("3", "Low end · 3", "Minimal animations and opaque surfaces without live blur."),
    ;

    companion object {
        fun fromValue(raw: String?): OplusAnimLevel? = entries.firstOrNull { it.value == raw?.trim() }
    }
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
    val preview: FlagshipPreviewKind? = null,
)

object FlagshipUnlocksHelper {

    fun detectDefaultOem(): OemCategory {
        val brand = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        return when {
            listOf("oppo", "oneplus", "realme").any { it in brand } -> OemCategory.OPLUS
            listOf("xiaomi", "redmi", "poco").any { it in brand } -> OemCategory.XIAOMI
            listOf("vivo", "iqoo").any { it in brand } -> OemCategory.ORIGINOS
            listOf("nothing", "cmf").any { it in brand } -> OemCategory.NOTHING
            "samsung" in brand -> OemCategory.SAMSUNG
            "google" in brand -> OemCategory.PIXEL
            else -> OemCategory.UNIVERSAL
        }
    }

    val allTweaks: List<FlagshipTweak> = listOf(
        // ColorOS / OxygenOS (TrueColorOS reference feature set)
        FlagshipTweak(
            id = "oplus_cc_glass_blur",
            title = "Control Center Glass Blur",
            subtitle = "Temporary SystemUI Gaussian blur (debug.systemui.gaussblur_level). Restart SystemUI to apply.",
            oem = OemCategory.OPLUS,
            enableCmd = "setprop debug.systemui.gaussblur_level 1",
            resetCmd = "setprop debug.systemui.gaussblur_level ''",
            readCmd = "getprop debug.systemui.gaussblur_level",
            expectedEnabledValue = "1",
            requiresSystemUiReload = true,
        ),
        FlagshipTweak(
            id = "oplus_live_cc_blur",
            title = "Live Control Center Blur",
            subtitle = "Enable translucent material blur across SystemUI panels",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system system_material_blur_enable 1 && settings put system system_material_blur_changed_by_user 1",
            resetCmd = "settings put system system_material_blur_enable 0 && settings put system system_material_blur_changed_by_user 0",
            readCmd = "settings get system system_material_blur_enable",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_live_alert_blur",
            preview = FlagshipPreviewKind.CAPSULE,
            title = "Live Alert Blur",
            subtitle = "Temporary Live Alert / Capsule blur (debug.systemui.anim_level). Restart SystemUI to apply.",
            oem = OemCategory.OPLUS,
            enableCmd = "setprop debug.systemui.anim_level 1",
            resetCmd = "setprop debug.systemui.anim_level ''",
            readCmd = "getprop debug.systemui.anim_level",
            expectedEnabledValue = "1",
            requiresSystemUiReload = true,
        ),
        FlagshipTweak(
            id = "oplus_contour_glow",
            title = "Contour Glow",
            subtitle = "Enable luminous edge stroke borders on cards & sheets",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system system_material_stroke_enable 1",
            resetCmd = "settings put system system_material_stroke_enable 0",
            readCmd = "settings get system system_material_stroke_enable",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_wallpaper_blur",
            preview = FlagshipPreviewKind.BLUR,
            title = "Wallpaper Blur",
            subtitle = "Blur wallpaper & background during app open/close transitions",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put system animationBlurrySwitch 1",
            resetCmd = "settings put system animationBlurrySwitch 0",
            readCmd = "settings get system animationBlurrySwitch",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "oplus_full_screen_aod",
            title = "Full-Screen AOD",
            subtitle = "TrueColorOS 7-key AOD unlock (Full/Partial, Local, Energy override, Panoramic, All-day & Workshop).",
            oem = OemCategory.OPLUS,
            enableCmd = "settings put secure Setting_AodState 2 && " +
                "settings put secure Setting_AodState_Local 1 && " +
                "settings put secure Setting_AodUserEnergySavingSet 0 && " +
                "settings put secure panoramic_aod_enable 1 && " +
                "settings put secure oplus_keyguard_panoramic_aod_support 1 && " +
                "settings put secure oplus_keyguard_panoramic_aod_all_day_support 1 && " +
                "settings put secure oplus_keyguard_workshop_aod_support 1",
            resetCmd = "settings put secure Setting_AodState 0 && " +
                "settings put secure Setting_AodState_Local 0 && " +
                "settings put secure Setting_AodUserEnergySavingSet 0 && " +
                "settings put secure panoramic_aod_enable 0 && " +
                "settings put secure oplus_keyguard_panoramic_aod_support 0 && " +
                "settings put secure oplus_keyguard_panoramic_aod_all_day_support 0 && " +
                "settings put secure oplus_keyguard_workshop_aod_support 0",
            readCmd = "settings get secure Setting_AodState",
            expectedEnabledValue = "2",
            requiresSystemUiReload = true,
        ),

        // Xiaomi / HyperOS (Enki013/hyperosunfcker reference feature set)
        FlagshipTweak(
            id = "xiaomi_120hz",
            preview = FlagshipPreviewKind.REFRESH,
            title = "Force 120Hz Everywhere",
            subtitle = "Set peak_refresh_rate=120, min_refresh_rate=0 and user_refresh_rate=120 across HyperOS apps",
            oem = OemCategory.XIAOMI,
            enableCmd = "settings put system peak_refresh_rate 120 && settings put system min_refresh_rate 0 && settings put system user_refresh_rate 120",
            resetCmd = "settings put system min_refresh_rate 60 && settings delete system user_refresh_rate",
            readCmd = "settings get system user_refresh_rate",
            expectedEnabledValue = "120",
        ),
        FlagshipTweak(
            id = "xiaomi_stacked_recents",
            preview = FlagshipPreviewKind.STACK,
            title = "Stacked Recent Apps",
            subtitle = "Set task_stack_view_layout_style=2 for stacked card recents on supported HyperOS/POCO launchers",
            oem = OemCategory.XIAOMI,
            enableCmd = "settings put global task_stack_view_layout_style 2",
            resetCmd = "settings delete global task_stack_view_layout_style",
            readCmd = "settings get global task_stack_view_layout_style",
            expectedEnabledValue = "2",
        ),
        FlagshipTweak(
            id = "xiaomi_glass_blur",
            preview = FlagshipPreviewKind.BLUR,
            title = "Control Center Blur (Glassy)",
            subtitle = "Experimental: enable persist.sys.background_blur_supported (HyperOS 3.0 and earlier)",
            oem = OemCategory.XIAOMI,
            enableCmd = "setprop persist.sys.background_blur_supported true",
            resetCmd = "setprop persist.sys.background_blur_supported false",
            readCmd = "getprop persist.sys.background_blur_supported",
            expectedEnabledValue = "true",
            requiresSystemUiReload = true,
        ),
        FlagshipTweak(
            id = "xiaomi_view_smoothcorner",
            title = "View Smooth Corners",
            subtitle = "Experimental: persist.sys.support_view_smoothcorner",
            oem = OemCategory.XIAOMI,
            enableCmd = "setprop persist.sys.support_view_smoothcorner true",
            resetCmd = "setprop persist.sys.support_view_smoothcorner false",
            readCmd = "getprop persist.sys.support_view_smoothcorner",
            expectedEnabledValue = "true",
        ),
        FlagshipTweak(
            id = "xiaomi_window_smoothcorner",
            title = "Window Smooth Corners",
            subtitle = "Experimental: persist.sys.support_window_smoothcorner",
            oem = OemCategory.XIAOMI,
            enableCmd = "setprop persist.sys.support_window_smoothcorner true",
            resetCmd = "setprop persist.sys.support_window_smoothcorner false",
            readCmd = "getprop persist.sys.support_window_smoothcorner",
            expectedEnabledValue = "true",
        ),
        FlagshipTweak(
            id = "xiaomi_mi_shadow",
            title = "MI Shadow Renderer",
            subtitle = "Experimental: persist.sys.mi_shadow_supported",
            oem = OemCategory.XIAOMI,
            enableCmd = "setprop persist.sys.mi_shadow_supported true",
            resetCmd = "setprop persist.sys.mi_shadow_supported false",
            readCmd = "getprop persist.sys.mi_shadow_supported",
            expectedEnabledValue = "true",
        ),
        FlagshipTweak(
            id = "xiaomi_blur_default",
            title = "Default Blur Status",
            subtitle = "Experimental: persist.sys.background_blur_status_default",
            oem = OemCategory.XIAOMI,
            enableCmd = "setprop persist.sys.background_blur_status_default true",
            resetCmd = "setprop persist.sys.background_blur_status_default false",
            readCmd = "getprop persist.sys.background_blur_status_default",
            expectedEnabledValue = "true",
        ),
        FlagshipTweak(
            id = "xiaomi_blur_noise",
            title = "Blur Noise",
            subtitle = "Experimental: persist.sys.add_blurnoise_supported",
            oem = OemCategory.XIAOMI,
            enableCmd = "setprop persist.sys.add_blurnoise_supported true",
            resetCmd = "setprop persist.sys.add_blurnoise_supported false",
            readCmd = "getprop persist.sys.add_blurnoise_supported",
            expectedEnabledValue = "true",
        ),
        FlagshipTweak(
            id = "xiaomi_device_level",
            title = "Enhanced Device Level List",
            subtitle = "Experimental: system/deviceLevelList = v:1,c:3,g:3",
            oem = OemCategory.XIAOMI,
            enableCmd = "settings put system deviceLevelList v:1,c:3,g:3",
            resetCmd = "settings delete system deviceLevelList",
            readCmd = "settings get system deviceLevelList",
            expectedEnabledValue = "v:1,c:3,g:3",
        ),
        FlagshipTweak(
            id = "xiaomi_linkage_state",
            title = "Linkage State",
            subtitle = "Experimental: secure/linkage_state = 1",
            oem = OemCategory.XIAOMI,
            enableCmd = "settings put secure linkage_state 1",
            resetCmd = "settings delete secure linkage_state",
            readCmd = "settings get secure linkage_state",
            expectedEnabledValue = "1",
        ),

        // OriginOS / FuntouchOS (cameleonnbss/originos-toolkit)
        FlagshipTweak(
            id = "originos_max_hz",
            preview = FlagshipPreviewKind.REFRESH,
            title = "Force Max Refresh Rate (144Hz)",
            subtitle = "Pin peak & min refresh rate to 144Hz to bypass OriginOS per-app clamps",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put system peak_refresh_rate 144.0 && settings put system min_refresh_rate 144.0",
            resetCmd = "settings delete system peak_refresh_rate && settings delete system min_refresh_rate",
            readCmd = "settings get system min_refresh_rate",
            expectedEnabledValue = "144.0",
        ),
        FlagshipTweak(
            id = "originos_hz_overlay",
            title = "Live Refresh Rate Overlay",
            subtitle = "Show current display refresh rate in the corner of the screen",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put system show_refresh_rate 1",
            resetCmd = "settings put system show_refresh_rate 0",
            readCmd = "settings get system show_refresh_rate",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "originos_fast_anim",
            preview = FlagshipPreviewKind.SPEED,
            title = "Fast Animation Speed (0.5×)",
            subtitle = "Cut window, transition and animator duration scales in half",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put global window_animation_scale 0.5 && settings put global transition_animation_scale 0.5 && settings put global animator_duration_scale 0.5",
            resetCmd = "settings put global window_animation_scale 1.0 && settings put global transition_animation_scale 1.0 && settings put global animator_duration_scale 1.0",
            readCmd = "settings get global window_animation_scale",
            expectedEnabledValue = "0.5",
        ),
        FlagshipTweak(
            id = "originos_no_blurs",
            preview = FlagshipPreviewKind.BLUR,
            title = "Disable Window Blurs",
            subtitle = "Turn off compositor window blurs for lower GPU load and smoother UI",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put global disable_window_blurs 1",
            resetCmd = "settings put global disable_window_blurs 0",
            readCmd = "settings get global disable_window_blurs",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "originos_force_gpu",
            title = "Force GPU Rendering",
            subtitle = "Force 2D hardware rendering via GPU (global/force_gpu_rendering)",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put global force_gpu_rendering 1",
            resetCmd = "settings put global force_gpu_rendering 0",
            readCmd = "settings get global force_gpu_rendering",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "originos_wifi_scan_off",
            title = "Disable Wi-Fi Background Scanning",
            subtitle = "Stop background Wi-Fi scanning when Wi-Fi is off",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put global wifi_scan_always_enabled 0",
            resetCmd = "settings put global wifi_scan_always_enabled 1",
            readCmd = "settings get global wifi_scan_always_enabled",
            expectedEnabledValue = "0",
        ),
        FlagshipTweak(
            id = "originos_bt_scan_off",
            title = "Disable Bluetooth Scanning",
            subtitle = "Stop background BLE scanning when Bluetooth is off",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put global ble_scan_always_enabled 0",
            resetCmd = "settings put global ble_scan_always_enabled 1",
            readCmd = "settings get global ble_scan_always_enabled",
            expectedEnabledValue = "0",
        ),
        FlagshipTweak(
            id = "originos_mobile_data_off",
            title = "Disable Mobile Data Always On",
            subtitle = "Let cellular radio sleep when connected to Wi-Fi",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put global mobile_data_always_active 0",
            resetCmd = "settings put global mobile_data_always_active 1",
            readCmd = "settings get global mobile_data_always_active",
            expectedEnabledValue = "0",
        ),
        FlagshipTweak(
            id = "originos_app_standby",
            title = "Enable App Standby",
            subtitle = "Ensure unused apps are throttled by Android App Standby",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put global app_standby_enabled 1",
            resetCmd = "settings put global app_standby_enabled 0",
            readCmd = "settings get global app_standby_enabled",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "originos_battery_saver_30",
            title = "Battery Saver at 30%",
            subtitle = "Automatically trigger Battery Saver when battery drops to 30%",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put global low_power_trigger_level 30",
            resetCmd = "settings delete global low_power_trigger_level",
            readCmd = "settings get global low_power_trigger_level",
            expectedEnabledValue = "30",
        ),
        FlagshipTweak(
            id = "originos_private_dns",
            title = "Private DNS (AdGuard)",
            subtitle = "Use encrypted DNS (dns.adguard-dns.com) to block ads and trackers",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put global private_dns_mode hostname && settings put global private_dns_specifier dns.adguard-dns.com",
            resetCmd = "settings put global private_dns_mode opportunistic && settings delete global private_dns_specifier",
            readCmd = "settings get global private_dns_specifier",
            expectedEnabledValue = "dns.adguard-dns.com",
        ),
        FlagshipTweak(
            id = "originos_ad_tracking_off",
            title = "Disable Ad Tracking",
            subtitle = "Set secure/limit_ad_tracking=1 to opt out of ad personalization",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put secure limit_ad_tracking 1",
            resetCmd = "settings put secure limit_ad_tracking 0",
            readCmd = "settings get secure limit_ad_tracking",
            expectedEnabledValue = "1",
        ),
        FlagshipTweak(
            id = "originos_hide_lockscreen",
            title = "Hide Sensitive Lockscreen Content",
            subtitle = "Hide private notification details on the lock screen",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put secure lock_screen_allow_private_notifications 0",
            resetCmd = "settings put secure lock_screen_allow_private_notifications 1",
            readCmd = "settings get secure lock_screen_allow_private_notifications",
            expectedEnabledValue = "0",
        ),
        FlagshipTweak(
            id = "originos_wide_back",
            title = "Extra-Wide Back Gesture",
            subtitle = "Enable wider edge swipe zone for gesture back navigation",
            oem = OemCategory.ORIGINOS,
            enableCmd = "cmd overlay enable --user 0 com.android.internal.systemui.navbar.gestural_extra_wide_back && cmd overlay disable --user 0 com.android.internal.systemui.navbar.gestural",
            resetCmd = "cmd overlay enable --user 0 com.android.internal.systemui.navbar.gestural && cmd overlay disable --user 0 com.android.internal.systemui.navbar.gestural_extra_wide_back",
        ),
        FlagshipTweak(
            id = "originos_no_immersive_prompt",
            title = "Skip Immersive Mode Prompt",
            subtitle = "Suppress full-screen confirmation dialogs inside games and videos",
            oem = OemCategory.ORIGINOS,
            enableCmd = "settings put secure immersive_mode_confirmations confirmed",
            resetCmd = "settings delete secure immersive_mode_confirmations",
            readCmd = "settings get secure immersive_mode_confirmations",
            expectedEnabledValue = "confirmed",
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
        FlagshipTweak(
            id = "samsung_airplane_keep_radios",
            title = "Keep Wireless in Airplane Mode",
            subtitle = "Keep Wi-Fi, Bluetooth & NFC enabled when Airplane Mode turns on",
            oem = OemCategory.SAMSUNG,
            enableCmd = "settings put global airplane_mode_radios cell,wimax",
            resetCmd = "settings put global airplane_mode_radios cell,bluetooth,wifi,nfc,wimax",
            readCmd = "settings get global airplane_mode_radios",
            expectedEnabledValue = "cell,wimax",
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

    const val ANIM_LEVEL_PROP = "persist.sys.oplus.anim_level"

    suspend fun readOplusAnimLevel(): OplusAnimLevel? = withContext(Dispatchers.IO) {
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("getprop $ANIM_LEVEL_PROP")
        if (ok) OplusAnimLevel.fromValue(out) else null
    }

    suspend fun applyOplusAnimLevel(level: OplusAnimLevel): Boolean = withContext(Dispatchers.IO) {
        lastError = null
        val (code, out, err) = ShizukuProcessHelper.runCommandDetailed("setprop $ANIM_LEVEL_PROP ${level.value}")
        if (code != 0) {
            val detail = "$out\n$err".trim().lines().firstOrNull { it.isNotBlank() }
            lastError = detail ?: "persist.sys.* requires root access on most ColorOS/OxygenOS builds."
            return@withContext false
        }
        val verified = readOplusAnimLevel()
        if (verified != level) {
            lastError = "The system ignored $ANIM_LEVEL_PROP (requires root on most builds)."
            return@withContext false
        }
        true
    }
}
