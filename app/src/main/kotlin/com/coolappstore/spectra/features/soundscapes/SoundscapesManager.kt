// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.features.soundscapes

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class SoundscapeMode(val label: String, val subtitle: String) {
    BROWN_NOISE("Brown Noise", "Deep warm rumble for deep focus"),
    PINK_NOISE("Pink Noise", "Balanced natural rain-like masking"),
    WHITE_NOISE("White Noise", "Crisp full-spectrum sound masking"),
    GAMMA_40HZ("40 Hz Gamma", "Binaural 200/240 Hz alertness"),
    ALPHA_10HZ("10 Hz Alpha", "Binaural 180/190 Hz calm flow"),
    THETA_4HZ("4 Hz Theta", "Binaural 140/144 Hz deep rest"),
}

object SoundscapesManager {
    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var playJob: Job? = null
    private var timerJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentMode = MutableStateFlow(SoundscapeMode.BROWN_NOISE)
    val currentMode: StateFlow<SoundscapeMode> = _currentMode.asStateFlow()

    private val _volume = MutableStateFlow(0.55f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _timerMinutes = MutableStateFlow(0)
    val timerMinutes: StateFlow<Int> = _timerMinutes.asStateFlow()

    fun setVolume(value: Float) {
        _volume.value = value.coerceIn(0f, 1f)
    }

    fun setTimerMinutes(minutes: Int) {
        _timerMinutes.value = minutes
        timerJob?.cancel()
        if (minutes > 0 && _isPlaying.value) {
            timerJob = scope.launch {
                delay(minutes * 60_000L)
                stop()
            }
        }
    }

    fun start(mode: SoundscapeMode = _currentMode.value) {
        _currentMode.value = mode
        playJob?.cancel()
        _isPlaying.value = true

        if (_timerMinutes.value > 0) {
            setTimerMinutes(_timerMinutes.value)
        }

        playJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)
            val frameSamples = minBuf / 2
            val pcm = ShortArray(frameSamples)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            var brownL = 0.0
            var brownR = 0.0
            var b0 = 0.0; var b1 = 0.0; var b2 = 0.0
            var phaseL = 0.0
            var phaseR = 0.0

            try {
                track.play()
                while (isActive && _isPlaying.value) {
                    val activeMode = _currentMode.value
                    val vol = _volume.value.toDouble() * 0.45

                    var i = 0
                    while (i < frameSamples) {
                        val lSample: Double
                        val rSample: Double

                        when (activeMode) {
                            SoundscapeMode.WHITE_NOISE -> {
                                lSample = Random.nextDouble(-1.0, 1.0) * 0.6
                                rSample = Random.nextDouble(-1.0, 1.0) * 0.6
                            }
                            SoundscapeMode.PINK_NOISE -> {
                                val w = Random.nextDouble(-1.0, 1.0)
                                b0 = 0.99765 * b0 + w * 0.0990460
                                b1 = 0.96300 * b1 + w * 0.2965164
                                b2 = 0.57000 * b2 + w * 1.0526913
                                val p = (b0 + b1 + b2 + w * 0.1848) * 0.18
                                lSample = p
                                rSample = p
                            }
                            SoundscapeMode.BROWN_NOISE -> {
                                val wL = Random.nextDouble(-1.0, 1.0)
                                val wR = Random.nextDouble(-1.0, 1.0)
                                brownL = (brownL + 0.02 * wL) / 1.02
                                brownR = (brownR + 0.02 * wR) / 1.02
                                lSample = (brownL * 3.5).coerceIn(-1.0, 1.0)
                                rSample = (brownR * 3.5).coerceIn(-1.0, 1.0)
                            }
                            SoundscapeMode.GAMMA_40HZ -> {
                                phaseL += 2.0 * PI * 200.0 / SAMPLE_RATE
                                phaseR += 2.0 * PI * 240.0 / SAMPLE_RATE
                                if (phaseL > 2.0 * PI) phaseL -= 2.0 * PI
                                if (phaseR > 2.0 * PI) phaseR -= 2.0 * PI
                                lSample = sin(phaseL) * 0.7
                                rSample = sin(phaseR) * 0.7
                            }
                            SoundscapeMode.ALPHA_10HZ -> {
                                phaseL += 2.0 * PI * 180.0 / SAMPLE_RATE
                                phaseR += 2.0 * PI * 190.0 / SAMPLE_RATE
                                if (phaseL > 2.0 * PI) phaseL -= 2.0 * PI
                                if (phaseR > 2.0 * PI) phaseR -= 2.0 * PI
                                lSample = sin(phaseL) * 0.7
                                rSample = sin(phaseR) * 0.7
                            }
                            SoundscapeMode.THETA_4HZ -> {
                                phaseL += 2.0 * PI * 140.0 / SAMPLE_RATE
                                phaseR += 2.0 * PI * 144.0 / SAMPLE_RATE
                                if (phaseL > 2.0 * PI) phaseL -= 2.0 * PI
                                if (phaseR > 2.0 * PI) phaseR -= 2.0 * PI
                                lSample = sin(phaseL) * 0.7
                                rSample = sin(phaseR) * 0.7
                            }
                        }

                        pcm[i] = (lSample * vol * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        if (i + 1 < frameSamples) {
                            pcm[i + 1] = (rSample * vol * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }
                        i += 2
                    }
                    track.write(pcm, 0, frameSamples)
                }
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    fun stop() {
        _isPlaying.value = false
        playJob?.cancel()
        playJob = null
        timerJob?.cancel()
        timerJob = null
    }
}
