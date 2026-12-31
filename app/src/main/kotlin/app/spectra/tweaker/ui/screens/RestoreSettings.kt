// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.data.AppPreferences
import org.json.JSONObject

/** Applies a Spectra settings backup. Throws if the text is not valid JSON. */
internal suspend fun restoreSettings(text: String) {
    val json = JSONObject(text)
    if (json.has("dynamic_color")) AppPreferences.set(AppPreferences.DYNAMIC_COLOR, json.getBoolean("dynamic_color"))
    if (json.has("dark_theme")) AppPreferences.set(AppPreferences.DARK_THEME, json.getInt("dark_theme"))
    if (json.has("amoled_enabled")) AppPreferences.set(AppPreferences.AMOLED_ENABLED, json.getBoolean("amoled_enabled"))
    if (json.has("bloom_enabled")) AppPreferences.set(AppPreferences.BLOOM_ENABLED, json.getBoolean("bloom_enabled"))
    if (json.has("ui_style")) AppPreferences.set(AppPreferences.UI_STYLE, json.getString("ui_style"))
    if (json.has("app_font")) AppPreferences.set(AppPreferences.APP_FONT, json.getString("app_font"))
    if (json.has("launch_animation_style")) AppPreferences.set(AppPreferences.LAUNCH_ANIMATION_STYLE, json.getString("launch_animation_style"))
    if (json.has("font_preset")) AppPreferences.set(AppPreferences.FONT_PRESET, json.getString("font_preset"))
    if (json.has("color_style")) AppPreferences.set(AppPreferences.COLOR_STYLE, json.getString("color_style"))
    if (json.has("custom_primary_color")) AppPreferences.set(AppPreferences.CUSTOM_PRIMARY_COLOR, json.getString("custom_primary_color"))
    if (json.has("icon_style_solid")) AppPreferences.set(AppPreferences.ICON_STYLE_SOLID, json.getBoolean("icon_style_solid"))
    if (json.has("legacy_slider_ui")) AppPreferences.set(AppPreferences.LEGACY_SLIDER_UI, json.getBoolean("legacy_slider_ui"))
    if (json.has("shake_torch_enabled")) AppPreferences.set(AppPreferences.SHAKE_TORCH_ENABLED, json.getBoolean("shake_torch_enabled"))
    if (json.has("twist_camera_enabled")) AppPreferences.set(AppPreferences.TWIST_CAMERA_ENABLED, json.getBoolean("twist_camera_enabled"))
    if (json.has("custom_haptics_enabled")) AppPreferences.set(AppPreferences.CUSTOM_HAPTICS_ENABLED, json.getBoolean("custom_haptics_enabled"))
    if (json.has("double_tap_back_enabled")) AppPreferences.set(AppPreferences.DOUBLE_TAP_BACK_ENABLED, json.getBoolean("double_tap_back_enabled"))
    if (json.has("flip_dnd_enabled")) AppPreferences.set(AppPreferences.FLIP_DND_ENABLED, json.getBoolean("flip_dnd_enabled"))
}
