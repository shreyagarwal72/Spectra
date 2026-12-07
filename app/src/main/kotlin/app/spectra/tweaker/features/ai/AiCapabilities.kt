// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

/**
 * What the assistant may use in one turn. Read once per user message from the two Access toggles and the
 * provider. Tools that are not allowed are never sent to the model and are rejected if it calls them anyway.
 */
data class AiCapabilities(
    val fullShell: Boolean = false,
    val shareScreen: Boolean = false,
    val vision: Boolean = false,
) {
    fun allows(tool: String): Boolean = when (tool) {
        TOOL_RUN_SHELL -> fullShell
        TOOL_SCREEN_DUMP, TOOL_INPUT -> shareScreen
        TOOL_SCREENSHOT -> shareScreen && vision
        else -> true
    }

    companion object {
        const val TOOL_RUN_SHELL = "run_shell"
        const val TOOL_SCREEN_DUMP = "screen_dump"
        const val TOOL_INPUT = "input"
        const val TOOL_SCREENSHOT = "screenshot"
    }
}

/** Keeps screenshots out of long-term chat history: they are large and only useful for the step that asked. */
object AiHistory {
    const val IMAGE_REMOVED = "[earlier screenshot removed]"

    fun stripImages(history: MutableList<AiMessage>) {
        for (i in history.indices) {
            val m = history[i]
            if (m.parts.any { it is AiPart.Image }) {
                history[i] = m.copy(parts = m.parts.map { if (it is AiPart.Image) AiPart.Text(IMAGE_REMOVED) else it })
            }
        }
    }
}
