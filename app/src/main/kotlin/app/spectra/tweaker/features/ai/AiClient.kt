// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

/** [rawParts] keeps the model's own parts verbatim (Gemini needs thoughtSignature passed back). */
data class AiReply(val text: String?, val toolCalls: List<AiToolCall>, val rawParts: String? = null)

interface AiClient {
    suspend fun complete(system: String, history: List<AiMessage>, tools: List<AiToolSpec>): AiReply
}
