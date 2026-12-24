// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flagship

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class OriginOsProfile(val label: String, val tweakIds: List<String>) {
    DAILY_BALANCED(
        label = "Daily",
        tweakIds = listOf(
            "originos_fast_anim",
            "originos_no_blurs",
            "originos_hz_overlay",
            "originos_ad_tracking_off",
            "originos_no_immersive_prompt",
        ),
    ),
    GAMING_MAX(
        label = "Gaming",
        tweakIds = listOf(
            "originos_max_hz",
            "originos_no_blurs",
            "originos_force_gpu",
            "originos_hz_overlay",
        ),
    ),
    BATTERY_MAX(
        label = "Battery",
        tweakIds = listOf(
            "originos_wifi_scan_off",
            "originos_bt_scan_off",
            "originos_mobile_data_off",
            "originos_app_standby",
            "originos_battery_saver_30",
        ),
    ),
    PRIVACY(
        label = "Privacy",
        tweakIds = listOf(
            "originos_private_dns",
            "originos_ad_tracking_off",
            "originos_hide_lockscreen",
        ),
    ),
}

/** OriginOS / FuntouchOS profile helper modeled on cameleonnbss/originos-toolkit. */
object OriginOsHelper {

    suspend fun applyProfile(profile: OriginOsProfile): Int = withContext(Dispatchers.IO) {
        val tweaks = FlagshipUnlocksHelper.allTweaks.filter { it.id in profile.tweakIds }
        FlagshipUnlocksHelper.applyBatch(tweaks, enable = true)
    }
}
