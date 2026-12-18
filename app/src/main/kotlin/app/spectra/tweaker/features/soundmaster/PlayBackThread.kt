// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.soundmaster

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt

class PlayBackThread(
    private val context: Context,
    val pkg: String,
    private val mediaProjection: MediaProjection,
) : Thread("SoundMaster:$pkg") {

    @Volatile
    var playback = true
    private val encoding = AudioFormat.ENCODING_PCM_16BIT
    private val channelMask = AudioFormat.CHANNEL_IN_STEREO
    private val sampleRate = 48000
    private val bufSize = AudioRecord.getMinBufferSize(sampleRate, channelMask, encoding)
        .coerceAtLeast(4096)
    private val dataBuffer = ByteArray(bufSize)

    private var mCapture: AudioRecord? = null
    val mPlayers = ConcurrentHashMap<Int, AudioPlayer>()

    override fun start() {
        if (app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(pkg)) {
            ShizukuProcessHelper.runCommand("appops set ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(pkg)} PLAY_AUDIO deny")
        }
        super.start()
    }

    override fun run() {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            interrupt()
            return
        }
        try {
            val uid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0)).uid
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(pkg, 0).uid
            }
            val config = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_ALARM)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .addMatchingUid(uid)
                .build()

            val audioFormat = AudioFormat.Builder()
                .setEncoding(encoding)
                .setSampleRate(sampleRate)
                .setChannelMask(channelMask)
                .build()

            val capture = AudioRecord.Builder()
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(bufSize)
                .setAudioPlaybackCaptureConfig(config)
                .build()
            mCapture = capture
            capture.startRecording()

            while (playback) {
                val read = capture.read(dataBuffer, 0, bufSize)
                if (read > 0) {
                    mPlayers.values.forEach { player ->
                        runCatching { player.write(dataBuffer, 0, read) }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "PlayBackThread error for $pkg: ${e.message}")
        }
    }

    fun hasOutput(deviceId: Int): Boolean = mPlayers.containsKey(deviceId)

    fun createOutput(
        device: AudioDeviceInfo? = null,
        outputKey: Int = device?.id ?: -1,
        startVolume: Float = 100f,
        bal: Float? = null,
        bands: Array<Float> = emptyArray(),
    ) {
        val player = AudioPlayer(
            AudioManager.STREAM_MUSIC,
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            encoding,
            bufSize,
            AudioTrack.MODE_STREAM,
        )
        player.setCurrentVolume(startVolume)
        player.preferredDevice = device
        player.play()
        bal?.let { player.setBalance(it) }
        bands.forEachIndexed { index, fl -> player.setBand(index, fl) }
        mPlayers[outputKey] = player
    }

    fun deleteOutput(outputKey: Int, interruptIfEmpty: Boolean = true): AudioPlayer? {
        val player = mPlayers.remove(outputKey)
        runCatching { player?.stop(); player?.release() }
        if (mPlayers.isEmpty() && interruptIfEmpty) interrupt()
        return player
    }

    fun setVolume(outputId: Int, vol: Float) {
        mPlayers[outputId]?.setCurrentVolume(vol)
    }

    fun getVolume(outputId: Int): Float = mPlayers[outputId]?.volumePercent ?: 100f

    fun setBalance(outputId: Int, bal: Float) {
        mPlayers[outputId]?.setBalance(bal)
    }

    fun getBalance(outputId: Int): Float = mPlayers[outputId]?.getBalance() ?: 0f

    fun setBand(outputId: Int, band: Int, value: Float) {
        mPlayers[outputId]?.setBand(band, value)
    }

    fun getBand(outputId: Int, band: Int): Float = mPlayers[outputId]?.savedBands?.getOrNull(band) ?: 50f

    fun calculateRMS(): Float {
        val shortBuffer = ShortArray(dataBuffer.size / 2)
        ByteBuffer.wrap(dataBuffer).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shortBuffer)
        var sum = 0.0
        for (sample in shortBuffer) sum += (sample * sample).toDouble()
        return if (shortBuffer.isEmpty()) 0f else sqrt(sum / shortBuffer.size).toFloat()
    }

    override fun interrupt() {
        playback = false
        if (app.spectra.tweaker.shizuku.ShellInputValidator.isValidPackageName(pkg)) {
            Thread { ShizukuProcessHelper.runCommand("appops set ${app.spectra.tweaker.shizuku.ShellInputValidator.quote(pkg)} PLAY_AUDIO allow") }.start()
        }
        runCatching { mCapture?.stop(); mCapture?.release() }
        mPlayers.values.forEach { runCatching { it.stop(); it.release() } }
        mPlayers.clear()
        super.interrupt()
    }

    companion object {
        private const val TAG = "PlayBackThread"
    }
}
