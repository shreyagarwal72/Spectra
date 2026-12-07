// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

/**
 * Bring-your-own-key AI providers. Everything except Gemini speaks the OpenAI chat/completions format.
 * [baseUrl] is empty for Gemini (native client) and Custom (user-supplied).
 */
enum class AiProvider(
    val id: String,
    val displayName: String,
    val shortName: String,
    val keyUrl: String,
    val baseUrl: String,
    val defaultModel: String,
    val models: List<String>,
) {
    GEMINI(
        "gemini", "Google Gemini", "Gemini", "https://aistudio.google.com/app/apikey", "",
        "gemini-3.5-flash-lite", listOf("gemini-3.5-flash-lite", "gemini-3.6-flash"),
    ),
    GROQ(
        "groq", "Groq", "Groq", "https://console.groq.com/keys", "https://api.groq.com/openai/v1",
        "openai/gpt-oss-120b", listOf("openai/gpt-oss-120b", "qwen/qwen3.6-27b"),
    ),
    OPENROUTER(
        "openrouter", "OpenRouter", "OpenRouter", "https://openrouter.ai/keys", "https://openrouter.ai/api/v1",
        "openrouter/auto", listOf("openrouter/auto"),
    ),
    OPENAI(
        "openai", "OpenAI", "OpenAI", "https://platform.openai.com/api-keys", "https://api.openai.com/v1",
        "gpt-5-mini", listOf("gpt-5-mini"),
    ),
    DEEPSEEK(
        "deepseek", "DeepSeek", "DeepSeek", "https://platform.deepseek.com/api_keys", "https://api.deepseek.com/v1",
        "deepseek-chat", listOf("deepseek-chat"),
    ),
    MISTRAL(
        "mistral", "Mistral", "Mistral", "https://console.mistral.ai/api-keys", "https://api.mistral.ai/v1",
        "mistral-small-latest", listOf("mistral-small-latest"),
    ),
    CUSTOM("custom", "Custom (OpenAI-compatible)", "Custom", "", "", "", emptyList());

    /** True for providers whose model list can be fetched from an OpenAI-style /models endpoint. */
    val canFetchModels: Boolean get() = this != GEMINI

    companion object {
        fun fromId(id: String?): AiProvider = entries.firstOrNull { it.id == id } ?: GEMINI

        fun isOpenRouter(endpoint: String) = endpoint.contains("openrouter.ai", ignoreCase = true)
    }
}
