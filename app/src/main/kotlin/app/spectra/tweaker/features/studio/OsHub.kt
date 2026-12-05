// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.studio

import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Applies [OsTweak]s device-wide and remembers the previous values so they can be restored. */
object OsHub {
    fun studioOf(tweak: OsTweak): String {
        val id = tweak.id
        return when {
            id == "lock_notifications" || id == "always_on" || id == "lock_sounds" -> "Lock Screen Studio"
            id == "heads_up" || id == "badges" -> "Notification Studio"
            id == "battery_percent" -> "Status Bar Studio"
            id == "touch_sounds" || id == "haptics" -> "Volume Studio"
            id == "show_taps" || id == "auto_rotate" -> "Gesture Studio"
            id == "animations" || id == "refresh_rate" -> "Performance Studio"
            "aod" in id || "keyguard" in id || "horizon" in id -> "Lock Screen Studio"
            id == "clock_seconds" || id == "hide_icons" -> "Status Bar Studio"
            "recents" in id || "freeform" in id || "desktop" in id -> "Multitasking Studio"
            "cpu" in id || "motion" in id -> "Performance Studio"
            else -> "Theme Studio"
        }
    }

    private fun read(settingId: String): String? {
        val (namespace, key) = settingId.split("/")
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("settings get $namespace $key")
        return if (ok) out.trim() else null
    }

    private fun command(settingId: String, value: String?): String {
        val (namespace, key) = settingId.split("/")
        return if (value == null) {
            "settings delete $namespace $key"
        } else {
            "settings put $namespace $key ${ShellInputValidator.quote(value)}"
        }
    }

    private suspend fun originals(): JSONObject = runCatching {
        JSONObject(AppPreferences.get(AppPreferences.OS_HUB_ORIGINALS_JSON, "{}").first())
    }.getOrDefault(JSONObject())

    /** The option whose values all match the device right now, or "" if none does. */
    suspend fun current(tweak: OsTweak): String = withContext(Dispatchers.IO) {
        val live = tweak.settingIds.associateWith { read(it) }
        tweak.options.firstOrNull { (value, _) ->
            tweak.writesFor(value).all { live[it.settingId] == (it.value ?: "null") }
        }?.first.orEmpty()
    }

    suspend fun apply(tweak: OsTweak, value: String): Boolean = withContext(Dispatchers.IO) {
        val writes = tweak.writesFor(value)
        if (writes.isEmpty()) return@withContext false
        val saved = originals()
        for (write in writes) {
            if (saved.has(write.settingId)) continue
            // Never change a setting whose previous value could not be read.
            saved.put(write.settingId, read(write.settingId) ?: return@withContext false)
        }
        AppPreferences.set(AppPreferences.OS_HUB_ORIGINALS_JSON, saved.toString())
        ShizukuProcessHelper.runCommand(writes.joinToString(" && ") { command(it.settingId, it.value) })
    }

    suspend fun reset(tweaks: List<OsTweak>): Boolean = withContext(Dispatchers.IO) {
        val saved = originals()
        var allOk = true
        for (id in tweaks.flatMap { it.settingIds }.distinct()) {
            if (!saved.has(id)) continue
            val old = saved.getString(id)
            if (ShizukuProcessHelper.runCommand(command(id, old.takeUnless { it == "null" }))) {
                saved.remove(id)
            } else {
                allOk = false
            }
        }
        AppPreferences.set(AppPreferences.OS_HUB_ORIGINALS_JSON, saved.toString())
        allOk
    }
}
