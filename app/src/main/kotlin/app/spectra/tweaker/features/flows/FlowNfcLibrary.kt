// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.json.JSONArray
import org.json.JSONObject

/** Registered NFC tag entry stored in Spectra's tag library. */
data class NfcTagRecord(
    val id: String,
    val uid: String,
    val label: String,
    val mimeType: String = FlowNfcLibrary.SPECTRA_MIME_TYPE,
    val payload: String = "",
    val linkedFlowId: String? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("uid", uid)
        .put("label", label)
        .put("mimeType", mimeType)
        .put("payload", payload)
        .apply { if (linkedFlowId != null) put("linkedFlowId", linkedFlowId) }

    companion object {
        fun fromJson(obj: JSONObject?): NfcTagRecord? {
            if (obj == null) return null
            val id = obj.optString("id").trim()
            val uid = obj.optString("uid").trim()
            if (id.isEmpty() || uid.isEmpty()) return null
            return NfcTagRecord(
                id = id,
                uid = uid,
                label = obj.optString("label").ifBlank { uid },
                mimeType = obj.optString("mimeType").ifBlank { FlowNfcLibrary.SPECTRA_MIME_TYPE },
                payload = obj.optString("payload"),
                linkedFlowId = obj.optString("linkedFlowId").takeIf { it.isNotBlank() },
            )
        }
    }
}

/**
 * Pure Kotlin NFC tag library, payload validator, and 6 starter NFC templates.
 * Uses only the dedicated MIME type `application/vnd.spectra.tag` (never web URLs).
 */
object FlowNfcLibrary {
    const val SPECTRA_MIME_TYPE = "application/vnd.spectra.tag"

    fun isValidSpectraMime(mime: String?): Boolean =
        mime?.trim().equals(SPECTRA_MIME_TYPE, ignoreCase = true)

    fun isAllowedPayload(payload: String): Boolean {
        val trimmed = payload.trim()
        return !trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
    }

    fun encodeTags(tags: List<NfcTagRecord>): String =
        JSONArray().apply { tags.forEach { put(it.toJson()) } }.toString()

    fun decodeTags(json: String?): List<NfcTagRecord> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { NfcTagRecord.fromJson(arr.optJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    /** Six starter NFC flow templates. */
    fun starterTemplates(): List<FlowRule> = listOf(
        FlowRule(id = "nfc-desk", name = "Desk Tag — Focus Mode", trigger = FlowTrigger.NFC_TAG_SCANNED, triggerParam = "desk", enabled = false),
        FlowRule(id = "nfc-bedside", name = "Bedside Tag — Sleep", trigger = FlowTrigger.NFC_TAG_SCANNED, triggerParam = "bedside", enabled = false),
        FlowRule(id = "nfc-car", name = "Car Mount — Drive Mode", trigger = FlowTrigger.NFC_TAG_SCANNED, triggerParam = "car", enabled = false),
        FlowRule(id = "nfc-door", name = "Front Door — Home Entry", trigger = FlowTrigger.NFC_TAG_SCANNED, triggerParam = "door", enabled = false),
        FlowRule(id = "nfc-gym", name = "Gym Locker — Workout", trigger = FlowTrigger.NFC_TAG_SCANNED, triggerParam = "gym", enabled = false),
        FlowRule(id = "nfc-guest", name = "Guest Tag — Share Wi-Fi", trigger = FlowTrigger.NFC_TAG_SCANNED, triggerParam = "guest", enabled = false),
    )
}
