// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.soundmaster

import android.media.AudioDeviceInfo
import android.media.AudioTrack
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.NoiseSuppressor
import android.util.Log

data class AudioOutputConfig(
    val pkg: String,
    val outputId: Int,
    var volume: Float = 100f,
)

data class AudioOutputKey(
    val pkg: String,
    val outputId: Int,
)

object AudioOutputMap {
    fun getName(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Headphones"
        AudioDeviceInfo.TYPE_LINE_ANALOG -> "Line Analog"
        AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Line Digital"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "BT Call"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "BT Audio"
        AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio"
        AudioDeviceInfo.TYPE_DOCK, AudioDeviceInfo.TYPE_DOCK_ANALOG -> "Dock"
        AudioDeviceInfo.TYPE_FM, AudioDeviceInfo.TYPE_FM_TUNER -> "FM"
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Mic"
        AudioDeviceInfo.TYPE_TV_TUNER -> "TV"
        AudioDeviceInfo.TYPE_TELEPHONY -> "Telephony"
        AudioDeviceInfo.TYPE_AUX_LINE -> "Aux"
        AudioDeviceInfo.TYPE_IP -> "IP"
        AudioDeviceInfo.TYPE_BUS -> "Bus"
        AudioDeviceInfo.TYPE_HEARING_AID -> "Hearing Aid"
        AudioDeviceInfo.TYPE_REMOTE_SUBMIX -> "Remote Submix"
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE Audio"
        else -> "Output $type"
    }
}

class AudioPlayer(
    streamType: Int,
    sampleRateInHz: Int,
    channelConfig: Int,
    audioFormat: Int,
    bufferSizeInBytes: Int,
    mode: Int,
) : AudioTrack(streamType, sampleRateInHz, channelConfig, audioFormat, bufferSizeInBytes, mode) {

    var volumePercent: Float = 100f
        private set
    private var volumeGain: Float = 1f
    private var stereoGainFactor = arrayOf(1f, 1f)
    var savedBands = arrayOf(50f, 50f, 50f)

    private val equalizer by lazy { Equalizer(0, audioSessionId) }
    private val enhancer by lazy { LoudnessEnhancer(audioSessionId) }
    private val suppress by lazy { NoiseSuppressor.create(audioSessionId) }
    private val echoCancel by lazy { AcousticEchoCanceler.create(audioSessionId) }

    fun setCurrentVolume(percent: Float) {
        volumePercent = percent
        volumeGain = (percent / 100f).coerceAtMost(1f)
        setStereoVolume(volumeGain * stereoGainFactor[0], volumeGain * stereoGainFactor[1])
        runCatching {
            enhancer.enabled = percent > 100f
            if (percent > 100f) enhancer.setTargetGain(((percent.toInt() - 100) * 150))
        }.onFailure { Log.d(TAG, "LoudnessEnhancer unsupported") }
        runCatching { suppress?.enabled = percent > 100f }
        runCatching { echoCancel?.enabled = percent > 100f }
    }

    fun getBalance(): Float =
        (100 - (stereoGainFactor[0] * 100).toInt()) - (100 - (stereoGainFactor[1] * 100))

    fun setBalance(value: Float) {
        stereoGainFactor = arrayOf(
            if (value <= 0f) 1f else 1f - (value / 100f),
            if (value >= 0f) 1f else 1f + (value / 100f),
        )
        setStereoVolume(volumeGain * stereoGainFactor[0], volumeGain * stereoGainFactor[1])
    }

    fun setBand(band: Int, value: Float) {
        savedBands[band] = value
        runCatching {
            equalizer.enabled = savedBands.any { it != 50f }
            val range = equalizer.bandLevelRange
            val modifiedLevel = range[0] + ((range[1] - range[0]) * value / 100f)
            for (i in 0 until equalizer.numberOfBands) {
                val centerFreq = equalizer.getCenterFreq(i.toShort()) / 1000
                if (centerFreq in bandDivision[band]..bandDivision[band + 1]) {
                    equalizer.setBandLevel(i.toShort(), modifiedLevel.toInt().toShort())
                }
            }
        }
    }

    companion object {
        private const val TAG = "AudioPlayer"
        val bandDivision = arrayOf(0, 250, 2000, 20000)
    }
}
