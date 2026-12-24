// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.studio

import app.spectra.tweaker.features.flagship.FlagshipTweak
import app.spectra.tweaker.features.flagship.FlagshipUnlocksHelper
import app.spectra.tweaker.features.flagship.OemCategory

/** OS families a Studio option can target. [ANY] options are offered on every device. */
enum class DeviceOs(val label: String) {
    ANY("All devices"),
    ONE_UI("Samsung One UI"),
    COLOR_OS("ColorOS / OxygenOS"),
    HYPER_OS("Xiaomi HyperOS"),
    ORIGIN_OS("vivo OriginOS / Funtouch"),
    PIXEL("Pixel"),
    MOTOROLA("Motorola Hello UI"),
    NOTHING("Nothing OS");

    companion object {
        fun detect(manufacturer: String): DeviceOs = when (manufacturer.lowercase()) {
            "samsung" -> ONE_UI
            "oppo", "oneplus", "realme" -> COLOR_OS
            "xiaomi" -> HYPER_OS
            "vivo", "iqoo" -> ORIGIN_OS
            "google" -> PIXEL
            "motorola" -> MOTOROLA
            "nothing" -> NOTHING
            else -> ANY
        }
    }
}

/** One value written to a system setting. A null [value] deletes the setting. */
data class SettingWrite(val namespace: String, val key: String, val value: String?) {
    val settingId: String get() = "$namespace/$key"
}

/**
 * One system setting Spectra Studio may change through Shizuku. [options] maps each allowed value to its
 * label; any other value is rejected, so imported profiles cannot inject shell input.
 */
data class OsTweak(
    val id: String,
    val os: DeviceOs,
    val title: String,
    val namespace: String,
    val key: String,
    val options: List<Pair<String, String>>,
    /** Set for options that change several keys; otherwise [namespace]/[key] receives the value. */
    val multiWrites: Map<String, List<SettingWrite>> = emptyMap(),
) {
    fun writesFor(value: String): List<SettingWrite> = when {
        !accepts(value) -> emptyList()
        multiWrites.isEmpty() -> listOf(SettingWrite(namespace, key, value))
        else -> multiWrites[value].orEmpty()
    }

    val settingIds: List<String>
        get() = options.flatMap { writesFor(it.first) }.map { it.settingId }.distinct()

    fun accepts(value: String): Boolean = options.any { it.first == value }
}

/** Add support for another OS by adding a [DeviceOs] entry and its tweaks here. */
object OsTweakCatalog {
    private val onOff = listOf("1" to "On", "0" to "Off")

    private fun toggle(id: String, title: String, namespace: String, key: String) =
        OsTweak(id, DeviceOs.ANY, title, namespace, key, onOff)

    private fun group(id: String, title: String, options: List<Pair<String, String>>, writes: (String) -> List<SettingWrite>) =
        writes(options.first().first).first().let { first ->
            OsTweak(id, DeviceOs.ANY, title, first.namespace, first.key, options, options.associate { it.first to writes(it.first) })
        }

    /** Standard Android settings offered on every OS. A manufacturer may ignore some of them. */
    private val standard: List<OsTweak> = listOf(
        toggle("battery_percent", "Battery percentage", "system", "status_bar_show_battery_percent"),
        toggle("lock_notifications", "Lock screen notifications", "secure", "lock_screen_show_notifications"),
        toggle("always_on", "Always-on display", "secure", "doze_always_on"),
        toggle("lock_sounds", "Lock and unlock sounds", "system", "lockscreen_sounds_enabled"),
        toggle("heads_up", "Pop-up notifications", "global", "heads_up_notifications_enabled"),
        toggle("badges", "Notification badges", "secure", "notification_badging"),
        toggle("touch_sounds", "Touch sounds", "system", "sound_effects_enabled"),
        toggle("haptics", "Touch vibration", "system", "haptic_feedback_enabled"),
        toggle("show_taps", "Show taps", "system", "show_touches"),
        toggle("auto_rotate", "Auto-rotate", "system", "accelerometer_rotation"),
        toggle("extra_dim", "Extra dim", "secure", "reduce_bright_colors_activated"),
        group("font_size", "Font size", listOf("0.85" to "Small", "1.0" to "Default", "1.15" to "Large")) {
            listOf(SettingWrite("system", "font_scale", it))
        },
        group("animations", "Animation speed", listOf("0" to "Off", "0.5" to "Fast", "1.0" to "Default")) { v ->
            listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
                .map { SettingWrite("global", it, v) }
        },
        group("refresh_rate", "Refresh rate", listOf("60.0" to "60 Hz", "90.0" to "90 Hz", "120.0" to "120 Hz")) { v ->
            listOf("min_refresh_rate", "peak_refresh_rate").map { SettingWrite("system", it, v) }
        },
    )

    private val builtIn: List<OsTweak> = listOf(
        OsTweak("clock_seconds", DeviceOs.ANY, "Clock seconds", "secure", "clock_seconds", onOff),
        OsTweak(
            "hide_icons", DeviceOs.ANY, "Hide status bar icons", "secure", "icon_blacklist",
            listOf("alarm_clock" to "Alarm", "bluetooth" to "Bluetooth", "alarm_clock,bluetooth,vpn" to "All three"),
        ),
        OsTweak("oneui_extra_brightness", DeviceOs.ONE_UI, "Extra brightness", "system", "screen_extra_brightness", onOff),
        OsTweak(
            "oneui_motion", DeviceOs.ONE_UI, "Motion smoothness", "secure", "refresh_rate_mode",
            listOf("0" to "Standard", "2" to "High"),
        ),
        OsTweak("oneui_cpu", DeviceOs.ONE_UI, "Enhanced CPU responsiveness", "global", "sem_enhanced_cpu_responsiveness", onOff),
    )

    // Already covered by the entries above.
    private val covered = setOf(
        "samsung_extra_brightness", "samsung_enhanced_cpu", "samsung_adaptive_120",
        "xiaomi_120hz", "univ_force_120hz", "univ_snappy_anim",
    )

    private val commandRegex =
        Regex("""settings (put|delete) (system|secure|global) ([A-Za-z0-9_.]+)(?: ([A-Za-z0-9_.]+))?""")

    /** Returns null if any part is not a plain settings command (setprop cannot be restored here). */
    private fun parse(command: String): List<SettingWrite>? {
        val parts = command.split("&&").map { it.trim() }
        val writes = parts.mapNotNull { part ->
            commandRegex.matchEntire(part)?.destructured?.let { (verb, ns, key, value) ->
                SettingWrite(ns, key, if (verb == "delete") null else value)
            }
        }
        return writes.takeIf { it.size == parts.size }
    }

    private fun fromFlagship(tweak: FlagshipTweak): OsTweak? {
        if (tweak.id in covered) return null
        val on = parse(tweak.enableCmd) ?: return null
        val off = parse(tweak.resetCmd) ?: return null
        val os = when (tweak.oem) {
            OemCategory.OPLUS -> DeviceOs.COLOR_OS
            OemCategory.XIAOMI -> DeviceOs.HYPER_OS
            OemCategory.ORIGINOS, OemCategory.NOTHING -> DeviceOs.ANY
            OemCategory.SAMSUNG -> DeviceOs.ONE_UI
            OemCategory.PIXEL -> DeviceOs.PIXEL
            OemCategory.UNIVERSAL -> DeviceOs.ANY
        }
        return OsTweak(
            tweak.id, os, tweak.title, on.first().namespace, on.first().key,
            listOf("1" to "On", "0" to "Off"), mapOf("1" to on, "0" to off),
        )
    }

    val all: List<OsTweak> = standard + builtIn + FlagshipUnlocksHelper.allTweaks.mapNotNull { fromFlagship(it) }

    fun forOs(os: DeviceOs): List<OsTweak> = all.filter { it.os == DeviceOs.ANY || it.os == os }

    fun byId(id: String): OsTweak? = all.firstOrNull { it.id == id }

    /** Drops unknown ids and values that are not in the allowed list. */
    fun sanitize(values: Map<String, String>): Map<String, String> =
        values.filter { (id, value) -> byId(id)?.accepts(value) == true }
}
