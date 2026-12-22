// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import app.spectra.tweaker.utils.SpectraSounds
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class CallPhase { RINGING, ACTIVE, ENDED }

enum class EndReason { NONE, LOCAL, DECLINED, MISSED }

data class FakeCallState(
    val config: FakeCallConfig,
    val engine: CallEngine,
    val phase: CallPhase = CallPhase.RINGING,
    val elapsedSec: Int = 0,
    val muted: Boolean = false,
    val speaker: Boolean = false,
    val bluetooth: Boolean = false,
    val bluetoothAvailable: Boolean = false,
    val onHold: Boolean = false,
    val recording: Boolean = false,
    val echoEnabled: Boolean = config.echoVoice,
    val silenced: Boolean = false,
    val endReason: EndReason = EndReason.NONE,
)

/**
 * Single source of truth for the current fake call. The call screen, the foreground service and
 * the Telecom [FakeConnection] all read and drive the call through this object, so the three can
 * never disagree about what state the call is in.
 */
object FakeCallController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<FakeCallState?>(null)
    val state: StateFlow<FakeCallState?> = _state.asStateFlow()

    private var appContext: Context? = null
    private var audio: FakeCallAudio? = null
    private var connection: FakeConnection? = null
    private var tickJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private var autoEndJob: Job? = null
    private var clearJob: Job? = null
    private var answeredAt = 0L

    private fun mutate(f: (FakeCallState) -> FakeCallState) {
        _state.update { s -> if (s == null) null else f(s) }
    }

    // Lifecycle

    /** Starts a new ringing call. [conn] is non-null for the Telecom engine. */
    fun begin(ctx: Context, config: FakeCallConfig, conn: FakeConnection?) {
        val app = ctx.applicationContext
        appContext = app
        teardown()
        connection = conn
        audio = FakeCallAudio(app, telecomManaged = conn != null).also { if (config.engine != CallEngine.DIALER) it.startRinging(config) }
        _state.value = FakeCallState(
            config = config,
            engine = if (conn != null) config.engine else CallEngine.STANDALONE,
        )
        ringTimeoutJob = scope.launch {
            delay(config.ringTimeoutSeconds.coerceAtLeast(5) * 1000L)
            if (_state.value?.phase == CallPhase.RINGING) end(EndReason.MISSED)
        }
    }

    fun answer() {
        val s = _state.value ?: return
        if (s.phase != CallPhase.RINGING) return
        ringTimeoutJob?.cancel()
        audio?.stopRinging()
        audio?.enterCallMode()
        audio?.startVoice(s.config.voiceUri, s.config.voiceText)
        if (s.config.echoVoice) audio?.startEcho()
        connection?.setActive()
        answeredAt = SystemClock.elapsedRealtime()
        mutate { it.copy(phase = CallPhase.ACTIVE, elapsedSec = 0, silenced = false) }
        tickJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val elapsed = ((SystemClock.elapsedRealtime() - answeredAt) / 1000L).toInt()
                mutate { if (it.phase == CallPhase.ACTIVE) it.copy(elapsedSec = elapsed) else it }
            }
        }
        if (s.config.autoEndSeconds > 0) {
            autoEndJob = scope.launch {
                delay(s.config.autoEndSeconds * 1000L)
                end(EndReason.LOCAL)
            }
        }
    }

    fun decline() = end(EndReason.DECLINED)

    fun end(reason: EndReason) {
        val s = _state.value ?: return
        if (s.phase == CallPhase.ENDED) return
        val wasActive = s.phase == CallPhase.ACTIVE
        cancelJobs()
        audio?.release()
        audio = null
        connection?.finish(reason)
        connection = null
        mutate { it.copy(phase = CallPhase.ENDED, endReason = reason) }
        if (reason == EndReason.MISSED && s.engine != CallEngine.DIALER) {
            appContext?.let { FakeCallNotifications.showMissed(it, s.config) }
        }
        clearJob = scope.launch {
            delay(if (wasActive) 1500L else 300L)
            _state.value = null
        }
    }

    private fun teardown() {
        cancelJobs()
        clearJob?.cancel()
        audio?.release()
        audio = null
        connection?.finish(EndReason.LOCAL)
        connection = null
        _state.value = null
    }

    private fun cancelJobs() {
        tickJob?.cancel(); ringTimeoutJob?.cancel(); autoEndJob?.cancel()
        tickJob = null; ringTimeoutJob = null; autoEndJob = null
    }

    // Ringing actions

    fun silence() {
        if (_state.value?.phase != CallPhase.RINGING) return
        audio?.stopRinging()
        mutate { it.copy(silenced = true) }
    }

    fun reply(text: String) {
        val name = _state.value?.config?.displayName ?: return
        toast("Message sent to $name")
        end(EndReason.DECLINED)
    }

    fun remind(minutes: Int) {
        val s = _state.value ?: return
        val app = appContext ?: return
        FakeCallLauncher.schedule(app, s.config, minutes * 60_000L)
        toast("Reminder set for $minutes min")
        end(EndReason.DECLINED)
    }

    // In-call actions

    fun toggleMute() {
        val s = _state.value ?: return
        val muted = !s.muted
        audio?.setEchoMuted(muted || s.onHold)
        mutate { it.copy(muted = muted) }
    }

    fun toggleEcho() {
        val s = _state.value ?: return
        if (s.phase != CallPhase.ACTIVE) return
        val next = !s.echoEnabled
        if (next) {
            val app = appContext
            if (app != null && ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                toast("Allow Microphone permission in Fake Call settings for voice echo")
                return
            }
            audio?.setEchoMuted(s.muted || s.onHold)
            audio?.startEcho()
        } else {
            audio?.stopEcho()
        }
        mutate { it.copy(echoEnabled = next) }
    }

    fun toggleRecord() = mutate { it.copy(recording = !it.recording) }

    fun cycleRoute() {
        val s = _state.value ?: return
        val c = connection
        if (c != null) {
            c.cycleAudioRoute()
        } else {
            val on = !s.speaker
            audio?.setSpeaker(on)
            mutate { it.copy(speaker = on) }
        }
    }

    fun toggleHold() {
        val s = _state.value ?: return
        if (s.phase != CallPhase.ACTIVE) return
        val hold = !s.onHold
        if (hold) { connection?.setOnHold(); audio?.pauseVoice() } else { connection?.setActive(); audio?.resumeVoice() }
        audio?.setEchoMuted(hold || s.muted)
        mutate { it.copy(onHold = hold) }
    }

    fun dtmf(c: Char) { audio?.dtmf(c) }

    fun dialedNumber(number: String) {
        toast(if (number.isBlank()) "Enter a number first" else "Calling $number…")
    }

    // Callbacks from the Telecom connection

    fun answerFrom(conn: FakeConnection) { if (connection === conn) answer() }
    fun declineFrom(conn: FakeConnection) { if (connection === conn) end(EndReason.DECLINED) else conn.finish(EndReason.DECLINED) }
    fun disconnectFrom(conn: FakeConnection) { if (connection === conn) end(EndReason.LOCAL) else conn.finish(EndReason.LOCAL) }
    fun silenceFrom(conn: FakeConnection) { if (connection === conn) silence() }

    fun onSystemHold(conn: FakeConnection, hold: Boolean) {
        if (connection !== conn) return
        if (hold) audio?.pauseVoice() else audio?.resumeVoice()
        audio?.setEchoMuted(hold || (_state.value?.muted == true))
        mutate { it.copy(onHold = hold) }
    }

    fun onRouteChanged(conn: FakeConnection, speaker: Boolean, bluetooth: Boolean, bluetoothAvailable: Boolean) {
        if (connection !== conn) return
        mutate { it.copy(speaker = speaker, bluetooth = bluetooth, bluetoothAvailable = bluetoothAvailable) }
    }

    private fun toast(msg: String) {
        appContext?.let { SpectraSounds.toastText(it, msg, Toast.LENGTH_SHORT).show() }
    }
}
