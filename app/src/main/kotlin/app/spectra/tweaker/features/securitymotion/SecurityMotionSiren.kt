// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.securitymotion

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.flow.MutableStateFlow

/** The one motion alarm. Stops on unlock, on disarm or after 30 seconds. Call on the main thread. */
object SecurityMotionSiren {
    val ringing = MutableStateFlow(false)
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var receiverRegistered = false
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = stop()
    }

    fun start(context: Context, customUri: String) {
        stop()
        val app = context.applicationContext
        appContext = app
        val uri = if (customUri.isNotEmpty()) Uri.parse(customUri)
        else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                setDataSource(app, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            SpectraLog.w("SecurityMotionSiren", "Could not play alarm", e)
            player?.release()
            player = null
            // A custom file can lose its read permission: fall back to the default alarm.
            if (customUri.isNotEmpty()) start(app, "")
            return
        }
        ContextCompat.registerReceiver(
            app, unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        receiverRegistered = true
        handler.postDelayed({ stop() }, 30_000L)
        ringing.value = true
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        runCatching { player?.release() }
        player = null
        if (receiverRegistered) runCatching { appContext?.unregisterReceiver(unlockReceiver) }
        receiverRegistered = false
        ringing.value = false
    }
}
