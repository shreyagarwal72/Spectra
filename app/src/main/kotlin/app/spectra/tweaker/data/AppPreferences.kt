// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "spectra_prefs")

object AppPreferences {
    private lateinit var context: Context

    fun init(ctx: Context) { context = ctx.applicationContext }

    val SHAKE_TORCH_ENABLED = booleanPreferencesKey("shake_torch_enabled")
    val SHAKE_SENSITIVITY = floatPreferencesKey("shake_sensitivity")
    val SHAKE_PROXIMITY_ENABLED = booleanPreferencesKey("shake_proximity_enabled")
    val TWIST_CAMERA_ENABLED = booleanPreferencesKey("twist_camera_enabled")
    val TWIST_SENSITIVITY = floatPreferencesKey("twist_sensitivity")
    val TWIST_PROXIMITY_ENABLED = booleanPreferencesKey("twist_proximity_enabled")
    val CUSTOM_HAPTICS_ENABLED = booleanPreferencesKey("custom_haptics_enabled")
    /** 0 = full, 1 = subtle, 2 = off. */
    val MOTION_LEVEL = intPreferencesKey("motion_level")
    val HAPTICS_TAP_INTENSITY = intPreferencesKey("haptics_tap_intensity")
    val HAPTICS_SCROLL_INTENSITY = intPreferencesKey("haptics_scroll_intensity")
    val HAPTICS_SCROLL_ENABLED = booleanPreferencesKey("haptics_scroll_enabled")
    val HAPTICS_PATTERN = stringPreferencesKey("haptics_pattern")
    val HAPTICS_SCROLL_PATTERN = stringPreferencesKey("haptics_scroll_pattern")
    val HAPTICS_EXCLUDED_APPS = stringSetPreferencesKey("haptics_excluded_apps")
    /** Device state, not a preference: never put these two in backups. */
    val HAPTICS_SYSTEM_MUTED = booleanPreferencesKey("haptics_system_muted")
    val HAPTICS_SYSTEM_ORIGINAL = stringPreferencesKey("haptics_system_original")
    val TAP_SOUND_ENABLED = booleanPreferencesKey("tap_sound_enabled")
    val TAP_SOUND_URI = stringPreferencesKey("tap_sound_uri")
    val LOCK_SOUND_ENABLED = booleanPreferencesKey("lock_sound_enabled")
    val UNLOCK_SOUND_ENABLED = booleanPreferencesKey("unlock_sound_enabled")
    val LOCK_SOUND_URI = stringPreferencesKey("lock_sound_uri")
    val UNLOCK_SOUND_URI = stringPreferencesKey("unlock_sound_uri")
    val MUSIC_LIGHT_ENABLED = booleanPreferencesKey("music_light_enabled")
    val MUSIC_VIBRATE_ENABLED = booleanPreferencesKey("music_vibrate_enabled")
    val MUSIC_LIGHT_SENSITIVITY = floatPreferencesKey("music_light_sensitivity")
    val MUSIC_VIBRATION_INTENSITY = intPreferencesKey("music_vibration_intensity")
    val MUSIC_SPEED_SENSITIVITY = floatPreferencesKey("music_speed_sensitivity")
    val MUSIC_BLINK_DURATION_MS = intPreferencesKey("music_blink_duration_ms")
    val AUTO_REBOOT_ENABLED = booleanPreferencesKey("auto_reboot_enabled")
    val AUTO_REBOOT_TIME = stringPreferencesKey("auto_reboot_time")
    val AUTO_REBOOT_DAYS = stringPreferencesKey("auto_reboot_days")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val DARK_THEME = intPreferencesKey("dark_theme")
    val AMOLED_ENABLED = booleanPreferencesKey("spectra_amoled_enabled")
    val BLOOM_ENABLED = booleanPreferencesKey("spectra_bloom_enabled")
    val APP_FONT = stringPreferencesKey("spectra_app_font")
    val UI_STYLE = stringPreferencesKey("spectra_ui_style")
    val FONT_PRESET = stringPreferencesKey("spectra_font_preset")
    val COLOR_STYLE = stringPreferencesKey("spectra_color_style")
    val EXPRESSIVE_SHAPES_ENABLED = booleanPreferencesKey("spectra_expressive_shapes_enabled")
    val EXPRESSIVE_HEADER_ENABLED = booleanPreferencesKey("spectra_expressive_header_enabled")
    // Beta: bento tile grid on Home with a full page per category. Default off.
    val HOME_BENTO_BETA = booleanPreferencesKey("spectra_home_bento_beta")
    /** Bento tile colors: "theme" follows the app palette, "soft" gives each tile its own muted hue. */
    val BENTO_COLOR_STYLE = stringPreferencesKey("spectra_bento_color_style")
    /** Winter Spectrum decorations: "auto", "on" or "off". */
    val HOLIDAY_TILT = booleanPreferencesKey("spectra_holiday_tilt")
    val HOLIDAY_THEME = stringPreferencesKey("spectra_holiday_theme")
    val HOME_WATERMARK_GLYPHS_ENABLED = booleanPreferencesKey("spectra_home_watermark_glyphs_enabled")
    val SCREENSHOT_BLOCK_ENABLED = booleanPreferencesKey("screenshot_block_enabled")
    val NAVBAR_OVERLAY_ENABLED = booleanPreferencesKey("navbar_overlay_enabled")
    val NAVBAR_STYLE = stringPreferencesKey("navbar_style")
    val NAVBAR_PILL_COLOR = stringPreferencesKey("navbar_pill_color")
    val NAVBAR_PILL_OPACITY = floatPreferencesKey("navbar_pill_opacity")
    val NAVBAR_HEIGHT = floatPreferencesKey("navbar_height")
    val VOLUME_STYLE = stringPreferencesKey("volume_style")
    val VOLUME_COLOR = stringPreferencesKey("volume_color")
    val VOLUME_CORNER_RADIUS = floatPreferencesKey("volume_corner_radius")
    val VOLUME_OPACITY = floatPreferencesKey("volume_opacity")
    val VOLUME_EDGE = stringPreferencesKey("volume_edge")
    val VOLUME_TIMEOUT_MS = longPreferencesKey("volume_timeout_ms")
    val VOLUME_USE_DYNAMIC_COLOR = booleanPreferencesKey("volume_use_dynamic_color")
    val VOLUME_HAPTICS = booleanPreferencesKey("volume_haptics")
    val ADB_AUTO_CONNECT = booleanPreferencesKey("adb_auto_connect")
    val ADB_START_SHIZUKU = booleanPreferencesKey("adb_start_shizuku")
    val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
    val SFX_VOLUME = floatPreferencesKey("sfx_volume")
    val SFX_TAPS = booleanPreferencesKey("sfx_taps")
    val TIME_MACHINE_AUTO = booleanPreferencesKey("time_machine_auto")

    val timeMachineAuto: Flow<Boolean> get() = context.dataStore.data.map { it[TIME_MACHINE_AUTO] ?: false }

    suspend fun setTimeMachineAuto(enabled: Boolean) {
        context.dataStore.edit { it[TIME_MACHINE_AUTO] = enabled }
    }
    val SFX_TOGGLES = booleanPreferencesKey("sfx_toggles")
    val SFX_NAV = booleanPreferencesKey("sfx_nav")
    val SFX_STATUS = booleanPreferencesKey("sfx_status")
    val VOLUME_SHOW_LIVE_CAPTION = booleanPreferencesKey("volume_show_live_caption")
    /** Opens the extra controls (media keys, boost, DND, output, per-app, sleep) with the panel. Off by default. */
    val VOLUME_MORE_OPTIONS = booleanPreferencesKey("volume_more_options")
    val POWER_MENU_ENABLED = booleanPreferencesKey("power_menu_enabled")
    /** Power menu trigger: "off", "assistant" or "cover". Only one can be active. */
    val POWER_MENU_TRIGGER = stringPreferencesKey("power_menu_trigger")
    /** Original global power_button_long_press value saved before Assistant mode ("" = nothing saved, "__unset__" = key was absent). */
    val POWER_MENU_SAVED_LONG_PRESS = stringPreferencesKey("power_menu_saved_long_press")
    /** Blur strength behind the power menu, in dp. */
    val POWER_MENU_BLUR_DP = floatPreferencesKey("power_menu_blur_dp")
    /** Dim amount (0..0.8) drawn over the blurred background. */
    val POWER_MENU_DIM = floatPreferencesKey("power_menu_dim")
    /** Skip native window blur and always use a blurred screenshot (escape hatch if the ROM reports blur but does not draw it). */
    val POWER_MENU_FORCE_SHOT_BLUR = booleanPreferencesKey("power_menu_force_shot_blur")
    /** Real package / class / title of the system power dialog, learned on this phone. */
    val POWER_MENU_SIG_PKG = stringPreferencesKey("power_menu_sig_pkg")
    val POWER_MENU_SIG_CLASS = stringPreferencesKey("power_menu_sig_class")
    val POWER_MENU_SIG_TEXT = stringPreferencesKey("power_menu_sig_text")

    // Fake Shutdown
    val FAKE_SHUTDOWN_ENABLED = booleanPreferencesKey("fake_shutdown_enabled")
    val FAKE_SHUTDOWN_AUTO_TRIGGER = booleanPreferencesKey("fake_shutdown_auto_trigger")
    val FAKE_SHUTDOWN_ALWAYS_ACTIVE = booleanPreferencesKey("fake_shutdown_always_active")
    val FAKE_SHUTDOWN_ROUTE_POWER_MENU = booleanPreferencesKey("fake_shutdown_route_power_menu")
    val FAKE_SHUTDOWN_STYLE = stringPreferencesKey("fake_shutdown_style") // "pixel", "samsung", "minimal", "battery_died"
    val FAKE_SHUTDOWN_ALLOW_ALARMS = booleanPreferencesKey("fake_shutdown_allow_alarms")
    val FAKE_SHUTDOWN_HIDE_CALLS = booleanPreferencesKey("fake_shutdown_hide_calls")
    val FAKE_SHUTDOWN_CHARGING_UI = booleanPreferencesKey("fake_shutdown_charging_ui")
    val FAKE_SHUTDOWN_MAX_DURATION_MIN = intPreferencesKey("fake_shutdown_max_duration_min") // 0 = unlimited, default 60
    val FAKE_SHUTDOWN_PIN = stringPreferencesKey("fake_shutdown_pin")
    val FAKE_SHUTDOWN_DURESS_PIN = stringPreferencesKey("fake_shutdown_duress_pin")
    val FAKE_SHUTDOWN_BIOMETRIC_EXIT = booleanPreferencesKey("fake_shutdown_biometric_exit")
    val FAKE_SHUTDOWN_INTRUDER_ON_FAIL = booleanPreferencesKey("fake_shutdown_intruder_on_fail")
    /** Page/shared-element animation speed: 0.5 (fast) .. 2.0 (slow), 1.0 default. */
    val ANIMATION_SPEED_SCALE = floatPreferencesKey("animation_speed_scale")
    val NAVBAR_BLUR_ENABLED = booleanPreferencesKey("navbar_blur_enabled")
    val HEADER_BLUR_ENABLED = booleanPreferencesKey("header_blur_enabled")
    val NAVBAR_LABELS_ENABLED = booleanPreferencesKey("navbar_labels_enabled")
    val LIVE_ACTIONS_ENABLED = booleanPreferencesKey("live_actions_enabled")

    // Screensaver — extended
    val SCREENSAVER_THEME = stringPreferencesKey("screensaver_theme")
    val SCREENSAVER_COLOR = stringPreferencesKey("screensaver_color")
    val SCREENSAVER_SIZE = floatPreferencesKey("screensaver_size")
    val SCREENSAVER_FADE_DURATION = intPreferencesKey("screensaver_fade_duration")
    val SCREENSAVER_MOVE_ENABLED = booleanPreferencesKey("screensaver_move_enabled")
    val SCREENSAVER_MOVE_SPEED = intPreferencesKey("screensaver_move_speed")
    val SCREENSAVER_CLOCK_STYLE = stringPreferencesKey("screensaver_clock_style")
    val SCREENSAVER_CLOCK_COLOR = stringPreferencesKey("screensaver_clock_color")
    val SCREENSAVER_SHOW_BATTERY = booleanPreferencesKey("screensaver_show_battery")
    val SCREENSAVER_SHOW_DATE = booleanPreferencesKey("screensaver_show_date")
    val SCREENSAVER_BURN_IN_ENABLED = booleanPreferencesKey("screensaver_burn_in_enabled")
    val SCREENSAVER_BURN_IN_INTERVAL = intPreferencesKey("screensaver_burn_in_interval")

    // Moto Screen Saver
    val SCREENSAVER_MOTO_GLOW_COLOR = stringPreferencesKey("ss_moto_glow_color")
    val SCREENSAVER_MOTO_TEXT_COLOR = stringPreferencesKey("ss_moto_text_color")
    val SCREENSAVER_MOTO_ARC_COLOR = stringPreferencesKey("ss_moto_arc_color")
    val SCREENSAVER_MOTO_BRANDING_TEXT = stringPreferencesKey("ss_moto_branding_text")
    val SCREENSAVER_MOTO_SHOW_BRANDING = booleanPreferencesKey("ss_moto_show_branding")
    val SCREENSAVER_MOTO_SHOW_ARC = booleanPreferencesKey("ss_moto_show_arc")
    val SCREENSAVER_MOTO_GLOW_SIZE = floatPreferencesKey("ss_moto_glow_size")
    val SCREENSAVER_MOTO_PULSE_SPEED = floatPreferencesKey("ss_moto_pulse_speed")
    val SCREENSAVER_MOTO_BG_COLOR = stringPreferencesKey("ss_moto_bg_color")
    val SCREENSAVER_MOTO_FONT_SIZE = floatPreferencesKey("ss_moto_font_size")
    val SCREENSAVER_MOTO_CUSTOM_PCT = intPreferencesKey("ss_moto_custom_pct")
    val SCREENSAVER_MOTO_USE_REAL_PCT = booleanPreferencesKey("ss_moto_use_real_pct")
    val SCREENSAVER_MOTO_ARC_PROGRESS = booleanPreferencesKey("ss_moto_arc_progress")
    val SCREENSAVER_MOTO_GLOW_LAYERS = intPreferencesKey("ss_moto_glow_layers")
    // Extended Moto customisation
    val SCREENSAVER_MOTO_GLOW_INTENSITY = floatPreferencesKey("ss_moto_glow_intensity")
    val SCREENSAVER_MOTO_GLOW_SHAPE = stringPreferencesKey("ss_moto_glow_shape")       // "Circle"|"Oval"|"Wide Oval"
    val SCREENSAVER_MOTO_SECONDARY_GLOW = booleanPreferencesKey("ss_moto_secondary_glow")
    val SCREENSAVER_MOTO_SECONDARY_COLOR = stringPreferencesKey("ss_moto_secondary_color")
    val SCREENSAVER_MOTO_BG_VIGNETTE = booleanPreferencesKey("ss_moto_bg_vignette")
    val SCREENSAVER_MOTO_BOLT_STYLE = stringPreferencesKey("ss_moto_bolt_style")       // "Filled"|"Outline"|"None"
    val SCREENSAVER_MOTO_PCT_SUFFIX_STYLE = stringPreferencesKey("ss_moto_pct_suffix_style") // "%"|"Percent"|"None"
    val SCREENSAVER_MOTO_SHOW_CHARGING_TEXT = booleanPreferencesKey("ss_moto_show_charging_text")
    val SCREENSAVER_MOTO_CHARGING_TEXT = stringPreferencesKey("ss_moto_charging_text")
    val SCREENSAVER_MOTO_ARC_STROKE_WIDTH = floatPreferencesKey("ss_moto_arc_stroke")
    val SCREENSAVER_MOTO_ANIMATION_STYLE = stringPreferencesKey("ss_moto_anim_style")       // "Pulse"|"Breathe"|"Ripple"|"Static"
    val SCREENSAVER_MOTO_GLOW_OFFSET_Y = floatPreferencesKey("ss_moto_glow_offset_y")    // 0.3..0.6 vertical position
    // Moto — new granular controls
    val SCREENSAVER_MOTO_NUM_FONT_WEIGHT = stringPreferencesKey("ss_moto_num_font_weight")  // "Thin"|"Light"|"Regular"|"Bold"
    val SCREENSAVER_MOTO_NUM_LETTER_SPC = floatPreferencesKey("ss_moto_num_letter_spc")    // letter spacing for the number
    val SCREENSAVER_MOTO_ARC_GAP_MULT = floatPreferencesKey("ss_moto_arc_gap_mult")      // gap between number bottom and arc top (0.0..1.0)
    val SCREENSAVER_MOTO_ARC_RADIUS_MULT = floatPreferencesKey("ss_moto_arc_radius_mult")   // arc radius as multiple of screen width (0.1..0.6)
    val SCREENSAVER_MOTO_BOLT_SIZE_MULT = floatPreferencesKey("ss_moto_bolt_size_mult")    // bolt size relative to pctSz
    val SCREENSAVER_MOTO_BOLT_OFFSET_Y = floatPreferencesKey("ss_moto_bolt_offset_y")     // vertical offset of bolt below arc (0.0..1.0)
    val SCREENSAVER_MOTO_BRANDING_OFFSET_Y = floatPreferencesKey("ss_moto_branding_offset_y") // branding Y as fraction of height (0.8..0.98)
    val SCREENSAVER_MOTO_NUM_COLOR_OPACITY = floatPreferencesKey("ss_moto_num_opacity")       // opacity of the number 0..1
    val SCREENSAVER_MOTO_ARC_ANGLE_START = floatPreferencesKey("ss_moto_arc_start")         // arc start angle in degrees
    val SCREENSAVER_MOTO_ARC_ANGLE_SWEEP = floatPreferencesKey("ss_moto_arc_sweep")         // arc total sweep degrees
    val SCREENSAVER_MOTO_SUFFIX_SIZE_MULT = floatPreferencesKey("ss_moto_suffix_sz")         // % symbol size relative to main number

    // Moto per-element X/Y position offsets (0.0..1.0, 0.5 = centred)
    val SCREENSAVER_MOTO_GLOW_OFFSET_X = floatPreferencesKey("ss_moto_glow_offset_x")    // horizontal position of glow centre
    val SCREENSAVER_MOTO_NUM_OFFSET_X = floatPreferencesKey("ss_moto_num_offset_x")     // horizontal position of number block
    val SCREENSAVER_MOTO_NUM_OFFSET_Y = floatPreferencesKey("ss_moto_num_offset_y")     // vertical position of number block
    val SCREENSAVER_MOTO_ARC_OFFSET_X = floatPreferencesKey("ss_moto_arc_offset_x")     // horizontal position of arc + bolt
    val SCREENSAVER_MOTO_ARC_OFFSET_Y_ADJ = floatPreferencesKey("ss_moto_arc_offset_y_adj") // vertical adjustment for arc relative to number (-0.5..0.5)
    val SCREENSAVER_MOTO_BRANDING_OFFSET_X = floatPreferencesKey("ss_moto_branding_offset_x")// horizontal position of branding text

    // Windows Phone Screen Saver
    val SCREENSAVER_WP_TEXT_COLOR = stringPreferencesKey("ss_wp_text_color")
    val SCREENSAVER_WP_IS_24H               = booleanPreferencesKey("ss_wp_is_24h")
    val SCREENSAVER_WP_SHOW_DATE = booleanPreferencesKey("ss_wp_show_date")
    val SCREENSAVER_WP_LAYOUT = stringPreferencesKey("ss_wp_layout")
    val SCREENSAVER_WP_SHOW_WEATHER = booleanPreferencesKey("ss_wp_show_weather")
    val SCREENSAVER_WP_CITY = stringPreferencesKey("ss_wp_city")
    val SCREENSAVER_WP_CONDITION = stringPreferencesKey("ss_wp_condition")
    val SCREENSAVER_WP_TEMPERATURE = stringPreferencesKey("ss_wp_temperature")
    val SCREENSAVER_WP_TEMP_HIGH = stringPreferencesKey("ss_wp_temp_high")
    val SCREENSAVER_WP_TEMP_LOW = stringPreferencesKey("ss_wp_temp_low")
    val SCREENSAVER_WP_DAY2_NAME            = stringPreferencesKey("ss_wp_day2_name")
    val SCREENSAVER_WP_DAY2_HIGH            = stringPreferencesKey("ss_wp_day2_high")
    val SCREENSAVER_WP_DAY2_LOW             = stringPreferencesKey("ss_wp_day2_low")
    val SCREENSAVER_WP_DAY3_NAME            = stringPreferencesKey("ss_wp_day3_name")
    val SCREENSAVER_WP_DAY3_HIGH            = stringPreferencesKey("ss_wp_day3_high")
    val SCREENSAVER_WP_DAY3_LOW             = stringPreferencesKey("ss_wp_day3_low")
    val SCREENSAVER_WP_SHOW_EVENTS = booleanPreferencesKey("ss_wp_show_events")
    val SCREENSAVER_WP_EVENT_TITLE = stringPreferencesKey("ss_wp_event_title")
    val SCREENSAVER_WP_EVENT_LOCATION = stringPreferencesKey("ss_wp_event_location")
    val SCREENSAVER_WP_EVENT_TIME = stringPreferencesKey("ss_wp_event_time")
    val SCREENSAVER_WP_SHOW_NOTIF = booleanPreferencesKey("ss_wp_show_notif")
    val SCREENSAVER_WP_PHONE_COUNT = intPreferencesKey("ss_wp_phone_count")
    val SCREENSAVER_WP_EMAIL_COUNT = intPreferencesKey("ss_wp_email_count")
    val SCREENSAVER_WP_FONT_SIZE = floatPreferencesKey("ss_wp_font_size")
    val SCREENSAVER_WP_SHOW_ALARM_ICON = booleanPreferencesKey("ss_wp_show_alarm_icon")
    val SCREENSAVER_WP_BG_COLOR = stringPreferencesKey("ss_wp_bg_color")
    val SCREENSAVER_WP_LETTER_SPACING = floatPreferencesKey("ss_wp_letter_spacing")
    // Extended WP customisation
    val SCREENSAVER_WP_SHOW_SECONDS = booleanPreferencesKey("ss_wp_show_seconds")
    val SCREENSAVER_WP_TIME_COLOR = stringPreferencesKey("ss_wp_time_color")         // separate color for just the clock digits
    val SCREENSAVER_WP_DATE_OPACITY = floatPreferencesKey("ss_wp_date_opacity")        // 0.3..1.0
    val SCREENSAVER_WP_CLOCK_POSITION = stringPreferencesKey("ss_wp_clock_position")     // "Left"|"Center"
    val SCREENSAVER_WP_SHOW_SEPARATOR = booleanPreferencesKey("ss_wp_show_separator")    // horizontal rule between weather & clock
    val SCREENSAVER_WP_EVENT2_TITLE         = stringPreferencesKey("ss_wp_event2_title")
    val SCREENSAVER_WP_EVENT2_TIME          = stringPreferencesKey("ss_wp_event2_time")
    val SCREENSAVER_WP_COMPACT_MODE = booleanPreferencesKey("ss_wp_compact_mode")      // tighter line spacing
    val SCREENSAVER_WP_ACCENT_COLOR = stringPreferencesKey("ss_wp_accent_color")       // accent for event/notif tint
    val SCREENSAVER_WP_SHOW_WEEK_NUMBER = booleanPreferencesKey("ss_wp_show_week_number")
    val SCREENSAVER_WP_NOTIF_STYLE = stringPreferencesKey("ss_wp_notif_style")        // "Icons"|"Numbers"|"Both"
    val SCREENSAVER_WP_SHOW_BATTERY = booleanPreferencesKey("ss_wp_show_battery")
    val SCREENSAVER_WP_CLOCK_SIZE = floatPreferencesKey("ss_wp_clock_size")          // independent clock text size multiplier
    val SCREENSAVER_WP_CLOCK_VERTICAL_POS = floatPreferencesKey("ss_wp_clock_v_pos")
    val SCREENSAVER_WP_CLOCK_SIZE_SP = floatPreferencesKey("ss_wp_clock_size_sp")
    val SCREENSAVER_WP_DATE_SIZE_SP = floatPreferencesKey("ss_wp_date_size_sp")
    val SCREENSAVER_WP_WEATHER_SIZE_SP = floatPreferencesKey("ss_wp_weather_size_sp")
    val SCREENSAVER_WP_NOTIF_SIZE_SP = floatPreferencesKey("ss_wp_notif_size_sp")
    val SCREENSAVER_WP_PADDING_LEFT = floatPreferencesKey("ss_wp_padding_left")

    val EQUALIZER_ENABLED = booleanPreferencesKey("equalizer_enabled")
    val EQ_BAND_LEVELS = stringPreferencesKey("eq_band_levels")
    val BASS_BOOST_ENABLED = booleanPreferencesKey("bass_boost_enabled")
    val BASS_BOOST_STRENGTH = intPreferencesKey("bass_boost_strength")
    val KEEP_SCREEN_ON_ENABLED = booleanPreferencesKey("keep_screen_on_enabled")
    val KEEP_SCREEN_ON_TIMEOUT = intPreferencesKey("keep_screen_on_timeout")
    val DOUBLE_TAP_BACK_ENABLED = booleanPreferencesKey("double_tap_back_enabled")
    val DOUBLE_TAP_BACK_ACTION = stringPreferencesKey("double_tap_back_action")
    val DOUBLE_TAP_BACK_APP = stringPreferencesKey("double_tap_back_app")
    val DOUBLE_TAP_BACK_APP_NAME = stringPreferencesKey("double_tap_back_app_name")
    val TRIPLE_TAP_BACK_ACTION = stringPreferencesKey("triple_tap_back_action")
    val BACK_TAP_SENSITIVITY = floatPreferencesKey("back_tap_sensitivity")
    val BACK_TAP_GATE_SCREEN_OFF = booleanPreferencesKey("back_tap_gate_screen_off")
    val BACK_TAP_GATE_CALL = booleanPreferencesKey("back_tap_gate_call")
    val BACK_TAP_GATE_POCKET = booleanPreferencesKey("back_tap_gate_pocket")
    val CHARGING_SOUND_ENABLED = booleanPreferencesKey("charging_sound_enabled")
    val CHARGING_SOUND_URI = stringPreferencesKey("charging_sound_uri")

    // Charging Animation
    val CHARGING_ANIMATION_ENABLED = booleanPreferencesKey("charging_animation_enabled")
    val CHARGING_ANIMATION_STYLE = stringPreferencesKey("charging_animation_style")   // ChargingStyle key, see features/charging/ChargingStyle.kt (legacy keys fall back to the default)
    val CHARGING_ANIMATION_COLOR = stringPreferencesKey("charging_animation_color")
    val CHARGING_ANIMATION_DURATION = intPreferencesKey("charging_animation_duration")   // seconds, 0 = until unplugged
    val CHARGING_ANIMATION_SHOW_PCT = booleanPreferencesKey("charging_animation_show_pct")
    val CHARGING_ANIMATION_SHOW_INFO = booleanPreferencesKey("charging_animation_show_info")
    val CHARGING_ANIMATION_DYNAMIC_COLOR = booleanPreferencesKey("charging_animation_dynamic_color")
    val CHARGING_ANIMATION_TAP_DISMISS = booleanPreferencesKey("charging_animation_tap_dismiss")
    val CHARGING_ANIMATION_ONLY_SCREEN_ON = booleanPreferencesKey("charging_animation_only_screen_on")
    val CHARGING_ANIMATION_LOCKSCREEN = booleanPreferencesKey("charging_animation_lockscreen")
    val CHARGING_ANIMATION_HAPTIC = booleanPreferencesKey("charging_animation_haptic")
    val FLIP_DND_ENABLED = booleanPreferencesKey("flip_dnd_enabled")
    val VOLUME_BOOST_ENABLED = booleanPreferencesKey("volume_boost_enabled")
    val VOLUME_BOOST_LEVEL = intPreferencesKey("volume_boost_level")
    val MUSIC_LEVELER_ENABLED = booleanPreferencesKey("music_leveler_enabled")
    val MUSIC_LEVELER_COLOR = stringPreferencesKey("music_leveler_color")
    val MUSIC_LEVELER_POSITION = stringPreferencesKey("music_leveler_position")
    val SECURITY_MOTION_ENABLED = booleanPreferencesKey("security_motion_enabled")
    val SECURITY_MOTION_SENSITIVITY = floatPreferencesKey("security_motion_sensitivity")
    val CALL_VIBRATION_PATTERN = stringPreferencesKey("call_vibration_pattern")
    val ALARM_VIBRATION_PATTERN = stringPreferencesKey("alarm_vibration_pattern")
    val NOTIF_VIBRATION_PATTERN = stringPreferencesKey("notif_vibration_pattern")
    val CHARGE_LIMIT_ENABLED = booleanPreferencesKey("charge_limit_enabled")
    val CHARGE_LIMIT_PERCENT = intPreferencesKey("charge_limit_percent")
    // Junk Cleaner (LTE Cleaner-style rules)
    val JUNK_CAT_LOGS_TEMP = booleanPreferencesKey("junk_cat_logs_temp")
    val JUNK_CAT_EMPTY = booleanPreferencesKey("junk_cat_empty")
    val JUNK_CAT_ADS = booleanPreferencesKey("junk_cat_ads")
    val JUNK_CAT_APK = booleanPreferencesKey("junk_cat_apk")
    val JUNK_CAT_ORPHANS = booleanPreferencesKey("junk_cat_orphans")
    val JUNK_WHITELIST = stringPreferencesKey("junk_whitelist")        // newline separated paths/names
    val JUNK_CUSTOM_RULES = stringPreferencesKey("junk_custom_rules")  // newline separated regexes
    val JUNK_CLEAR_CLIPBOARD = booleanPreferencesKey("junk_clear_clipboard")
    val JUNK_SCHEDULE_HOURS = intPreferencesKey("junk_schedule_hours") // 0 = off
    val JUNK_SCHEDULE_TRIM_CACHES = booleanPreferencesKey("junk_schedule_trim_caches")
    val NAVBAR_X_POSITION = floatPreferencesKey("navbar_x_position")
    val NAVBAR_Y_POSITION = floatPreferencesKey("navbar_y_position")
    val MUSIC_LEVELER_HEIGHT = floatPreferencesKey("music_leveler_height")
    val MUSIC_LEVELER_OPACITY = floatPreferencesKey("music_leveler_opacity")
    val MUSIC_LEVELER_AUTO_HIDE = booleanPreferencesKey("music_leveler_auto_hide")
    val CHARGE_RINGTONE_URI = stringPreferencesKey("charge_ringtone_uri")
    val CHARGE_REPEAT_ENABLED = booleanPreferencesKey("charge_repeat_enabled")
    val SECURITY_MOTION_ALARM_URI = stringPreferencesKey("security_motion_alarm_uri")
    val SECURITY_MOTION_SOUND_ENABLED= booleanPreferencesKey("security_motion_sound_enabled")
    val CUSTOM_PRIMARY_COLOR = stringPreferencesKey("custom_primary_color")
    val CALL_VIBRATION_ENABLED = booleanPreferencesKey("call_vibration_enabled")
    val ALARM_VIBRATION_ENABLED = booleanPreferencesKey("alarm_vibration_enabled")
    val NOTIF_VIBRATION_ENABLED = booleanPreferencesKey("notif_vibration_enabled")
    val VOLUME_STYLES_ENABLED = booleanPreferencesKey("volume_styles_enabled")
    // Built-in updater: background check, download and install of new Spectra releases
    val UPDATER_AUTO_CHECK = booleanPreferencesKey("updater_auto_check")
    val UPDATER_AUTO_INSTALL = booleanPreferencesKey("updater_auto_install")
    val UPDATER_INTERVAL_HOURS = intPreferencesKey("updater_interval_hours")
    val UPDATER_WIFI_ONLY = booleanPreferencesKey("updater_wifi_only")
    val UPDATER_INCLUDE_PRE = booleanPreferencesKey("updater_include_pre")
    val ALLOW_EXTERNAL_AUTOMATION = booleanPreferencesKey("allow_external_automation")
    val ICON_STYLE_SOLID = booleanPreferencesKey("icon_style_solid")  // true=solid, false=translucent
    val LEGACY_SLIDER_UI = booleanPreferencesKey("legacy_slider_ui")  // false=CC pill slider, true=legacy FancySlider
    // App-Freeze tab pills: true = solid surface, false = frosted-glass (semi-transparent + blur)
    val FREEZE_TAB_PILL_SOLID = booleanPreferencesKey("freeze_tab_pill_solid")
    // home pill style: 0=match UI, 1=blur, 2=system default
    val HOME_PILL_STYLE = intPreferencesKey("home_pill_style")
    // Blur radius (dp) used when HOME_PILL_STYLE == 1. Range 4f..30f, default 16f.
    val HOME_PILL_BLUR_INTENSITY = floatPreferencesKey("home_pill_blur_intensity")
    val TERMINAL_THEME_INDEX = intPreferencesKey("terminal_theme_index")  // 0-9 for 10 themes
    val TASK_UPDATE_INTERVAL = intPreferencesKey("task_update_interval")

    // Onboarding & Launch
    val FIRST_LAUNCH_DONE = booleanPreferencesKey("first_launch_done")
    val LAST_SEEN_VERSION_CODE = androidx.datastore.preferences.core.intPreferencesKey("last_seen_version_code")
    val LAST_SEEN_VERSION_NAME = stringPreferencesKey("last_seen_version_name")
    val LAUNCH_ANIMATION_STYLE = stringPreferencesKey("launch_animation_style")
    val CHRISTMAS_GIFT_2026_SEEN = booleanPreferencesKey("christmas_gift_2026_seen")
    val RATING_PROMPT_DONE = booleanPreferencesKey("rating_prompt_done")

    // Bluetooth Auto-EQ & Privacy Guard
    val BT_EQ_PROFILES_JSON = stringPreferencesKey("bt_eq_profiles_json")
    val CLIPBOARD_AUTO_CLEAR_SECS = intPreferencesKey("clipboard_auto_clear_secs")

    // Notification Lighting — extended
    // Edge lighting extended keys

    // App Updater persistence

    // Magnetic field in home

    // Screen-off button actions
    val SCREEN_OFF_ACTIONS_ENABLED = booleanPreferencesKey("screen_off_actions_enabled")
    val SCREEN_OFF_POWER_LONG = stringPreferencesKey("screen_off_power_long")   // "flashlight"|"dnd"|"app:|pkg"
    val SCREEN_OFF_VOL_UP_LONG = stringPreferencesKey("screen_off_vol_up_long")
    val SCREEN_OFF_VOL_DOWN_LONG = stringPreferencesKey("screen_off_vol_down_long")
    val SCREEN_OFF_POWER_LONG_APP = stringPreferencesKey("screen_off_power_long_app")
    val SCREEN_OFF_VOL_UP_LONG_APP = stringPreferencesKey("screen_off_vol_up_long_app")
    val SCREEN_OFF_VOL_DOWN_LONG_APP = stringPreferencesKey("screen_off_vol_down_long_app")

    // Double power press
    val DOUBLE_POWER_ENABLED = booleanPreferencesKey("double_power_enabled")
    val DOUBLE_POWER_ACTION = stringPreferencesKey("double_power_action") // "flashlight"|"dnd"|"app"
    val DOUBLE_POWER_APP = stringPreferencesKey("double_power_app")

    // Fake Call: the whole call setup, stored as one JSON string (see FakeCallConfig)
    val FAKE_CALL_CONFIG = stringPreferencesKey("fake_call_config")

    // Fake Power Off
    // NavBar accessibility mode
    val NAVBAR_USE_ACCESSIBILITY = booleanPreferencesKey("navbar_use_accessibility")


    // Home screen feature visibility
    // Comma-separated route strings of features hidden from the home screen.
    val HIDDEN_FEATURE_ROUTES = stringPreferencesKey("hidden_feature_routes")
    // "|"-separated home-screen category names the user has collapsed.
    val HOME_COLLAPSED_SECTIONS = stringPreferencesKey("home_collapsed_sections")
    // Toggle switch animation enabled app-wide. Default true.

    // ShizuTools integrations
    val TERMINAL_SHIZUKU_MODE = booleanPreferencesKey("terminal_shizuku_mode")
    val INTENT_SHELL_ENABLED = booleanPreferencesKey("intent_shell_enabled")
    val INTENT_SHELL_KEY = stringPreferencesKey("intent_shell_key")
    val INTENT_SHELL_LOCK_UNTIL = longPreferencesKey("intent_shell_lock_until")
    val PIP_DISPLAY_SPEC = stringPreferencesKey("pip_display_spec")
    val SOUNDMASTER_SHOW_NOTI = booleanPreferencesKey("soundmaster_show_noti")
    val SOUNDMASTER_VOL_TRIGGER = booleanPreferencesKey("soundmaster_vol_trigger")
    val SOUNDMASTER_AUTO_HIDE = booleanPreferencesKey("soundmaster_auto_hide")
    val SOUNDMASTER_PROFILES_JSON = stringPreferencesKey("soundmaster_profiles_json")
    val PRIVATE_DNS_HOSTNAME = stringPreferencesKey("private_dns_hostname")
    val PRIVATE_DNS_WIFI_RULES_JSON = stringPreferencesKey("private_dns_wifi_rules_json")
    val PRIVATE_DNS_PRESETS_JSON = stringPreferencesKey("private_dns_presets_json")
    val PRIVATE_DNS_CYCLE_MODE = booleanPreferencesKey("private_dns_cycle_mode")
    val PRIVATE_DNS_TOGGLE_OFF = booleanPreferencesKey("private_dns_toggle_off")
    // System Tuner (shared settings layer)
    val SYSTEM_TUNER_PERSIST_ENABLED = booleanPreferencesKey("system_tuner_persist_enabled")
    val SYSTEM_TUNER_SHOW_UNSUPPORTED = booleanPreferencesKey("system_tuner_show_unsupported")
    val SYSTEM_TUNER_RAW_FAVORITES = stringPreferencesKey("system_tuner_raw_favorites")
    val DEMO_MODE_CONFIG_JSON = stringPreferencesKey("demo_mode_config_json")

    // GPU Renderer Switcher
    val RENDERER_DESIRED = stringPreferencesKey("renderer_desired")
    val RENDERER_RESTORE_ON_BOOT = booleanPreferencesKey("renderer_restore_on_boot")
    val RENDERER_RESTART_SYSTEMUI = booleanPreferencesKey("renderer_restart_systemui")

    // Oplus effects (Flagship Unlocks): comma-separated enabled effect ids
    val OPLUS_FX_DESIRED = stringPreferencesKey("oplus_fx_desired")
    val OPLUS_FX_RESTORE_ON_BOOT = booleanPreferencesKey("oplus_fx_restore_on_boot")
    val OPLUS_FX_RESTART_UI = booleanPreferencesKey("oplus_fx_restart_ui")

    // Flagship Unlocks: original values saved before a tweak is applied (JSON object), used for exact reset
    val FLAGSHIP_SNAPSHOT_JSON = stringPreferencesKey("flagship_snapshot_json")

    // Chromatica (system Monet theming)
    val CHROMA_CONFIG_JSON = stringPreferencesKey("chroma_config_json")
    val CHROMA_ENABLED = booleanPreferencesKey("chroma_enabled")
    val CHROMA_RESTORE_ON_BOOT = booleanPreferencesKey("chroma_restore_on_boot")

    // Spectra Flows (trigger → action automations), JSON-encoded list
    val FLOWS_JSON = stringPreferencesKey("flows_json")

    // Copy of the previous Flows JSON, kept when a save would reshape or drop data (old format, newer build's rules)
    val FLOWS_JSON_BACKUP = stringPreferencesKey("flows_json_backup")

    // Retired per-app profiles; kept so saved data is not lost on upgrade
    val APP_PROFILES_JSON = stringPreferencesKey("app_profiles_json")

    // Profiles OS hub: values that were set before the hub changed them, JSON object
    val OS_HUB_ORIGINALS_JSON = stringPreferencesKey("os_hub_originals_json")

    // Install Quarantine (lock down newly installed apps), log is a JSON-encoded list
    val QUARANTINE_ENABLED = booleanPreferencesKey("quarantine_enabled")
    val QUARANTINE_REVOKE = booleanPreferencesKey("quarantine_revoke")
    val QUARANTINE_BACKGROUND = booleanPreferencesKey("quarantine_background")
    val QUARANTINE_BUCKET = booleanPreferencesKey("quarantine_bucket")
    val QUARANTINE_FREEZE = booleanPreferencesKey("quarantine_freeze")
    val QUARANTINE_LOG_JSON = stringPreferencesKey("quarantine_log_json")

    // Temporary Permissions (grants waiting to be revoked), JSON-encoded list
    val TEMP_PERMS_JSON = stringPreferencesKey("temp_perms_json")

    // Notification Hub (history log + dismiss/snooze rules)
    val NOTIF_HUB_EXCLUDED = stringPreferencesKey("notif_hub_excluded")
    val NOTIF_HUB_ENABLED = booleanPreferencesKey("notif_hub_enabled")
    val NOTIF_HUB_LOG_ENABLED = booleanPreferencesKey("notif_hub_log_enabled")
    val NOTIF_HUB_RULES_JSON = stringPreferencesKey("notif_hub_rules_json")

    // Activity Studio favorites (JSON list of "package/Class")
    val ACTIVITY_STUDIO_FAVORITES = stringPreferencesKey("activity_studio_favorites")
    val ACTIVITY_STUDIO_RECENTS = stringPreferencesKey("activity_studio_recents")

    // Home Favorite Features (ordered pipe-separated routes)
    val FAVORITE_FEATURE_ROUTES = stringPreferencesKey("favorite_feature_routes")

    // App Freezer state (JSON: frozen set, groups, settings)
    val FREEZER_STATE_JSON = stringPreferencesKey("freezer_state_json")

    // Pixel Grid OLED Saver
    val PIXEL_GRID_ENABLED = booleanPreferencesKey("pixel_grid_enabled")
    val PIXEL_GRID_MODE = intPreferencesKey("pixel_grid_mode") // 2 = 25%, 3 = 11%, 4 = 50%
    val PIXEL_GRID_AUTO_BATTERY = booleanPreferencesKey("pixel_grid_auto_battery")
    val PIXEL_GRID_BATTERY_THRESHOLD = intPreferencesKey("pixel_grid_battery_threshold") // percentage e.g. 20

    // AI assistant (API keys are NOT here; they live in the Keystore-backed AiKeyVault)
    val AI_PROVIDER = stringPreferencesKey("ai_provider")
    fun aiModelKey(providerId: String) = stringPreferencesKey("ai_model_$providerId")
    val AI_CUSTOM_ENDPOINT = stringPreferencesKey("ai_custom_endpoint")
    val AI_CLOUD_CONSENT = booleanPreferencesKey("ai_cloud_consent")
    val AI_TRUST_MINUTES = intPreferencesKey("ai_trust_minutes") // 15, 30 or 60
    val AI_END_SESSION_ON_BACKGROUND = booleanPreferencesKey("ai_end_session_on_background")
    val AI_FULL_SHELL = booleanPreferencesKey("ai_full_shell")
    val AI_SHARE_SCREEN = booleanPreferencesKey("ai_share_screen")
    val AI_ACTION_LOG_JSON = stringPreferencesKey("ai_action_log_json")

    // Control Center (custom M3E replacement for the system quick settings shade)
    val CC_ENABLED = booleanPreferencesKey("cc_enabled")
    val CC_STYLE = stringPreferencesKey("cc_style") // "android15" or "android17"
    val CC_EDGE_ZONE = booleanPreferencesKey("cc_edge_zone")
    val CC_ZONE_SIDE = stringPreferencesKey("cc_zone_side") // "right", "left" or "full"
    val CC_ZONE_WIDTH = floatPreferencesKey("cc_zone_width") // share of the screen width, 0.2..1
    val CC_ZONE_HEIGHT = floatPreferencesKey("cc_zone_height") // multiplier of status bar height, 0.5..1.5
    val CC_PASSTHROUGH_TOUCH = booleanPreferencesKey("cc_passthrough_touch")
    val CC_HIDE_SYSTEM_SHADE = booleanPreferencesKey("cc_hide_system_shade")
    val CC_COVER_QS = booleanPreferencesKey("cc_cover_qs")
    val CC_COVER_KEYWORD = stringPreferencesKey("cc_cover_keyword")
    val CC_LOCKSCREEN = booleanPreferencesKey("cc_lockscreen")
    val CC_BLUR_DP = floatPreferencesKey("cc_blur_dp")
    val CC_DIM = floatPreferencesKey("cc_dim")
    val CC_THEME = stringPreferencesKey("cc_theme") // "system", "light" or "dark"
    val CC_DYNAMIC = booleanPreferencesKey("cc_dynamic")
    val CC_COLOR = stringPreferencesKey("cc_color")
    val CC_HAPTICS = booleanPreferencesKey("cc_haptics")
    val CC_SHOW_VOLUME = booleanPreferencesKey("cc_show_volume")
    val CC_SHOW_MEDIA = booleanPreferencesKey("cc_show_media")
    val CC_LAYOUT_15 = stringPreferencesKey("cc_layout_15")
    val CC_LAYOUT_17 = stringPreferencesKey("cc_layout_17")

    // Welcome popup (shown once after first-launch swipe)
    // Screen Locked Security
    fun <T> get(key: Preferences.Key<T>, default: T): Flow<T> =
        context.dataStore.data
            .catch { emit(emptyPreferences()) }
            .map { it[key] ?: default }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    /**
     * Saves Flows JSON. When the stored data would be reshaped or partly dropped (older layout, rules from a newer
     * build), the previous value is copied to [FLOWS_JSON_BACKUP] in the same transaction first.
     */
    suspend fun saveFlowsJson(newJson: String) {
        context.dataStore.edit { prefs ->
            val old = prefs[FLOWS_JSON].orEmpty()
            if (old.isNotBlank() && old != newJson &&
                app.spectra.tweaker.features.flows.FlowCodec.decodeResult(old).needsBackupBeforeSave
            ) {
                prefs[FLOWS_JSON_BACKUP] = old
            }
            prefs[FLOWS_JSON] = newJson
        }
    }

    suspend fun toggleFavoriteRoute(route: String) {
        context.dataStore.edit { prefs ->
            val current = FavoriteFeaturesCodec.decode(prefs[FAVORITE_FEATURE_ROUTES].orEmpty())
            val next = FavoriteFeaturesCodec.toggle(current, route)
            prefs[FAVORITE_FEATURE_ROUTES] = FavoriteFeaturesCodec.encode(next)
        }
    }

    suspend fun setFeatureHidden(route: String, hidden: Boolean) {
        val clean = route.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[HIDDEN_FEATURE_ROUTES].orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            if (hidden) current.add(clean) else current.remove(clean)
            prefs[HIDDEN_FEATURE_ROUTES] = current.joinToString(",")
        }
    }

    // Records the Welcome screen as seen for this version, in one atomic write.
    suspend fun markWelcomeSeen(versionCode: Int, versionName: String) {
        context.dataStore.edit {
            it[FIRST_LAUNCH_DONE] = true
            it[LAST_SEEN_VERSION_CODE] = versionCode
            it[LAST_SEEN_VERSION_NAME] = versionName
        }
    }

    // Removes every AI assistant preference (keys named ai_*), used by "Clear all AI data".
    suspend fun clearAiData() {
        context.dataStore.edit { prefs ->
            prefs.asMap().keys.filter { it.name.startsWith("ai_") }.forEach { prefs.remove(it) }
        }
    }

    // Clears every key — used by Reset All in Settings.
    suspend fun clearAll() {
        context.dataStore.edit { prefs ->
            // Keep the record of the old touch-vibration value, or a reset would leave it off for good.
            val muted = prefs[HAPTICS_SYSTEM_MUTED]
            val original = prefs[HAPTICS_SYSTEM_ORIGINAL]
            prefs.clear()
            if (muted == true) {
                prefs[HAPTICS_SYSTEM_MUTED] = true
                if (original != null) prefs[HAPTICS_SYSTEM_ORIGINAL] = original
            }
        }
    }
}
