// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import app.spectra.tweaker.data.AppPreferences
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** [mode] is "auto" for T0 reads; Phase 5 adds "session" and "confirmed". Strings are short summaries only. */
data class AiLogEntry(
    val time: Long,
    val tool: String,
    val args: String,
    val tier: String,
    val mode: String,
    val result: String,
)

/** Ring buffer of the last [MAX] tool calls, stored as JSON in DataStore. Never holds keys. */
object AiActionLog {
    const val MAX = 100
    private const val FIELD_MAX = 160
    private val mutex = Mutex()

    fun summarize(s: String): String = s.replace(Regex("\\s+"), " ").trim().take(FIELD_MAX)

    fun encode(list: List<AiLogEntry>): String = JsonArray().also { arr ->
        list.forEach { e ->
            arr.add(JsonObject().apply {
                addProperty("t", e.time)
                addProperty("tool", e.tool)
                addProperty("args", e.args)
                addProperty("tier", e.tier)
                addProperty("mode", e.mode)
                addProperty("result", e.result)
            })
        }
    }.toString()

    fun decode(json: String?): List<AiLogEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            JsonParser.parseString(json).asJsonArray.mapNotNull { el ->
                val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                AiLogEntry(
                    time = o.get("t")?.asLong ?: 0L,
                    tool = o.get("tool")?.asString ?: return@mapNotNull null,
                    args = o.get("args")?.asString.orEmpty(),
                    tier = o.get("tier")?.asString.orEmpty(),
                    mode = o.get("mode")?.asString.orEmpty(),
                    result = o.get("result")?.asString.orEmpty(),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun push(list: List<AiLogEntry>, entry: AiLogEntry): List<AiLogEntry> = (list + entry).takeLast(MAX)

    suspend fun log(entry: AiLogEntry) {
        try {
            mutex.withLock {
                val cur = decode(AppPreferences.get(AppPreferences.AI_ACTION_LOG_JSON, "").first())
                AppPreferences.set(AppPreferences.AI_ACTION_LOG_JSON, encode(push(cur, entry)))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The audit log must never break a tool call.
        }
    }

    suspend fun read(): List<AiLogEntry> =
        decode(AppPreferences.get(AppPreferences.AI_ACTION_LOG_JSON, "").first())

    suspend fun clear() = AppPreferences.set(AppPreferences.AI_ACTION_LOG_JSON, "")
}
