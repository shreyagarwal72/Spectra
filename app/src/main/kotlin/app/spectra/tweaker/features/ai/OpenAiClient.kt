// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** OpenAI-compatible chat/completions (Groq, OpenRouter, OpenAI, DeepSeek, Mistral, custom) with tool calling. */
class OpenAiClient(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
) : AiClient {

    override suspend fun complete(system: String, history: List<AiMessage>, tools: List<AiToolSpec>): AiReply {
        val body = buildBody(model, system, history, tools, openRouter = AiProvider.isOpenRouter(baseUrl))
        val raw = AiHttp.postJson(chatUrl(baseUrl), headers(), body.toString(), listOf(apiKey))
        return parseReply(raw)
    }

    suspend fun fetchModels(): List<String> {
        val openRouter = AiProvider.isOpenRouter(baseUrl)
        // OpenRouter can filter to models that support tool calling, which Spectra AI needs.
        val url = modelsUrl(baseUrl) + if (openRouter) "?supported_parameters=tools" else ""
        val raw = AiHttp.getJson(url, headers(), listOf(apiKey))
        return parseModels(raw)
    }

    private fun headers(): Map<String, String> = buildMap {
        if (apiKey.isNotBlank()) put("Authorization", "Bearer $apiKey")
        if (AiProvider.isOpenRouter(baseUrl)) {
            put("HTTP-Referer", "https://github.com/shreyagarwal72/Spectra")
            put("X-Title", "Spectra")
        }
    }

    companion object {
        fun chatUrl(base: String): String {
            val b = base.trim().trimEnd('/')
            return if (b.endsWith("/chat/completions")) b else "$b/chat/completions"
        }

        fun modelsUrl(base: String): String {
            var b = base.trim().trimEnd('/')
            if (b.endsWith("/chat/completions")) b = b.removeSuffix("/chat/completions")
            return "$b/models"
        }

        fun buildBody(
            model: String,
            system: String,
            history: List<AiMessage>,
            tools: List<AiToolSpec>,
            openRouter: Boolean = false,
        ): JsonObject {
            val messages = JsonArray()
            messages.add(JsonObject().apply { addProperty("role", "system"); addProperty("content", system) })
            for (m in history) {
                when (m.role) {
                    AiRole.USER -> messages.add(userMessage(m))
                    AiRole.ASSISTANT -> messages.add(assistantMessage(m))
                    AiRole.TOOL -> m.parts.filterIsInstance<AiPart.ToolResult>().forEach { r ->
                        messages.add(JsonObject().apply {
                            addProperty("role", "tool")
                            addProperty("tool_call_id", r.result.callId)
                            addProperty("content", r.result.json)
                        })
                    }
                }
            }
            return JsonObject().apply {
                addProperty("model", model)
                add("messages", messages)
                if (tools.isNotEmpty()) {
                    add("tools", JsonArray().also { a -> tools.forEach { a.add(AiSchema.toOpenAiTool(it)) } })
                    addProperty("tool_choice", "auto")
                    // Only route to OpenRouter backends that actually support tools (avoids their 404).
                    if (openRouter) add("provider", JsonObject().apply { addProperty("require_parameters", true) })
                }
            }
        }

        private fun userMessage(m: AiMessage): JsonObject {
            val images = m.parts.filterIsInstance<AiPart.Image>()
            val text = m.parts.filterIsInstance<AiPart.Text>().joinToString("\n") { it.text }
            return JsonObject().apply {
                addProperty("role", "user")
                if (images.isEmpty()) {
                    addProperty("content", text)
                } else {
                    add("content", JsonArray().also { arr ->
                        if (text.isNotBlank()) arr.add(JsonObject().apply { addProperty("type", "text"); addProperty("text", text) })
                        images.forEach { img ->
                            arr.add(JsonObject().apply {
                                addProperty("type", "image_url")
                                add("image_url", JsonObject().apply { addProperty("url", "data:${img.mime};base64,${img.base64}") })
                            })
                        }
                    })
                }
            }
        }

        private fun assistantMessage(m: AiMessage): JsonObject {
            val text = m.parts.filterIsInstance<AiPart.Text>().joinToString("\n") { it.text }
            val calls = m.parts.filterIsInstance<AiPart.ToolCall>()
            return JsonObject().apply {
                addProperty("role", "assistant")
                if (text.isNotBlank()) addProperty("content", text) else add("content", com.google.gson.JsonNull.INSTANCE)
                if (calls.isNotEmpty()) {
                    add("tool_calls", JsonArray().also { arr ->
                        calls.forEach { c ->
                            arr.add(JsonObject().apply {
                                addProperty("id", c.call.id)
                                addProperty("type", "function")
                                add("function", JsonObject().apply {
                                    addProperty("name", c.call.name)
                                    addProperty("arguments", c.call.argsJson)
                                })
                            })
                        }
                    })
                }
            }
        }

        /** Model ids that are never chat models (Orion-style filter). */
        private val NON_CHAT = listOf("embed", "tts", "whisper", "dall-e", "image", "moderation", "transcribe", "audio")

        private val THINK = Regex("(?s)<think>.*?</think>")

        fun parseReply(raw: String): AiReply {
            val root = try {
                JsonParser.parseString(raw).asJsonObject
            } catch (e: Exception) {
                throw AiException(AiErrorKind.OTHER, "The provider sent a response Spectra could not read.")
            }
            val msg = root.getAsJsonArray("choices")?.firstOrNull()?.takeIf { it.isJsonObject }
                ?.asJsonObject?.getAsJsonObject("message")
                ?: throw AiException(AiErrorKind.EMPTY, "The provider returned an empty reply.")
            val content = msg.get("content")?.takeIf { it.isJsonPrimitive }?.asString
                ?.replace(THINK, "")?.trim()?.ifEmpty { null }
            val calls = msg.getAsJsonArray("tool_calls")?.mapIndexedNotNull { i, el ->
                val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapIndexedNotNull null
                val f = o.getAsJsonObject("function") ?: return@mapIndexedNotNull null
                val name = f.get("name")?.asString ?: return@mapIndexedNotNull null
                AiToolCall(o.get("id")?.asString ?: "call_$i", name, argsString(f.get("arguments")))
            }.orEmpty()
            if (content == null && calls.isEmpty()) throw AiException(AiErrorKind.EMPTY, "The provider returned an empty reply.")
            return AiReply(content, calls)
        }

        private fun argsString(el: JsonElement?): String = when {
            el == null || el.isJsonNull -> "{}"
            el.isJsonPrimitive -> el.asString.ifBlank { "{}" }
            else -> el.toString()
        }

        fun parseModels(raw: String): List<String> = try {
            JsonParser.parseString(raw).asJsonObject.getAsJsonArray("data")
                ?.mapNotNull { it.asJsonObject.get("id")?.asString }
                ?.filterNot { id -> NON_CHAT.any { id.contains(it, ignoreCase = true) } }
                ?.sorted().orEmpty()
        } catch (e: Exception) {
            throw AiException(AiErrorKind.OTHER, "The endpoint did not return a model list.")
        }
    }
}
