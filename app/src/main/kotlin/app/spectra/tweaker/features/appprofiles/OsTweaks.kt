// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appprofiles

/** OS families a profile option can target. [ANY] options are offered on every device. */
enum class ProfileOs(val label: String) {
    ANY("All devices"),
    ONE_UI("Samsung One UI");

    companion object {
        fun detect(manufacturer: String): ProfileOs =
            if (manufacturer.equals("samsung", ignoreCase = true)) ONE_UI else ANY
    }
}

/**
 * One system setting a profile may change through Shizuku. [options] maps each allowed value to its
 * label; any other value is rejected, so imported profiles cannot inject shell input.
 */
data class OsTweak(
    val id: String,
    val os: ProfileOs,
    val title: String,
    val namespace: String,
    val key: String,
    val options: List<Pair<String, String>>,
) {
    val settingId: String get() = "$namespace/$key"
    fun accepts(value: String): Boolean = options.any { it.first == value }
}

/** Add support for another OS by adding a [ProfileOs] entry and its tweaks here. */
object OsTweakCatalog {
    private val onOff = listOf("1" to "On", "0" to "Off")

    val all: List<OsTweak> = listOf(
        OsTweak("clock_seconds", ProfileOs.ANY, "Clock seconds", "secure", "clock_seconds", onOff),
        OsTweak(
            "hide_icons", ProfileOs.ANY, "Hide status bar icons", "secure", "icon_blacklist",
            listOf("alarm_clock" to "Alarm", "bluetooth" to "Bluetooth", "alarm_clock,bluetooth,vpn" to "All three"),
        ),
        OsTweak("oneui_extra_brightness", ProfileOs.ONE_UI, "Extra brightness", "system", "screen_extra_brightness", onOff),
        OsTweak(
            "oneui_motion", ProfileOs.ONE_UI, "Motion smoothness", "secure", "refresh_rate_mode",
            listOf("0" to "Standard", "2" to "High"),
        ),
        OsTweak("oneui_cpu", ProfileOs.ONE_UI, "Enhanced CPU responsiveness", "global", "sem_enhanced_cpu_responsiveness", onOff),
    )

    fun forOs(os: ProfileOs): List<OsTweak> = all.filter { it.os == ProfileOs.ANY || it.os == os }

    fun byId(id: String): OsTweak? = all.firstOrNull { it.id == id }

    /** Drops unknown ids and values that are not in the allowed list. */
    fun sanitize(values: Map<String, String>): Map<String, String> =
        values.filter { (id, value) -> byId(id)?.accepts(value) == true }
}
