// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.shared

import app.spectra.tweaker.BuildConfig
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/** The backup file contents, shared by the M3E and COUI Settings screens. */
suspend fun buildSettingsBackup(): JSONObject {
    val json = JSONObject()
    json.put("app", "spectra")
    json.put("version", BuildConfig.VERSION_NAME)
    json.put("dynamic_color", AppPreferences.get(AppPreferences.DYNAMIC_COLOR, true).first())
    json.put("dark_theme", AppPreferences.get(AppPreferences.DARK_THEME, 0).first())
    json.put("amoled_enabled", AppPreferences.get(AppPreferences.AMOLED_ENABLED, false).first())
    json.put("bloom_enabled", AppPreferences.get(AppPreferences.BLOOM_ENABLED, false).first())
    json.put("ui_style", AppPreferences.get(AppPreferences.UI_STYLE, "M3E").first())
    json.put("app_font", AppPreferences.get(AppPreferences.APP_FONT, "SPECTRA").first())
    json.put("launch_animation_style", AppPreferences.get(AppPreferences.LAUNCH_ANIMATION_STYLE, "M3E").first())
    json.put("font_preset", AppPreferences.get(AppPreferences.FONT_PRESET, "SIGNATURE").first())
    json.put("color_style", AppPreferences.get(AppPreferences.COLOR_STYLE, "EXPRESSIVE").first())
    json.put("custom_primary_color", AppPreferences.get(AppPreferences.CUSTOM_PRIMARY_COLOR, "").first())
    json.put("icon_style_solid", AppPreferences.get(AppPreferences.ICON_STYLE_SOLID, true).first())
    json.put("legacy_slider_ui", AppPreferences.get(AppPreferences.LEGACY_SLIDER_UI, false).first())
    json.put("shake_torch_enabled", AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false).first())
    json.put("twist_camera_enabled", AppPreferences.get(AppPreferences.TWIST_CAMERA_ENABLED, false).first())
    json.put("custom_haptics_enabled", AppPreferences.get(AppPreferences.CUSTOM_HAPTICS_ENABLED, false).first())
    json.put("double_tap_back_enabled", AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_ENABLED, false).first())
    json.put("flip_dnd_enabled", AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false).first())
    return json
}
