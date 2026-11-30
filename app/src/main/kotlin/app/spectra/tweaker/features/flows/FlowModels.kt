// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Events that can start a flow. [intentAction] is the system broadcast the engine listens to. */
enum class FlowTrigger(val label: String, val intentAction: String) {
    CHARGER_CONNECTED("Charger connected", "android.intent.action.ACTION_POWER_CONNECTED"),
    CHARGER_DISCONNECTED("Charger disconnected", "android.intent.action.ACTION_POWER_DISCONNECTED"),
    BATTERY_LOW("Battery low", "android.intent.action.BATTERY_LOW"),
    BATTERY_OKAY("Battery okay again", "android.intent.action.BATTERY_OKAY"),
    SCREEN_ON("Screen turns on", "android.intent.action.SCREEN_ON"),
    SCREEN_OFF("Screen turns off", "android.intent.action.SCREEN_OFF"),
    HEADSET_PLUGGED("Wired headset plugged in", "android.intent.action.HEADSET_PLUG"),
    HEADSET_UNPLUGGED("Wired headset unplugged", "android.intent.action.HEADSET_PLUG"),
    AIRPLANE_MODE_CHANGED("Airplane mode toggled", "android.intent.action.AIRPLANE_MODE");

    companion object {
        fun fromName(name: String?): FlowTrigger? = entries.firstOrNull { it.name == name }
    }
}

/** What a flow does. [paramHint] is non-null when the action needs a user-supplied value. */
enum class FlowAction(val label: String, val paramHint: String? = null) {
    TORCH_ON("Turn flashlight on"),
    TORCH_OFF("Turn flashlight off"),
    RINGER_NORMAL("Ringer: sound"),
    RINGER_VIBRATE("Ringer: vibrate"),
    RINGER_SILENT("Ringer: silent"),
    DND_ON("Do Not Disturb on"),
    DND_OFF("Do Not Disturb off"),
    MEDIA_VOLUME("Set media volume", "Volume percent (0-100)"),
    LAUNCH_APP("Launch app", "Package name, e.g. com.spotify.music"),
    LAUNCH_ACTIVITY("Launch activity", "Component, e.g. com.android.settings/.Settings"),
    NOTIFY("Show notification", "Notification text"),
    SHELL("Run shell command (Shizuku)", "Command, e.g. settings put global ...");

    companion object {
        fun fromName(name: String?): FlowAction? = entries.firstOrNull { it.name == name }
    }
}

data class FlowRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val trigger: FlowTrigger,
    val action: FlowAction,
    val param: String = "",
    val enabled: Boolean = true,
)

object FlowCodec {
    fun encode(rules: List<FlowRule>): String {
        val arr = JSONArray()
        rules.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("trigger", it.trigger.name)
                    .put("action", it.action.name)
                    .put("param", it.param)
                    .put("enabled", it.enabled)
            )
        }
        return arr.toString()
    }

    /** Tolerant parser: malformed entries are skipped instead of failing the whole list. */
    fun decode(json: String?): List<FlowRule> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val trigger = FlowTrigger.fromName(o.optString("trigger")) ?: return@mapNotNull null
                val action = FlowAction.fromName(o.optString("action")) ?: return@mapNotNull null
                FlowRule(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = o.optString("name").ifBlank { "${trigger.label} → ${action.label}" },
                    trigger = trigger,
                    action = action,
                    param = o.optString("param"),
                    enabled = o.optBoolean("enabled", true),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
