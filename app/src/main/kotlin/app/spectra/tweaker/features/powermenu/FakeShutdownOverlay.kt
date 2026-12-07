// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.content.Context
import android.content.Intent
import android.media.AudioManager

/**
 * Fake Shutdown: shows a "Powering off" animation, then a black, dimmed, silent screen while every
 * anti-theft guard keeps running. Hosted by [FakeShutdownActivity] (not an overlay window) so it can
 * sit above the lock screen, which an overlay cannot, and needs no "draw over other apps" permission.
 */
object FakeShutdownOverlay {

    private const val PREFS = "spectra_fake_shutdown"
    private const val KEY_VOLUMES = "saved_volumes"
    private val STREAMS = listOf(AudioManager.STREAM_RING, AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_MUSIC)

    @Volatile
    var active = false
        internal set

    /** True while the unlock prompt is up; its system window must not be mistaken for an escape. */
    @Volatile
    var authInFlight = false
        internal set

    fun isShowing(): Boolean = active

    fun show(context: Context): Boolean {
        if (!active) context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("black", false).apply()
        context.applicationContext.startActivity(intent(context))
        return true
    }

    /** Bring the screen back to the front (accessibility service calls this if something covers it). */
    fun bringToFront(context: Context) {
        if (active && !authInFlight) runCatching { context.applicationContext.startActivity(intent(context)) }
    }

    fun dismiss(context: Context) {
        FakeShutdownActivity.finishActive()
        restoreAudio(context.applicationContext)
        active = false
    }

    private fun intent(context: Context) = Intent(context.applicationContext, FakeShutdownActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)

    // Volumes are persisted: if the process dies while shut down they would otherwise stay at 0 forever.
    internal fun muteAudio(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_VOLUMES)) {
            prefs.edit().putString(KEY_VOLUMES, STREAMS.joinToString(",") { "$it:${am.getStreamVolume(it)}" }).apply()
        }
        STREAMS.forEach { runCatching { am.setStreamVolume(it, 0, 0) } }
    }

    internal fun restoreAudio(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_VOLUMES, null) ?: return
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null) {
            saved.split(",").forEach { pair ->
                val (stream, vol) = pair.split(":").map { it.toInt() }
                runCatching { am.setStreamVolume(stream, vol, 0) }
            }
        }
        prefs.edit().remove(KEY_VOLUMES).apply()
    }
}
