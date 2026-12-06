// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

/** Bring-your-own-key AI providers. Model lists are copied from Petal and must be re-verified. */
enum class AiProvider(
    val id: String,
    val displayName: String,
    val keyUrl: String,
    val defaultModel: String,
    val models: List<String>,
) {
    GEMINI(
        "gemini", "Google Gemini", "https://aistudio.google.com/app/apikey",
        "gemini-3.5-flash-lite", listOf("gemini-3.5-flash-lite", "gemini-3.6-flash"),
    ),
    GROQ(
        "groq", "Groq", "https://console.groq.com/keys",
        "openai/gpt-oss-120b", listOf("openai/gpt-oss-120b", "qwen/qwen3.6-27b"),
    ),
    CUSTOM("custom", "Custom (OpenAI-compatible)", "", "", emptyList());

    companion object {
        fun fromId(id: String?): AiProvider = entries.firstOrNull { it.id == id } ?: GEMINI
    }
}
