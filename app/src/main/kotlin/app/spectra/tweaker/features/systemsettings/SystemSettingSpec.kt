// SPDX-License-Identifier: GPL-3.0-or-later
// Setting keys and groupings are informed by SystemUI Tuner (zacharee/Tweaker, MIT); see NOTICE.
package app.spectra.tweaker.features.systemsettings

import android.os.Build

/** How the generic renderer draws a setting. */
enum class SettingControl { TOGGLE, SLIDER, LIST, TEXT, ICON_BLACKLIST, QS_TILES }

enum class Oem(val label: String) { AOSP("Pixel / AOSP"), SAMSUNG("Samsung One UI"), OPLUS("OnePlus / OPPO / realme"), XIAOMI("Xiaomi HyperOS"), OTHER("Other") }

object DeviceOem {
    val current: Oem by lazy {
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        when {
            "samsung" in m -> Oem.SAMSUNG
            "oneplus" in m || "oppo" in m || "realme" in m -> Oem.OPLUS
            "xiaomi" in m || "redmi" in m || "poco" in m -> Oem.XIAOMI
            "google" in m -> Oem.AOSP
            else -> Oem.OTHER
        }
    }
}

data class SettingOption(val value: String, val label: String)

enum class SettingGroup(val title: String) {
    STATUS_BAR("Status bar"),
    QUICK_SETTINGS("Quick Settings"),
    NOTIFICATIONS("Notifications"),
    DISPLAY("Display"),
    UI_GESTURES("UI & gestures"),
    AUDIO("Audio"),
    APPS("Apps"),
    DEVELOPER("Developer"),
    CELLULAR("Cellular & SMS"),
    TETHERING("Tethering"),
    RADIOS("Airplane-mode radios"),
    STORAGE("Storage"),
    POWER("Power & night mode"),
    LOCK_SCREEN("Lock screen"),
}

/**
 * One setting, described as data. The renderer, search, persistence manager and global search
 * all read this; nothing about a setting is hard-coded in UI.
 */
data class SystemSettingSpec(
    val id: String,
    val group: SettingGroup,
    val title: String,
    val summary: String,
    val namespace: SettingsNamespace,
    val key: String,
    val control: SettingControl,
    val default: String? = null,
    val onValue: String = "1",
    val offValue: String = "0",
    val min: Float = 0f,
    val max: Float = 1f,
    val step: Float = 1f,
    val unit: String = "",
    val decimal: Boolean = false,
    val options: List<SettingOption> = emptyList(),
    val minSdk: Int = 31,
    val maxSdk: Int = Int.MAX_VALUE,
    /** Empty means every OEM. */
    val oems: Set<Oem> = emptySet(),
    val oemNote: String? = null,
    val needsReboot: Boolean = false,
    val needsSystemUiRestart: Boolean = false,
    /** Ask before writing: can cut Spectra's own Shizuku/ADB link or cause lock-outs. */
    val dangerous: Boolean = false,
    /** True when the key's effect has not been confirmed on a real device by Spectra. */
    val unverified: Boolean = false,
) {
    val keyId: String get() = "${namespace.shell}/$key"

    /** Null when supported, otherwise the reason shown on screen. */
    fun unsupportedReason(sdk: Int = Build.VERSION.SDK_INT, oem: Oem = DeviceOem.current): String? = when {
        sdk < minSdk -> "Needs Android API $minSdk or newer (this phone is API $sdk)."
        sdk > maxSdk -> "Removed after Android API $maxSdk; this phone (API $sdk) ignores it."
        oems.isNotEmpty() && oem !in oems -> "Only works on ${oems.joinToString { it.label }}; this phone is ${oem.label}."
        else -> null
    }

    fun searchText(): String = "$title $summary $key ${group.title} ${oemNote.orEmpty()}"
}

/** Status bar icon slots for the icon_blacklist picker. */
val STATUS_BAR_ICON_SLOTS: List<SettingOption> = listOf(
    SettingOption("airplane", "Airplane mode"), SettingOption("alarm_clock", "Alarm"),
    SettingOption("battery", "Battery"), SettingOption("bluetooth", "Bluetooth"),
    SettingOption("cast", "Cast"), SettingOption("clock", "Clock"),
    SettingOption("data_saver", "Data saver"), SettingOption("ethernet", "Ethernet"),
    SettingOption("headset", "Headset"), SettingOption("hotspot", "Hotspot"),
    SettingOption("location", "Location"), SettingOption("managed_profile", "Work profile"),
    SettingOption("mobile", "Mobile signal"), SettingOption("nfc", "NFC"),
    SettingOption("rotate", "Rotation"), SettingOption("screen_record", "Screen record"),
    SettingOption("sensors_off", "Sensors off"), SettingOption("speakerphone", "Speakerphone"),
    SettingOption("tty", "TTY"), SettingOption("volume", "Volume / vibrate"),
    SettingOption("vpn", "VPN"), SettingOption("wifi", "Wi-Fi"),
    SettingOption("zen", "Do Not Disturb"), SettingOption("mute", "Mute"),
)

object SystemSettingsCatalog {
    private val S = SettingsNamespace.SYSTEM
    private val SE = SettingsNamespace.SECURE
    private val G = SettingsNamespace.GLOBAL
    private val T = SettingControl.TOGGLE
    private val SL = SettingControl.SLIDER
    private val L = SettingControl.LIST
    private val TX = SettingControl.TEXT

    private fun o(vararg pairs: Pair<String, String>) = pairs.map { SettingOption(it.first, it.second) }

    val all: List<SystemSettingSpec> = listOf(
        // ---------------- Status bar
        SystemSettingSpec("sb_icons", SettingGroup.STATUS_BAR, "Hide status bar icons", "Pick which icons SystemUI hides",
            SE, "icon_blacklist", SettingControl.ICON_BLACKLIST, default = "rotate,headset",
            oemNote = "Samsung and some OEM skins ignore part or all of this list.", needsSystemUiRestart = true),
        SystemSettingSpec("sb_seconds", SettingGroup.STATUS_BAR, "Clock seconds", "Show seconds in the status bar clock",
            SE, "clock_seconds", T, default = "0", oemNote = "Pixel/AOSP. Many OEM clocks ignore it."),
        SystemSettingSpec("sb_batt_pct", SettingGroup.STATUS_BAR, "Battery percentage", "Show the battery percent next to the icon",
            S, "status_bar_show_battery_percent", T, default = "0"),
        SystemSettingSpec("sb_clock_pos", SettingGroup.STATUS_BAR, "Clock position (One UI)", "Move the status bar clock",
            S, "clock_position", L, default = "0", options = o("0" to "Left", "1" to "Middle", "2" to "Right"),
            oems = setOf(Oem.SAMSUNG), unverified = true, needsSystemUiRestart = true),

        // ---------------- Quick Settings
        SystemSettingSpec("qs_tiles", SettingGroup.QUICK_SETTINGS, "Quick Settings tiles", "Reorder, add or remove system tiles, including app tiles",
            SE, "sysui_qs_tiles", SettingControl.QS_TILES, needsSystemUiRestart = true,
            oemNote = "Samsung, Xiaomi and ColorOS keep their own tile lists and may override this."),
        SystemSettingSpec("qs_qqs_count", SettingGroup.QUICK_SETTINGS, "Header tile count", "Tiles in the collapsed Quick Settings row",
            SE, "sysui_qqs_count", SL, default = "6", min = 2f, max = 10f, unit = " tiles",
            oems = setOf(Oem.AOSP, Oem.OTHER), unverified = true, needsSystemUiRestart = true,
            oemNote = "Older AOSP builds read this; Android 13+ Pixel layouts mostly ignore it."),
        SystemSettingSpec("qs_fancy", SettingGroup.QUICK_SETTINGS, "Fancy expand animation", "Animated tile movement when pulling down",
            SE, "sysui_qs_fancy_anim", T, default = "1", unverified = true),
        SystemSettingSpec("qs_whole_rows", SettingGroup.QUICK_SETTINGS, "Move whole rows", "Header animation moves full rows of tiles",
            SE, "sysui_qs_move_whole_rows", T, default = "1", unverified = true),
        SystemSettingSpec("qs_rows", SettingGroup.QUICK_SETTINGS, "Tile rows (One UI)", "Rows of tiles in the expanded panel",
            SE, "qs_tile_row", SL, default = "3", min = 2f, max = 6f, oems = setOf(Oem.SAMSUNG), unverified = true, needsSystemUiRestart = true),
        SystemSettingSpec("qs_cols", SettingGroup.QUICK_SETTINGS, "Tile columns (One UI)", "Columns of tiles in the expanded panel",
            SE, "qs_tile_column", SL, default = "4", min = 3f, max = 7f, oems = setOf(Oem.SAMSUNG), unverified = true, needsSystemUiRestart = true),

        // ---------------- Notifications
        SystemSettingSpec("n_heads_up", SettingGroup.NOTIFICATIONS, "Heads-up notifications", "Pop-up banners for new notifications",
            G, "heads_up_notifications_enabled", T, default = "1"),
        SystemSettingSpec("n_heads_up_snooze", SettingGroup.NOTIFICATIONS, "Heads-up snooze length", "How long a swiped-up banner stays snoozed",
            G, "heads_up_snooze_length_ms", SL, default = "60000", min = 0f, max = 300000f, step = 10000f, unit = " ms", unverified = true),
        SystemSettingSpec("n_full_zen", SettingGroup.NOTIFICATIONS, "Full Do Not Disturb panel", "Show the detailed DND options in the volume dialog",
            SE, "sysui_show_full_zen", T, default = "0", unverified = true),
        SystemSettingSpec("n_snooze_opts", SettingGroup.NOTIFICATIONS, "Notification snooze times", "Format: default=60,options_array=15:30:60:120 (minutes)",
            G, "notification_snooze_options", TX, default = "default=60,options_array=15:30:60:120", unverified = true),

        // ---------------- Display
        SystemSettingSpec("d_screen_off", SettingGroup.DISPLAY, "Screen timeout", "Turn the screen off after",
            S, "screen_off_timeout", L, default = "30000",
            options = o("15000" to "15 seconds", "30000" to "30 seconds", "60000" to "1 minute", "120000" to "2 minutes",
                "300000" to "5 minutes", "600000" to "10 minutes", "1800000" to "30 minutes")),
        SystemSettingSpec("d_lock_after", SettingGroup.DISPLAY, "Lock after screen off", "Delay before the phone locks",
            SE, "lock_screen_lock_after_timeout", L, default = "5000",
            options = o("0" to "Immediately", "5000" to "5 seconds", "15000" to "15 seconds", "30000" to "30 seconds",
                "60000" to "1 minute", "300000" to "5 minutes", "1800000" to "30 minutes")),
        SystemSettingSpec("d_low_power", SettingGroup.DISPLAY, "Battery saver trigger", "Auto battery saver at this level (0 = off)",
            G, "low_power_trigger_level", SL, default = "0", min = 0f, max = 99f, unit = "%"),
        SystemSettingSpec("d_font_scale", SettingGroup.DISPLAY, "Font scale", "System text size beyond the Settings presets",
            S, "font_scale", SL, default = "1.0", min = 0.5f, max = 2f, step = 0.05f, decimal = true, unit = "x"),
        SystemSettingSpec("d_rotation", SettingGroup.DISPLAY, "Locked rotation", "Orientation used when auto-rotate is off",
            S, "user_rotation", L, default = "0", options = o("0" to "Portrait", "1" to "Landscape", "2" to "Upside down", "3" to "Reverse landscape")),
        SystemSettingSpec("d_show_touches", SettingGroup.DISPLAY, "Show touches", "Draw a dot where you touch",
            S, "show_touches", T, default = "0"),
        SystemSettingSpec("d_brightness", SettingGroup.DISPLAY, "Brightness level", "Manual brightness (turns adaptive off on some phones)",
            S, "screen_brightness", SL, default = "128", min = 1f, max = 255f,
            oemNote = "Some OEMs use a wider range (up to 4095) and clamp this value."),

        // ---------------- UI & gestures
        SystemSettingSpec("ui_long_press", SettingGroup.UI_GESTURES, "Long-press delay", "Time before a press counts as long-press",
            SE, "long_press_timeout", SL, default = "400", min = 200f, max = 1500f, step = 50f, unit = " ms"),
        SystemSettingSpec("ui_back_left", SettingGroup.UI_GESTURES, "Back gesture width (left)", "Sensitivity of the left edge",
            SE, "back_gesture_inset_scale_left", SL, default = "1.0", min = 0.5f, max = 2.5f, step = 0.1f, decimal = true, unit = "x",
            oemNote = "Pixel/AOSP gesture navigation only."),
        SystemSettingSpec("ui_back_right", SettingGroup.UI_GESTURES, "Back gesture width (right)", "Sensitivity of the right edge",
            SE, "back_gesture_inset_scale_right", SL, default = "1.0", min = 0.5f, max = 2.5f, step = 0.1f, decimal = true, unit = "x",
            oemNote = "Pixel/AOSP gesture navigation only."),
        SystemSettingSpec("ui_provider_model", SettingGroup.UI_GESTURES, "New Internet panel flag", "settings_provider_model feature flag",
            G, "settings_provider_model", T, default = "1", unverified = true, needsReboot = true),
        SystemSettingSpec("ui_anim_window", SettingGroup.UI_GESTURES, "Window animation scale", "",
            G, "window_animation_scale", SL, default = "1.0", min = 0f, max = 2f, step = 0.25f, decimal = true, unit = "x"),
        SystemSettingSpec("ui_anim_transition", SettingGroup.UI_GESTURES, "Transition animation scale", "",
            G, "transition_animation_scale", SL, default = "1.0", min = 0f, max = 2f, step = 0.25f, decimal = true, unit = "x"),
        SystemSettingSpec("ui_anim_duration", SettingGroup.UI_GESTURES, "Animator duration scale", "",
            G, "animator_duration_scale", SL, default = "1.0", min = 0f, max = 2f, step = 0.25f, decimal = true, unit = "x"),

        // ---------------- Audio
        SystemSettingSpec("a_safe_volume", SettingGroup.AUDIO, "Safe headphone volume warning", "State of the loud-volume warning",
            G, "audio_safe_volume_state", L, default = "3",
            options = o("1" to "Disabled", "2" to "Inactive (warn again later)", "3" to "Active"),
            oemNote = "Regions with hearing rules (EU) re-arm it after reboot or 20 h of listening.", unverified = true),

        // ---------------- Apps
        SystemSettingSpec("app_freeform", SettingGroup.APPS, "Freeform windows", "Allow apps in floating windows",
            G, "enable_freeform_support", T, default = "0", needsReboot = true),
        SystemSettingSpec("app_install_loc", SettingGroup.APPS, "Default install location", "",
            G, "default_install_location", L, default = "0", options = o("0" to "Automatic", "1" to "Internal", "2" to "External / SD"),
            unverified = true),

        // ---------------- Developer
        SystemSettingSpec("dev_adb", SettingGroup.DEVELOPER, "USB debugging", "Turning this off stops wireless ADB and Shizuku started by ADB",
            G, "adb_enabled", T, default = "0", dangerous = true),
        SystemSettingSpec("dev_adb_wifi", SettingGroup.DEVELOPER, "Wireless debugging", "Turning this off cuts Spectra's own ADB link",
            G, "adb_wifi_enabled", T, default = "0", dangerous = true),

        // ---------------- Cellular
        SystemSettingSpec("cell_short_code", SettingGroup.CELLULAR, "Premium SMS confirmation", "Ask before sending to short codes",
            G, "sms_short_code_confirmation", T, default = "1", unverified = true),
        SystemSettingSpec("cell_sms_max", SettingGroup.CELLULAR, "SMS send limit", "Messages allowed per interval before a warning",
            G, "sms_outgoing_check_max_count", SL, default = "30", min = 10f, max = 500f, step = 10f, unit = " SMS"),
        SystemSettingSpec("cell_sms_interval", SettingGroup.CELLULAR, "SMS limit interval", "",
            G, "sms_outgoing_check_interval_ms", L, default = "1800000",
            options = o("60000" to "1 minute", "600000" to "10 minutes", "1800000" to "30 minutes", "3600000" to "1 hour")),

        // ---------------- Tethering
        SystemSettingSpec("teth_dun", SettingGroup.TETHERING, "Require DUN APN", "Carrier tethering APN check (0 lets tethering use your normal APN)",
            G, "tether_dun_required", T, default = "1", unverified = true,
            oemNote = "Many carriers enforce this on the network side; the switch may change nothing."),
        SystemSettingSpec("teth_offload", SettingGroup.TETHERING, "Disable tethering offload", "Turn off hardware offload (fixes some hotspot drops)",
            G, "tether_offload_disabled", T, default = "0"),

        // ---------------- Radios
        SystemSettingSpec("r_airplane", SettingGroup.RADIOS, "Radios turned off by airplane mode", "Comma list: cell,bluetooth,wifi,nfc,wimax",
            G, "airplane_mode_radios", TX, default = "cell,bluetooth,wifi,nfc,wimax"),
        SystemSettingSpec("r_airplane_toggle", SettingGroup.RADIOS, "Radios you can re-enable in airplane mode", "Comma list",
            G, "airplane_mode_toggleable_radios", TX, default = "bluetooth,wifi,nfc"),

        // ---------------- Storage
        SystemSettingSpec("st_threshold", SettingGroup.STORAGE, "Low-storage warning", "Warn when free space drops below this percent",
            G, "sys_storage_threshold_percentage", SL, default = "5", min = 1f, max = 20f, unit = "%"),

        // ---------------- Power & night mode
        SystemSettingSpec("p_stay_on", SettingGroup.POWER, "Stay awake while plugged in", "",
            G, "stay_on_while_plugged_in", L, default = "0",
            options = o("0" to "Off", "1" to "AC", "2" to "USB", "3" to "AC + USB", "4" to "Wireless", "7" to "Any charger", "15" to "Any charger or dock")),
        SystemSettingSpec("p_night", SettingGroup.POWER, "Dark theme mode", "",
            SE, "ui_night_mode", L, default = "1",
            options = o("0" to "Automatic", "1" to "Light", "2" to "Dark", "3" to "Custom schedule"),
            oemNote = "Takes effect on the next UI-mode change or reboot on some phones."),

        // ---------------- Lock screen
        SystemSettingSpec("ls_left", SettingGroup.LOCK_SCREEN, "Left lock-screen shortcut", "Component name (pkg/cls)",
            SE, "sysui_keyguard_left", TX, maxSdk = 30,
            oemNote = "Android 12+ replaced this with its own shortcut picker."),
        SystemSettingSpec("ls_right", SettingGroup.LOCK_SCREEN, "Right lock-screen shortcut", "Component name (pkg/cls)",
            SE, "sysui_keyguard_right", TX, maxSdk = 30,
            oemNote = "Android 12+ replaced this with its own shortcut picker."),
        SystemSettingSpec("ls_samsung", SettingGroup.LOCK_SCREEN, "Lock-screen shortcuts (One UI)", "Samsung shortcut string, e.g. pkg/cls;pkg/cls",
            S, "lock_application_shortcut", TX, oems = setOf(Oem.SAMSUNG), unverified = true),
    )

    val byId: Map<String, SystemSettingSpec> = all.associateBy { it.id }
    val byKeyId: Map<String, SystemSettingSpec> = all.associateBy { it.keyId }

    fun search(query: String): List<SystemSettingSpec> {
        val q = query.trim()
        if (q.isEmpty()) return all
        val words = q.split(' ').filter { it.isNotBlank() }
        return all.filter { spec -> words.all { spec.searchText().contains(it, ignoreCase = true) } }
    }
}
