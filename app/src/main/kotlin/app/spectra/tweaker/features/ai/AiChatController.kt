// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface AiChatItem {
    val id: Long
    data class User(override val id: Long, val text: String) : AiChatItem
    data class Assistant(override val id: Long, val text: String) : AiChatItem
    /** [canRetryChatOnly] shows an "Answer without tools" action (model has no tool support). */
    data class Error(
        override val id: Long,
        val text: String,
        val canRetryChatOnly: Boolean = false,
        val kind: AiErrorKind = AiErrorKind.OTHER,
    ) : AiChatItem
    /** A tool call row. [args] and [detail] are short strings shown when the row is expanded. */
    data class Tool(
        override val id: Long,
        val name: String,
        val args: String,
        val status: AiToolStatus,
        val detail: String,
    ) : AiChatItem
}

enum class AiToolStatus { RUNNING, DONE, FAILED }

/** Process-wide chat state so a conversation survives closing the sheet. Mutated on the main thread only. */
object AiChatController {
    val items = mutableStateListOf<AiChatItem>()
    var busy by mutableStateOf(false)
        private set

    /** The call waiting for Allow / Deny, rendered by the sheet as an inline card. */
    var pending by mutableStateOf<AiConfirmRequest?>(null)
        private set
    private var pendingAnswer: CompletableDeferred<Boolean>? = null

    fun resolve(allow: Boolean) {
        pendingAnswer?.complete(allow)
    }

    private val history = mutableListOf<AiMessage>()
    private var nextId = 1L
    private var epoch = 0
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private const val MAX_HISTORY = 60

    private fun id() = nextId++

    private val listener = object : AiAgent.Listener {
        override fun onAssistantText(text: String) {
            items += AiChatItem.Assistant(id(), text)
        }

        override fun onToolStart(call: AiToolCall): Long {
            val handle = id()
            items += AiChatItem.Tool(handle, call.name, call.argsJson.take(300), AiToolStatus.RUNNING, "")
            return handle
        }

        override suspend fun confirm(request: AiConfirmRequest): Boolean {
            val answer = CompletableDeferred<Boolean>()
            pendingAnswer = answer
            pending = request
            try {
                return answer.await()
            } finally {
                pending = null
                pendingAnswer = null
            }
        }

        override fun onToolEnd(handle: Long, ok: Boolean, display: String) {
            val i = items.indexOfFirst { it.id == handle }
            val t = items.getOrNull(i) as? AiChatItem.Tool ?: return
            items[i] = t.copy(status = if (ok) AiToolStatus.DONE else AiToolStatus.FAILED, detail = display)
        }
    }

    private var lastUserText: String? = null

    /** Re-asks the last message with tools turned off, for models that cannot call tools. */
    fun retryChatOnly(context: Context) {
        val t = lastUserText ?: return
        items.removeAll { it is AiChatItem.Error }
        send(context, t, useTools = false, echo = false)
    }

    fun send(context: Context, text: String, useTools: Boolean = true, echo: Boolean = true) {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        lastUserText = t
        val app = context.applicationContext
        val start = history.size
        val ep = epoch
        if (echo) items += AiChatItem.User(id(), t)
        history += AiMessage(AiRole.USER, listOf(AiPart.Text(t)))
        busy = true
        job = scope.launch {
            try {
                runTurn(app, useTools)
            } catch (e: CancellationException) {
                abort(ep, start, null)
                throw e
            } catch (e: AiException) {
                abort(ep, start, e.message ?: "Something went wrong.", chatOnly = useTools && e.kind == AiErrorKind.NO_TOOLS, kind = e.kind)
            } catch (e: Exception) {
                abort(ep, start, "Something went wrong.")
            } finally {
                if (ep == epoch) busy = false
            }
        }
    }

    /** Drops this turn's partial messages (so history never holds a dangling tool call) and closes running rows. */
    private fun abort(ep: Int, start: Int, error: String?, chatOnly: Boolean = false, kind: AiErrorKind = AiErrorKind.OTHER) {
        if (ep != epoch) return
        // Keep the user message and any completed tool calls/results; only drop a dangling unfinished assistant tool call.
        if (history.size > start && history.last().role == AiRole.ASSISTANT && history.last().parts.any { it is AiPart.ToolCall }) {
            history.removeAt(history.lastIndex)
        }
        for (i in items.indices) {
            val row = items[i]
            if (row is AiChatItem.Tool && row.status == AiToolStatus.RUNNING) {
                items[i] = row.copy(status = AiToolStatus.FAILED, detail = "Cancelled")
            }
        }
        if (error != null) items += AiChatItem.Error(id(), error, chatOnly, kind)
    }

    fun stop() {
        job?.cancel()
    }

    fun clear() {
        epoch++
        job?.cancel()
        items.clear()
        history.clear()
        lastUserText = null
        busy = false
    }

    private suspend fun runTurn(app: Context, useTools: Boolean) {
        if (!AppPreferences.get(AppPreferences.AI_CLOUD_CONSENT, false).first()) {
            throw AiException(AiErrorKind.OTHER, "Confirm that you agree to send chats to your AI provider first.")
        }
        val cfg = AiConfigLoader.load(app)
        val caps = AiCapabilities(
            fullShell = AppPreferences.get(AppPreferences.AI_FULL_SHELL, false).first(),
            shareScreen = AppPreferences.get(AppPreferences.AI_SHARE_SCREEN, false).first(),
            vision = cfg.supportsVision,
        )
        val agent = AiAgent(cfg.createClient(), app, listener)
        val finalText = agent.run(AiSystemPrompt.build(withTools = useTools, caps = caps), history, caps, useTools)
        trimHistory()
        finalText?.let { items += AiChatItem.Assistant(id(), it) }
    }

    private fun estimateChars(msg: AiMessage): Int = msg.parts.sumOf { p ->
        when (p) {
            is AiPart.Text -> p.text.length
            is AiPart.ToolCall -> p.call.argsJson.length
            is AiPart.ToolResult -> p.result.json.length
            is AiPart.Raw -> p.json.length
            is AiPart.Image -> 1000
        }
    }

    private fun trimHistory() {
        while (history.size > MAX_HISTORY) history.removeAt(0)
        // Approximate 4 chars/token budget (~24k tokens = ~96k chars).
        var chars = history.sumOf { estimateChars(it) }
        while (chars > 96_000 && history.size > 2) {
            chars -= estimateChars(history.removeAt(0))
        }
        while (history.isNotEmpty() && history.first().role != AiRole.USER) history.removeAt(0)
    }
}
