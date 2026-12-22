// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.os.Bundle
import org.json.JSONObject

/** How the fake call is delivered. Both engines use the same Compose call screen. */
enum class CallEngine(val id: String) {
    /** Spectra rings, shows the call screen and plays audio itself. Works everywhere. */
    STANDALONE("standalone"),

    /** A real self-managed Telecom call: system audio routing, Bluetooth, call chip. */
    TELECOM("telecom"),

    /** A managed Telecom call: the phone's own dialer draws it and rings. */
    DIALER("dialer");

    companion object {
        fun fromId(id: String?): CallEngine = entries.firstOrNull { it.id == id } ?: STANDALONE
    }
}

object FakeCallStyles {
    const val M3E = "Android 17 (M3E)"
    const val COLOROS = "ColorOS / OxygenOS"
    const val SAMSUNG = "Samsung One UI"
    const val PIXEL = "Google Pixel"
    const val XIAOMI = "Xiaomi HyperOS"
    const val SPECTRA = "Spectra"
    val all = listOf(M3E, COLOROS, SAMSUNG, PIXEL, XIAOMI, SPECTRA)
}

object FakeCallVoices {
    val presets = listOf(
        "Mom" to "Hello? Can you hear me?\nWhere are you right now?\nOkay, please come home soon, I need your help.",
        "Boss" to "Hi, sorry to call you like this.\nSomething urgent came up with the work.\nCan you step out and call me back in five minutes?",
        "Friend" to "Hey! What are you doing?\nI'm waiting outside.\nHurry up, we're going to be late.",
        "Delivery" to "Hello, I have a delivery for you.\nI'm near your address.\nCan you come and collect it, please?",
    )
}

object FakeCallRingtone {
    const val DEFAULT = "Default"
    const val CUSTOM = "Custom"
    const val VIBRATE_ONLY = "Vibrate Only"
    const val SILENT = "Silent"
}

data class FakeCallConfig(
    val name: String = "Mom",
    val number: String = "+91 98765 43210",
    val avatarText: String = "M",
    val avatarPath: String = "",
    val label: String = "Mobile",
    val style: String = FakeCallStyles.M3E,
    val ringtoneType: String = FakeCallRingtone.DEFAULT,
    val ringtoneUri: String = "",
    val vibrate: Boolean = true,
    val voiceUri: String = "",
    /** Spoken by text-to-speech when no audio file is chosen; one line per sentence. */
    val voiceText: String = "",
    val echoVoice: Boolean = false,
    val swipeToAnswer: Boolean = false,
    val quickReplies: Boolean = true,
    val hdVoice: Boolean = true,
    val spamLikely: Boolean = false,
    val simSlot: Int = 1,
    val autoEndSeconds: Int = 0,
    val ringTimeoutSeconds: Int = 45,
    val delaySeconds: Int = 5,
    val engine: CallEngine = CallEngine.STANDALONE,
) {
    /** Name shown on the call screen; falls back to the number for unsaved callers. */
    val displayName: String get() = name.ifBlank { number.ifBlank { "Unknown" } }

    /** Secondary line: the number, unless it is already the title. */
    val displayNumber: String get() = if (name.isBlank()) "" else number

    val initials: String
        get() = avatarText.ifBlank { displayName.take(1) }.uppercase()

    fun toJson(): String = JSONObject().apply {
        put("name", name)
        put("number", number)
        put("avatarText", avatarText)
        put("avatarPath", avatarPath)
        put("label", label)
        put("style", style)
        put("ringtoneType", ringtoneType)
        put("ringtoneUri", ringtoneUri)
        put("vibrate", vibrate)
        put("voiceUri", voiceUri)
        put("voiceText", voiceText)
        put("echoVoice", echoVoice)
        put("swipeToAnswer", swipeToAnswer)
        put("quickReplies", quickReplies)
        put("hdVoice", hdVoice)
        put("spamLikely", spamLikely)
        put("simSlot", simSlot)
        put("autoEndSeconds", autoEndSeconds)
        put("ringTimeoutSeconds", ringTimeoutSeconds)
        put("delaySeconds", delaySeconds)
        put("engine", engine.id)
    }.toString()

    fun toBundle(): Bundle = Bundle().apply { putString(KEY_JSON, toJson()) }

    companion object {
        private const val KEY_JSON = "fake_call_config_json"

        fun fromJson(raw: String?): FakeCallConfig = runCatching {
            val o = JSONObject(raw.orEmpty())
            val d = FakeCallConfig()
            FakeCallConfig(
                name = o.optString("name", d.name),
                number = o.optString("number", d.number),
                avatarText = o.optString("avatarText", d.avatarText),
                avatarPath = o.optString("avatarPath", d.avatarPath),
                label = o.optString("label", d.label),
                style = o.optString("style", d.style),
                ringtoneType = o.optString("ringtoneType", d.ringtoneType),
                ringtoneUri = o.optString("ringtoneUri", d.ringtoneUri),
                vibrate = o.optBoolean("vibrate", d.vibrate),
                voiceUri = o.optString("voiceUri", d.voiceUri),
                voiceText = o.optString("voiceText", d.voiceText),
                echoVoice = o.optBoolean("echoVoice", d.echoVoice),
                swipeToAnswer = o.optBoolean("swipeToAnswer", d.swipeToAnswer),
                quickReplies = o.optBoolean("quickReplies", d.quickReplies),
                hdVoice = o.optBoolean("hdVoice", d.hdVoice),
                spamLikely = o.optBoolean("spamLikely", d.spamLikely),
                simSlot = o.optInt("simSlot", d.simSlot),
                autoEndSeconds = o.optInt("autoEndSeconds", d.autoEndSeconds),
                ringTimeoutSeconds = o.optInt("ringTimeoutSeconds", d.ringTimeoutSeconds),
                delaySeconds = o.optInt("delaySeconds", d.delaySeconds),
                engine = CallEngine.fromId(o.optString("engine", d.engine.id)),
            )
        }.getOrDefault(FakeCallConfig())

        fun fromBundle(b: Bundle?): FakeCallConfig = fromJson(b?.getString(KEY_JSON))
    }
}
