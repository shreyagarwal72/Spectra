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
    val ime: String = "",               // input-method id, blank = keep (needs Shizuku)
    val grayscale: Int = UNCHANGED,     // 1 = on, 0 = off (needs Shizuku)
    val extraDim: Int = UNCHANGED,      // 1 = on, 0 = off (needs Shizuku)
    val rotation: Int = UNCHANGED,      // ROTATION_AUTO, 0 = portrait lock, 1 = landscape lock (needs Shizuku)
    val fontScale: Int = UNCHANGED,     // percent, e.g. 85..200 (needs Shizuku)
    val animSpeed: Int = UNCHANGED,     // percent, 0 = animations off (needs Shizuku)
    val tweaks: Map<String, String> = emptyMap(), // OsTweak id to value (needs Shizuku)
) {
    val hasEffect: Boolean
        get() = refreshRate != UNCHANGED || mediaVolume != UNCHANGED || brightness != UNCHANGED ||
            ringer != UNCHANGED || dnd != UNCHANGED || ime.isNotBlank() || grayscale != UNCHANGED ||
            extraDim != UNCHANGED || rotation != UNCHANGED || fontScale != UNCHANGED || animSpeed != UNCHANGED || tweaks.isNotEmpty()

    companion object {
        const val UNCHANGED = -1
        const val ROTATION_AUTO = 10
    }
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
                    .put("ime", it.ime).put("gray", it.grayscale)
                    .put("dim", it.extraDim).put("rot", it.rotation)
                    .put("fs", it.fontScale).put("anim", it.animSpeed)
                    .put("tw", JSONObject(it.tweaks))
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
                    ime = o.optString("ime"),
                    grayscale = o.optInt("gray", AppProfile.UNCHANGED),
                    extraDim = o.optInt("dim", AppProfile.UNCHANGED),
                    rotation = o.optInt("rot", AppProfile.UNCHANGED),
                    fontScale = o.optInt("fs", AppProfile.UNCHANGED),
                    animSpeed = o.optInt("anim", AppProfile.UNCHANGED),
                    tweaks = o.optJSONObject("tw")?.let { tw ->
                        OsTweakCatalog.sanitize(tw.keys().asSequence().associateWith { k -> tw.optString(k) })
                    }.orEmpty(),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
