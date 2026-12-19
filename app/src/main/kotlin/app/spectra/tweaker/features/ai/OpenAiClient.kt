// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** Model metadata returned by `/models` (OpenRouter fills capabilities/pricing; others fill [id] only). */
data class AiModelInfo(
    val id: String,
    val name: String = id,
    val supportsTools: Boolean? = null,
    val isFree: Boolean = false,
    val contextLength: Int? = null,
    val promptPricePerMillion: Double? = null,
)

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

    suspend fun fetchModels(): List<AiModelInfo> {
        val openRouter = AiProvider.isOpenRouter(baseUrl)
        // Fetch every model (no supported_parameters filter) so the picker can show both tool-capable and chat-only models.
        val raw = AiHttp.getJson(modelsUrl(baseUrl), headers(), listOf(apiKey))
        return parseModels(raw, openRouter = openRouter)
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
                // Cap output tokens so providers like OpenRouter don't reserve the model's full 32K+ limit against credits.
                val useCompletionTokens = model.startsWith("gpt-5", ignoreCase = true) ||
                    model.startsWith("o1", ignoreCase = true) ||
                    model.startsWith("o3", ignoreCase = true) ||
                    model.startsWith("o4", ignoreCase = true)
                if (useCompletionTokens) addProperty("max_completion_tokens", 2048)
                else addProperty("max_tokens", 2048)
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

        /** Model ids that are never chat models. */
        private val NON_CHAT = listOf("embed", "tts", "whisper", "dall-e", "image", "audio", "realtime", "moderation", "transcribe", "search")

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

        fun parseModels(raw: String, openRouter: Boolean = false): List<AiModelInfo> = try {
            val arr = JsonParser.parseString(raw).asJsonObject.getAsJsonArray("data")
            arr?.mapNotNull { el ->
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val id = obj.get("id")?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.ifEmpty { null }
                    ?: return@mapNotNull null
                if (NON_CHAT.any { id.contains(it, ignoreCase = true) }) return@mapNotNull null
                if (!openRouter) {
                    AiModelInfo(id = id)
                } else {
                    val name = obj.get("name")?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.ifEmpty { null } ?: id
                    val contextLength = obj.get("context_length")?.takeIf { it.isJsonPrimitive }?.asInt?.takeIf { it > 0 }
                    val pricing = obj.get("pricing")?.takeIf { it.isJsonObject }?.asJsonObject
                    val promptPrice = pricing?.get("prompt")?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()
                    val completionPrice = pricing?.get("completion")?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()
                    val promptPerMillion = promptPrice?.let { it * 1_000_000.0 }
                    val isFree = id.endsWith(":free", ignoreCase = true) ||
                        (promptPrice != null && promptPrice == 0.0 && (completionPrice == null || completionPrice == 0.0))
                    val params = obj.get("supported_parameters")?.takeIf { it.isJsonArray }?.asJsonArray
                    val supportsTools = params?.any { it.isJsonPrimitive && it.asString == "tools" } ?: false
                    AiModelInfo(
                        id = id,
                        name = name,
                        supportsTools = supportsTools,
                        isFree = isFree,
                        contextLength = contextLength,
                        promptPricePerMillion = promptPerMillion,
                    )
                }
            }?.sortedBy { it.id.lowercase() }.orEmpty()
        } catch (e: Exception) {
            throw AiException(AiErrorKind.OTHER, "The endpoint did not return a model list.")
        }
    }
}
