// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import android.content.Context

/**
 * The tool loop for one user message: ask the model, run its tool calls, feed results back, repeat.
 * Phase 4 only runs T0 (read-only) tools; anything else is refused until the Trust Session lands.
 */
class AiAgent(
    private val client: AiClient,
    private val context: Context,
    private val listener: Listener,
) {
    interface Listener {
        fun onAssistantText(text: String)
        fun onToolStart(call: AiToolCall): Long
        fun onToolEnd(handle: Long, ok: Boolean, display: String)
    }

    companion object {
        const val MAX_STEPS = 12
        const val MAX_CALLS_PER_STEP = 6
        const val STEP_LIMIT_TEXT = "I stopped after 12 tool steps. Ask me to continue if you want more."
        private const val DISPLAY_MAX = 1_500
    }

    /** Appends every message of this turn to [history] and returns the final text. */
    suspend fun run(system: String, history: MutableList<AiMessage>): String? {
        val specs = AiTools.specs()
        repeat(MAX_STEPS) {
            val reply = client.complete(system, history, specs)
            val parts = buildList<AiPart> {
                reply.rawParts?.let { add(AiPart.Raw(it)) }
                reply.text?.let { add(AiPart.Text(it)) }
                reply.toolCalls.forEach { add(AiPart.ToolCall(it)) }
            }
            history += AiMessage(AiRole.ASSISTANT, parts)
            if (reply.toolCalls.isEmpty()) return reply.text
            reply.text?.let { listener.onAssistantText(it) }

            val results = reply.toolCalls.mapIndexed { i, call ->
                val handle = listener.onToolStart(call)
                val exec = when {
                    i >= MAX_CALLS_PER_STEP -> AiTools.failure(call, "Too many tool calls in one step. Call fewer tools at once.")
                    AiTools.find(call.name)?.spec?.tier != AiTier.T0_READ ->
                        AiTools.failure(call, "This tool is not available.")
                    else -> AiTools.execute(context, call)
                }
                AiActionLog.log(
                    AiLogEntry(
                        time = System.currentTimeMillis(),
                        tool = call.name,
                        args = AiActionLog.summarize(call.argsJson),
                        tier = AiTier.T0_READ.name,
                        mode = "auto",
                        result = AiActionLog.summarize(exec.raw),
                    ),
                )
                listener.onToolEnd(handle, exec.result.ok, exec.raw.take(DISPLAY_MAX))
                AiPart.ToolResult(exec.result)
            }
            history += AiMessage(AiRole.TOOL, results)
        }
        history += AiMessage(AiRole.ASSISTANT, listOf(AiPart.Text(STEP_LIMIT_TEXT)))
        return STEP_LIMIT_TEXT
    }
}
