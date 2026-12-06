// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.CancellationException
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
    data class Error(override val id: Long, val text: String) : AiChatItem
}

/** Process-wide chat state so a conversation survives closing the sheet. Mutated on the main thread only. */
object AiChatController {
    val items = mutableStateListOf<AiChatItem>()
    var busy by mutableStateOf(false)
        private set

    private val history = mutableListOf<AiMessage>()
    private var nextId = 1L
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private const val MAX_HISTORY = 60

    private fun id() = nextId++

    fun send(context: Context, text: String) {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        val app = context.applicationContext
        items += AiChatItem.User(id(), t)
        history += AiMessage(AiRole.USER, listOf(AiPart.Text(t)))
        busy = true
        job = scope.launch {
            try {
                runTurn(app)
            } catch (e: CancellationException) {
                if (history.lastOrNull()?.role == AiRole.USER) history.removeAt(history.lastIndex)
                throw e
            } catch (e: AiException) {
                items += AiChatItem.Error(id(), e.message ?: "Something went wrong.")
            } catch (e: Exception) {
                items += AiChatItem.Error(id(), "Something went wrong.")
            } finally {
                busy = false
            }
        }
    }

    fun stop() {
        job?.cancel()
    }

    fun clear() {
        job?.cancel()
        items.clear()
        history.clear()
    }

    private suspend fun runTurn(app: Context) {
        if (!AppPreferences.get(AppPreferences.AI_CLOUD_CONSENT, false).first()) {
            throw AiException(AiErrorKind.OTHER, "Confirm that you agree to send chats to your AI provider first.")
        }
        val cfg = AiConfigLoader.load(app)
        val reply = cfg.createClient().complete(AiSystemPrompt.build(withTools = false), history, emptyList())
        val parts = buildList<AiPart> {
            if (reply.rawParts != null) add(AiPart.Raw(reply.rawParts))
            reply.text?.let { add(AiPart.Text(it)) }
        }
        history += AiMessage(AiRole.ASSISTANT, parts)
        trimHistory()
        reply.text?.let { items += AiChatItem.Assistant(id(), it) }
    }

    private fun trimHistory() {
        while (history.size > MAX_HISTORY) history.removeAt(0)
        while (history.isNotEmpty() && history.first().role != AiRole.USER) history.removeAt(0)
    }
}
