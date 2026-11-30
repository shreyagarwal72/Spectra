// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appprofiles

import org.json.JSONArray
import org.json.JSONObject

/**
 * Settings applied while [packageName] is in the foreground. Every field uses [UNCHANGED] (-1)
 * to mean "leave this setting alone".
 */
data class AppProfile(
    val packageName: String,
    val label: String,
    val refreshRate: Int = UNCHANGED,   // Hz, e.g. 60 / 90 / 120 (needs Shizuku)
    val mediaVolume: Int = UNCHANGED,   // percent 0..100
    val brightness: Int = UNCHANGED,    // percent 1..100 (needs Modify System Settings)
    val ringer: Int = UNCHANGED,        // android.media.AudioManager.RINGER_MODE_*
    val dnd: Int = UNCHANGED,           // 0 = off, 1 = on (needs notification-policy access)
    val enabled: Boolean = true,
) {
    val hasEffect: Boolean
        get() = refreshRate != UNCHANGED || mediaVolume != UNCHANGED || brightness != UNCHANGED ||
            ringer != UNCHANGED || dnd != UNCHANGED

    companion object { const val UNCHANGED = -1 }
}

object AppProfileCodec {
    fun encode(profiles: List<AppProfile>): String {
        val arr = JSONArray()
        profiles.forEach {
            arr.put(
                JSONObject()
                    .put("pkg", it.packageName).put("label", it.label)
                    .put("hz", it.refreshRate).put("vol", it.mediaVolume)
                    .put("bri", it.brightness).put("ringer", it.ringer)
                    .put("dnd", it.dnd).put("on", it.enabled)
            )
        }
        return arr.toString()
    }

    fun decode(json: String?): List<AppProfile> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val pkg = o.optString("pkg").ifBlank { return@mapNotNull null }
                AppProfile(
                    packageName = pkg,
                    label = o.optString("label").ifBlank { pkg },
                    refreshRate = o.optInt("hz", AppProfile.UNCHANGED),
                    mediaVolume = o.optInt("vol", AppProfile.UNCHANGED),
                    brightness = o.optInt("bri", AppProfile.UNCHANGED),
                    ringer = o.optInt("ringer", AppProfile.UNCHANGED),
                    dnd = o.optInt("dnd", AppProfile.UNCHANGED),
                    enabled = o.optBoolean("on", true),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
