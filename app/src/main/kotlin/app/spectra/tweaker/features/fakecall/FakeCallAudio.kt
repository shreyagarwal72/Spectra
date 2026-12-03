// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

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

    fun startVoice(uriString: String) {
        stopVoice()
        if (uriString.isBlank()) return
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

    fun pauseVoice() { runCatching { voicePlayer?.takeIf { it.isPlaying }?.pause() } }
    fun resumeVoice() { runCatching { voicePlayer?.start() } }

    private fun stopVoice() {
        voicePlayer?.let { runCatching { it.stop() }; runCatching { it.release() } }
        voicePlayer = null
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
