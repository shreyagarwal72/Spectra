// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

/** Risk tier of a tool. T0 runs freely, T1 needs a Trust Session or confirmation, T2 always asks. */
enum class AiTier { T0_READ, T1_REVERSIBLE, T2_DESTRUCTIVE }

enum class AiRole { USER, ASSISTANT, TOOL }

/** One piece of a message. [Raw] keeps provider JSON verbatim (needed for Gemini thoughtSignature). */
sealed interface AiPart {
    data class Text(val text: String) : AiPart
    data class ToolCall(val call: AiToolCall) : AiPart
    data class ToolResult(val result: AiToolResult) : AiPart
    /** Base64 image (screenshots); only sent to vision-capable models. */
    data class Image(val mime: String, val base64: String) : AiPart
    data class Raw(val json: String) : AiPart
}

data class AiMessage(val role: AiRole, val parts: List<AiPart>)

data class AiToolCall(val id: String, val name: String, val argsJson: String)

data class AiToolResult(val callId: String, val name: String, val ok: Boolean, val json: String)

/** [paramsSchema] is one internal JSON-schema string; per-provider converters come in Phase 3. */
data class AiToolSpec(
    val name: String,
    val description: String,
    val paramsSchema: String,
    val tier: AiTier,
)
