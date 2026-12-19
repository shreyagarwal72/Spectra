// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** Gemini generateContent with function declarations. The API key goes in a header, never the URL. */
class GeminiClient(private val apiKey: String, private val model: String) : AiClient {

    override suspend fun complete(system: String, history: List<AiMessage>, tools: List<AiToolSpec>): AiReply {
        val body = buildBody(system, history, tools)
        val raw = AiHttp.postJson(url(model), mapOf("x-goog-api-key" to apiKey), body.toString(), listOf(apiKey))
        return parseReply(raw)
    }

    companion object {
        private val MODEL_ID_REGEX = Regex("^[a-zA-Z0-9._-]+$")
        fun url(model: String): String {
            val safe = model.trim()
            require(MODEL_ID_REGEX.matches(safe)) { "Invalid Gemini model id" }
            return "https://generativelanguage.googleapis.com/v1beta/models/$safe:generateContent"
        }

        fun buildBody(system: String, history: List<AiMessage>, tools: List<AiToolSpec>, upperCaseTypes: Boolean = false): JsonObject {
            val contents = JsonArray()
            for (m in history) {
                when (m.role) {
                    AiRole.USER -> contents.add(content("user", userParts(m)))
                    AiRole.ASSISTANT -> contents.add(content("model", modelParts(m)))
                    AiRole.TOOL -> contents.add(content("user", JsonArray().also { arr ->
                        m.parts.filterIsInstance<AiPart.ToolResult>().forEach { r ->
                            arr.add(JsonObject().apply {
                                add("functionResponse", JsonObject().apply {
                                    addProperty("name", r.result.name)
                                    add("response", JsonObject().apply { addProperty("output", r.result.json) })
                                })
                            })
                        }
                    }))
                }
            }
            return JsonObject().apply {
                add("systemInstruction", JsonObject().apply {
                    add("parts", JsonArray().also { it.add(JsonObject().apply { addProperty("text", system) }) })
                })
                add("contents", contents)
                if (tools.isNotEmpty()) {
                    add("tools", JsonArray().also { arr ->
                        arr.add(JsonObject().apply {
                            add("functionDeclarations", JsonArray().also { d -> tools.forEach { d.add(AiSchema.toGeminiDeclaration(it, upperCaseTypes)) } })
                        })
                    })
                }
            }
        }

        private fun content(role: String, parts: JsonArray) = JsonObject().apply {
            addProperty("role", role)
            add("parts", parts)
        }

        private fun userParts(m: AiMessage) = JsonArray().also { arr ->
            m.parts.forEach { p ->
                when (p) {
                    is AiPart.Text -> arr.add(JsonObject().apply { addProperty("text", p.text) })
                    is AiPart.Image -> arr.add(JsonObject().apply {
                        add("inlineData", JsonObject().apply { addProperty("mimeType", p.mime); addProperty("data", p.base64) })
                    })
                    else -> Unit
                }
            }
        }

        /** The model's own parts are replayed verbatim when kept (thoughtSignature must round-trip). */
        private fun modelParts(m: AiMessage): JsonArray {
            m.parts.filterIsInstance<AiPart.Raw>().firstOrNull()?.let {
                runCatching { return JsonParser.parseString(it.json).asJsonArray }
            }
            return JsonArray().also { arr ->
                m.parts.forEach { p ->
                    when (p) {
                        is AiPart.Text -> arr.add(JsonObject().apply { addProperty("text", p.text) })
                        is AiPart.ToolCall -> arr.add(JsonObject().apply {
                            add("functionCall", JsonObject().apply {
                                addProperty("name", p.call.name)
                                add("args", runCatching { JsonParser.parseString(p.call.argsJson).asJsonObject }.getOrDefault(JsonObject()))
                            })
                        })
                        else -> Unit
                    }
                }
            }
        }

        fun parseReply(raw: String): AiReply {
            val root = try {
                JsonParser.parseString(raw).asJsonObject
            } catch (e: Exception) {
                throw AiException(AiErrorKind.OTHER, "The provider sent a response Spectra could not read.")
            }
            val cand = root.getAsJsonArray("candidates")?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            val parts = cand?.getAsJsonObject("content")?.getAsJsonArray("parts")
            if (parts == null || parts.size() == 0) {
                val blocked = root.getAsJsonObject("promptFeedback")?.get("blockReason") != null ||
                    cand?.get("finishReason")?.asString in setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST")
                if (blocked) throw AiException(AiErrorKind.BLOCKED, "The provider blocked this request.")
                throw AiException(AiErrorKind.EMPTY, "The provider returned an empty reply.")
            }
            val text = StringBuilder()
            val calls = mutableListOf<AiToolCall>()
            parts.forEachIndexed { i, el ->
                val o = el.asJsonObject
                if (o.get("thought")?.asBoolean == true) return@forEachIndexed
                o.get("text")?.takeIf { it.isJsonPrimitive }?.let { text.append(it.asString) }
                o.getAsJsonObject("functionCall")?.let { fc ->
                    val name = fc.get("name")?.asString ?: return@let
                    calls += AiToolCall(fc.get("id")?.asString ?: "call_$i", name, (fc.get("args") ?: JsonObject()).toString())
                }
            }
            val t = text.toString().trim().ifEmpty { null }
            if (t == null && calls.isEmpty()) throw AiException(AiErrorKind.EMPTY, "The provider returned an empty reply.")
            return AiReply(t, calls, parts.toString())
        }
    }
}
