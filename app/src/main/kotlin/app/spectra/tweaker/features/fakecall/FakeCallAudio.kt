// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.media.audiofx.AcousticEchoCanceler
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat

/**
 * Ringing, vibration, DTMF tones and the optional "voice" audio for a fake call.
 *
 * @param telecomManaged true when a self-managed Telecom connection owns the audio mode and
 *   routing; false when Spectra has to set the audio mode and speaker itself.
 */
class FakeCallAudio(
    private val ctx: Context,
    private val telecomManaged: Boolean,
) {
    private val am: AudioManager = ctx.getSystemService(AudioManager::class.java)
    private val vibrator: Vibrator =
        ctx.getSystemService(VibratorManager::class.java).defaultVibrator

    private var ringPlayer: MediaPlayer? = null
    private var voicePlayer: MediaPlayer? = null
    private var tone: ToneGenerator? = null
    private var focus: AudioFocusRequest? = null
    private var inCallMode = false
    @Volatile private var echoRunning = false
    @Volatile private var echoMuted = false
    private var echoThread: Thread? = null

    // Ringing

    fun startRinging(cfg: FakeCallConfig) {
        stopRinging()
        val ringer = am.ringerMode
        val silentType = cfg.ringtoneType == FakeCallRingtone.SILENT
        val vibrateType = cfg.ringtoneType == FakeCallRingtone.VIBRATE_ONLY
        if (silentType || ringer == AudioManager.RINGER_MODE_SILENT) return

        val playSound = !vibrateType && ringer == AudioManager.RINGER_MODE_NORMAL
        val doVibrate = cfg.vibrate || vibrateType

        if (playSound) runCatching {
            val uri = when {
                cfg.ringtoneType == FakeCallRingtone.CUSTOM && cfg.ringtoneUri.isNotBlank() ->
                    Uri.parse(cfg.ringtoneUri)
                else -> RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            }
            ringPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(ctx, uri)
                isLooping = true
                setOnPreparedListener { it.start() }
                prepareAsync()
            }
        }

        if (doVibrate) runCatching {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 700), 0))
        }
    }

    fun stopRinging() {
        ringPlayer?.let { runCatching { it.stop() }; runCatching { it.release() } }
        ringPlayer = null
        runCatching { vibrator.cancel() }
    }

    // In-call

    fun enterCallMode() {
        if (inCallMode) return
        inCallMode = true
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener { }
            .build()
        focus = req
        runCatching { am.requestAudioFocus(req) }
        if (!telecomManaged) runCatching { am.mode = AudioManager.MODE_IN_COMMUNICATION }
    }

    /** Standalone engine only. Telecom calls route through the Connection instead. */
    fun setSpeaker(on: Boolean) {
        if (telecomManaged) return
        runCatching {
            if (on) {
                am.availableCommunicationDevices
                    .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    ?.let { am.setCommunicationDevice(it) }
            } else {
                am.clearCommunicationDevice()
            }
        }
    }

    private var tts: TextToSpeech? = null
    private var script: List<String> = emptyList()

    fun startVoice(uriString: String, text: String = "") {
        stopVoice()
        if (uriString.isBlank()) {
            script = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (script.isNotEmpty()) speak()
            return
        }
        runCatching {
            voicePlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                setDataSource(ctx, Uri.parse(uriString))
                isLooping = true
                setOnPreparedListener { it.start() }
                prepareAsync()
            }
        }
    }

    private fun speak() {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(ctx) { status ->
            val t = engine ?: return@TextToSpeech
            if (status != TextToSpeech.SUCCESS || tts !== t) return@TextToSpeech
            t.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            t.setSpeechRate(0.95f)
            // Pauses leave room to "reply", like a real conversation.
            t.playSilentUtterance(900, TextToSpeech.QUEUE_FLUSH, "lead")
            script.forEachIndexed { i, line ->
                t.speak(line, TextToSpeech.QUEUE_ADD, null, "line$i")
                t.playSilentUtterance(2500, TextToSpeech.QUEUE_ADD, "gap$i")
            }
        }
        tts = engine
    }

    fun pauseVoice() {
        runCatching { voicePlayer?.takeIf { it.isPlaying }?.pause() }
        runCatching { tts?.stop() }
    }

    fun resumeVoice() {
        runCatching { voicePlayer?.start() }
        if (tts != null) { runCatching { tts?.shutdown() }; speak() }
    }

    private fun stopVoice() {
        voicePlayer?.let { runCatching { it.stop() }; runCatching { it.release() } }
        voicePlayer = null
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
    }

    /** Captures mic audio and plays it back after ~450ms into the call stream. */
    fun startEcho() {
        if (echoRunning) return
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        echoRunning = true
        echoThread = Thread({
            val sampleRate = 16000
            val delaySamples = (sampleRate * 0.45f).toInt()
            val minRec = AudioRecord.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(1024)
            val minPlay = AudioTrack.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(1024)

            var record: AudioRecord? = null
            var track: AudioTrack? = null
            var aec: AcousticEchoCanceler? = null
            try {
                record = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRec * 2,
                )
                if (record.state != AudioRecord.STATE_INITIALIZED) return@Thread
                if (AcousticEchoCanceler.isAvailable()) {
                    aec = runCatching {
                        AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true }
                    }.getOrNull()
                }
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minPlay * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (track.state != AudioTrack.STATE_INITIALIZED) return@Thread

                val chunkSamples = 320
                val inBuf = ShortArray(chunkSamples)
                val outBuf = ShortArray(chunkSamples)
                val delayRing = ShortArray(delaySamples)
                var ringIdx = 0

                record.startRecording()
                track.play()
                while (echoRunning && !Thread.currentThread().isInterrupted) {
                    val read = record.read(inBuf, 0, chunkSamples)
                    if (read <= 0) continue
                    val muted = echoMuted
                    for (i in 0 until read) {
                        val delayed = delayRing[ringIdx]
                        delayRing[ringIdx] = if (muted) 0 else (inBuf[i] * 0.85f).toInt().toShort()
                        outBuf[i] = delayed
                        ringIdx++
                        if (ringIdx >= delaySamples) ringIdx = 0
                    }
                    track.write(outBuf, 0, read)
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { aec?.release() }
                runCatching { record?.stop() }
                runCatching { record?.release() }
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }, "FakeCallEcho").apply {
            isDaemon = true
            start()
        }
    }

    fun setEchoMuted(muted: Boolean) {
        echoMuted = muted
    }

    fun stopEcho() {
        echoRunning = false
        echoThread?.interrupt()
        echoThread = null
    }

    fun dtmf(c: Char) {
        val code = when (c) {
            in '0'..'9' -> ToneGenerator.TONE_DTMF_0 + (c - '0')
            '*' -> ToneGenerator.TONE_DTMF_S
            '#' -> ToneGenerator.TONE_DTMF_P
            else -> return
        }
        runCatching {
            val gen = tone ?: ToneGenerator(AudioManager.STREAM_DTMF, 80).also { tone = it }
            gen.startTone(code, 120)
        }
    }

    fun release() {
        stopEcho()
        stopRinging()
        stopVoice()
        runCatching { tone?.release() }
        tone = null
        focus?.let { runCatching { am.abandonAudioFocusRequest(it) } }
        focus = null
        if (inCallMode) {
            runCatching { am.clearCommunicationDevice() }
            if (!telecomManaged) runCatching { am.mode = AudioManager.MODE_NORMAL }
        }
        inCallMode = false
    }
}
