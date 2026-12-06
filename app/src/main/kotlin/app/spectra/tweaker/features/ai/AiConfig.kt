// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import android.content.Context
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

const val GROQ_BASE_URL = "https://api.groq.com/openai/v1"

/** Resolved provider settings. toString never includes the key. */
data class AiConfig(val provider: AiProvider, val model: String, val endpoint: String, val apiKey: String) {
    override fun toString() = "AiConfig(${provider.id}, $model)"

    fun createClient(): AiClient = when (provider) {
        AiProvider.GEMINI -> GeminiClient(apiKey, model)
        AiProvider.GROQ, AiProvider.CUSTOM -> OpenAiClient(endpoint, apiKey, model)
    }

    /** Gemini models accept images; Groq's current list has no vision models; custom endpoints are unknown. */
    val supportsVision: Boolean get() = provider == AiProvider.GEMINI
}

object AiConfigLoader {
    fun isValidEndpoint(e: String) = e.startsWith("https://") && e.none { it.isWhitespace() } && e.length > 10

    suspend fun load(context: Context, requireModel: Boolean = true): AiConfig {
        val provider = AiProvider.fromId(AppPreferences.get(AppPreferences.AI_PROVIDER, AiProvider.GEMINI.id).first())
        val model = AppPreferences.get(AppPreferences.aiModelKey(provider.id), provider.defaultModel).first().trim()
        val endpoint = when (provider) {
            AiProvider.GEMINI -> ""
            AiProvider.GROQ -> GROQ_BASE_URL
            AiProvider.CUSTOM -> AppPreferences.get(AppPreferences.AI_CUSTOM_ENDPOINT, "").first().trim()
        }
        if (provider == AiProvider.CUSTOM && !isValidEndpoint(endpoint)) {
            throw AiException(AiErrorKind.BAD_ENDPOINT, "Set a valid https:// endpoint in AI settings.")
        }
        if (requireModel && model.isBlank()) throw AiException(AiErrorKind.OTHER, "Choose a model in AI settings.")
        val key = withContext(Dispatchers.IO) { AiKeyVault(context.applicationContext).load(provider) }
        return when (key) {
            is VaultResult.Failed -> throw AiException(AiErrorKind.OTHER, key.reason)
            is VaultResult.Ok -> AiConfig(provider, model, endpoint, key.value ?: throw AiException(AiErrorKind.MISSING_KEY, "Add your API key in AI settings."))
        }
    }
}
