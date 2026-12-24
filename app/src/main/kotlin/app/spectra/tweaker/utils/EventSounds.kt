// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.utils

import android.content.Context
import android.media.*
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.datastore.preferences.core.*
import app.spectra.tweaker.R
import app.spectra.tweaker.data.AppPreferences
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

val SOUND_PACKS = listOf("Aurora", "Glass", "Retro")

enum class EventSound(val id: String, val title: String, val hint: String, key: String, val res: List<Int>) {
    TAP("tap", "Tap", "On buttons and clickable items", "tap_sound", listOf(R.raw.evt_aurora_tap, R.raw.evt_glass_tap, R.raw.evt_retro_tap)),
    LOCK("lock", "Screen lock", "When the screen turns off", "lock_sound", listOf(R.raw.evt_aurora_lock, R.raw.evt_glass_lock, R.raw.evt_retro_lock)),
    UNLOCK("unlock", "Unlock", "After the device is unlocked", "unlock_sound", listOf(R.raw.evt_aurora_unlock, R.raw.evt_glass_unlock, R.raw.evt_retro_unlock)),
    CHARGE("charge", "Charger connected", "When power is plugged in", "charging_sound", listOf(R.raw.evt_aurora_charge, R.raw.evt_glass_charge, R.raw.evt_retro_charge)),
    UNPLUG("unplug", "Charger removed", "When power is unplugged", "unplug_sound", listOf(R.raw.evt_aurora_unplug, R.raw.evt_glass_unplug, R.raw.evt_retro_unplug)),
    LOW("low", "Low battery", "When Android reports low battery", "low_battery_sound", listOf(R.raw.evt_aurora_low, R.raw.evt_glass_low, R.raw.evt_retro_low));

    val enabled = booleanPreferencesKey("${key}_enabled")
    /** Absolute path of the imported copy. Blank means use the built-in pack. */
    val file = stringPreferencesKey("${key}_uri")
    val pack = intPreferencesKey("${key}_pack")
    val volume = floatPreferencesKey("${key}_volume")
}

object EventSounds {
    val PLAY_IN_SILENT = booleanPreferencesKey("event_sounds_in_silent")
    private const val MAX_BYTES = 5 * 1024 * 1024
    private var current: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())

    /** Copies the picked audio into app storage, so it survives reboots and source deletion. */
    suspend fun import(ctx: Context, event: EventSound, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val dir = File(ctx.filesDir, "event_sounds").apply { mkdirs() }
        val tmp = File(dir, "${event.id}.tmp")
        val ok = runCatching {
            ctx.contentResolver.openInputStream(uri)!!.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_BYTES)
                        out.write(buf, 0, n)
                    }
                }
            }
            MediaMetadataRetriever().run {
                try { setDataSource(tmp.path); require(extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null) }
                finally { release() }
            }
        }.isSuccess
        if (ok) {
            dir.listFiles { f -> f.name.startsWith("${event.id}_") }?.forEach { it.delete() }
            // A new name each time, so observers see a changed value.
            val dest = File(dir, "${event.id}_${System.currentTimeMillis()}")
            if (tmp.renameTo(dest)) AppPreferences.set(event.file, dest.path)
        }
        tmp.delete()
        ok
    }

    /** Plays the event if it is enabled. [preview] ignores the toggle and silent mode. */
    suspend fun play(ctx: Context, event: EventSound, preview: Boolean = false) {
        val app = ctx.applicationContext
        if (!preview) {
            if (!AppPreferences.get(event.enabled, false).first()) return
            val am = app.getSystemService(AudioManager::class.java)
            if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL && !AppPreferences.get(PLAY_IN_SILENT, false).first()) return
        }
        val path = AppPreferences.get(event.file, "").first()
        val pack = AppPreferences.get(event.pack, 0).first().coerceIn(0, SOUND_PACKS.lastIndex)
        val vol = AppPreferences.get(event.volume, 0.8f).first().coerceIn(0f, 1f)
        withContext(Dispatchers.Main) {
            if (event == EventSound.TAP) {
                tap(app, if (path.startsWith("/") && File(path).exists()) path else null, event.res[pack], vol)
                return@withContext
            }
            stop()
            // A missing or broken custom file (including old content:// values) falls back to the pack.
            current = (if (path.startsWith("/")) create(app, Uri.fromFile(File(path)), vol) else null)
                ?: create(app, Uri.parse("android.resource://${app.packageName}/${event.res[pack]}"), vol)
            current?.start()
            main.postDelayed(::stop, 10_000L)
        }
    }

    private var pool: SoundPool? = null
    private var tapKey = ""
    private var tapId = 0
    private var tapReady = false
    private var tapVolume = 1f
    private var tapFallback = 0

    /** Short, preloaded playback so taps don't lag. Main thread only. */
    private fun tap(ctx: Context, path: String?, res: Int, vol: Float) {
        tapVolume = vol
        tapFallback = if (path != null) res else 0
        val sp = pool ?: SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build().also { created ->
            created.setOnLoadCompleteListener { p, id, status ->
                if (id != tapId) return@setOnLoadCompleteListener
                if (status == 0) { tapReady = true; p.play(id, tapVolume, tapVolume, 1, 0, 1f) }
                else if (tapFallback != 0) { tapId = p.load(ctx, tapFallback, 1); tapFallback = 0 }
            }
            pool = created
        }
        val key = path ?: "res:$res"
        if (key != tapKey) {
            if (tapId != 0) sp.unload(tapId)
            tapKey = key
            tapReady = false
            tapId = if (path != null) sp.load(path, 1) else sp.load(ctx, res, 1)
        } else if (tapReady) {
            sp.play(tapId, vol, vol, 1, 0, 1f)
        }
    }

    private fun create(ctx: Context, uri: Uri, vol: Float): MediaPlayer? {
        val mp = MediaPlayer()
        return runCatching {
            mp.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            mp.setDataSource(ctx, uri)
            mp.setVolume(vol, vol)
            mp.prepare()
            mp.setOnCompletionListener { stop() }
            mp
        }.getOrElse { mp.release(); null }
    }

    fun stop() {
        main.removeCallbacksAndMessages(null)
        current?.release()
        current = null
    }
}
