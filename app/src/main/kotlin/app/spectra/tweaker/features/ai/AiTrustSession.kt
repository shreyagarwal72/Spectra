// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Pure session rules with an injectable clock. Memory only; nothing here is ever persisted. */
class AiTrustLogic(private val now: () -> Long = { android.os.SystemClock.elapsedRealtime() }) {
    var endsAt = 0L
        private set
    private var failures = 0
    private var backgroundAt = 0L

    fun start(minutes: Int) {
        endsAt = now() + minutes.coerceIn(1, 60) * 60_000L
        failures = 0
        backgroundAt = 0L
    }

    fun end() {
        endsAt = 0L
        failures = 0
        backgroundAt = 0L
    }

    fun isActive(): Boolean = endsAt != 0L && now() < endsAt

    fun remainingMs(): Long = if (isActive()) endsAt - now() else 0L

    /** Returns true when this result ended the session (3 failures in a row). */
    fun recordResult(ok: Boolean): Boolean {
        if (!isActive()) return false
        if (ok) { failures = 0; return false }
        failures++
        if (failures >= MAX_FAILURES) { end(); return true }
        return false
    }

    fun onBackground() { if (isActive()) backgroundAt = now() }

    /** Returns true when the user was away longer than [AWAY_LIMIT_MS] and the session ended. */
    fun onForeground(): Boolean {
        val since = backgroundAt
        backgroundAt = 0L
        if (since != 0L && isActive() && now() - since > AWAY_LIMIT_MS) { end(); return true }
        return false
    }

    companion object {
        const val MAX_FAILURES = 3
        const val AWAY_LIMIT_MS = 2 * 60_000L
    }
}

/** Process-wide Trust Session. Starts only from an explicit tap; dies with the process. */
object AiTrustSession {
    private val logic = AiTrustLogic()

    /** Observable expiry time for the header chip (0 = no session). */
    var endsAt by mutableLongStateOf(0L)
        private set
    var endReason by mutableStateOf<String?>(null)
        private set

    fun start(minutes: Int) {
        logic.start(minutes)
        endsAt = logic.endsAt
        endReason = null
    }

    fun end(reason: String) {
        if (endsAt != 0L) endReason = reason
        logic.end()
        endsAt = 0L
    }

    /** True while the session is running. Ends it when the timer ran out. */
    fun isActive(): Boolean {
        val a = logic.isActive()
        if (!a && endsAt != 0L) end("Session expired")
        return a
    }

    fun remainingMs(): Long = logic.remainingMs()

    fun recordResult(ok: Boolean) {
        if (logic.recordResult(ok)) end("Ended after 3 failed tool calls")
    }

    fun onBackground() = logic.onBackground()

    fun onForeground() {
        if (logic.onForeground()) end("Ended while the app was in the background")
    }
}
