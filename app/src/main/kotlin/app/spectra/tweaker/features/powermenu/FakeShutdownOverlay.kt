// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/**
 * Fake Shutdown controller and state persistence.
 *
 * Shows a power-off animation, then a black, dimmed, silent screen while anti-theft guards keep
 * running. Hosted by [FakeShutdownActivity] so it can sit above the lock screen without requiring
 * SYSTEM_ALERT_WINDOW.
 *
 * State is persisted in SharedPreferences so a low-memory process kill does not lose the fake
 * shutdown state; [SpectraAccessibilityService.onServiceConnected] restores it and [BootReceiver]
 * clears it on real reboot.
 */
object FakeShutdownOverlay {

    private const val PREFS = "spectra_fake_shutdown"
    private const val KEY_ACTIVE = "active"
    private const val KEY_BLACK = "black"
    private const val KEY_TEST_MODE = "test_mode"
    private const val KEY_STARTED_AT = "started_at_ms"
    private const val KEY_MAX_DURATION_MS = "max_duration_ms"
    private const val KEY_VOLUMES = "saved_volumes"
    private const val KEY_RINGER_MODE = "saved_ringer_mode"
    private const val KEY_DND_FILTER = "saved_dnd_filter"

    const val TEST_MODE_DURATION_MS = 3 * 60_000L
    const val EXTRA_TEST_MODE = "extra_test_mode"
    const val EXTRA_STYLE = "extra_style"
    const val EXTRA_CHARGING_UI = "extra_charging_ui"

    private val STREAMS = listOf(
        AudioManager.STREAM_RING,
        AudioManager.STREAM_NOTIFICATION,
        AudioManager.STREAM_MUSIC,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoEndRunnable: Runnable? = null

    @Volatile
    var active = false
        internal set

    /** True while the unlock prompt is up; its system window must not be mistaken for an escape. */
    @Volatile
    var authInFlight = false
        internal set

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isShowing(): Boolean = active

    /** Checks both in-memory and persisted state, auto-expiring if max duration elapsed. */
    fun isActive(context: Context): Boolean {
        if (!active && !prefs(context).getBoolean(KEY_ACTIVE, false)) return false
        if (isExpired(context)) {
            dismiss(context)
            return false
        }
        active = true
        return true
    }

    fun isBlack(context: Context): Boolean = prefs(context).getBoolean(KEY_BLACK, false)

    fun isTestMode(context: Context): Boolean = prefs(context).getBoolean(KEY_TEST_MODE, false)

    fun remainingMs(context: Context): Long {
        val p = prefs(context)
        val maxMs = p.getLong(KEY_MAX_DURATION_MS, 0L)
        if (maxMs <= 0L) return -1L
        val started = p.getLong(KEY_STARTED_AT, 0L)
        if (started <= 0L) return maxMs
        return (started + maxMs - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    private fun isExpired(context: Context): Boolean {
        val rem = remainingMs(context)
        return rem == 0L
    }

    fun show(
        context: Context,
        testMode: Boolean = false,
        maxDurationMin: Int = 60,
        style: String? = null,
        chargingUi: Boolean? = null,
    ): Boolean {
        val app = context.applicationContext
        val p = prefs(app)
        val wasActive = isActive(app)
        val now = System.currentTimeMillis()
        val durationMs = when {
            testMode -> TEST_MODE_DURATION_MS
            maxDurationMin > 0 -> maxDurationMin * 60_000L
            else -> 0L
        }
        p.edit().apply {
            putBoolean(KEY_ACTIVE, true)
            if (!wasActive) {
                putBoolean(KEY_BLACK, false)
                putBoolean(KEY_TEST_MODE, testMode)
                putLong(KEY_STARTED_AT, now)
                putLong(KEY_MAX_DURATION_MS, durationMs)
            }
            apply()
        }
        active = true
        scheduleAutoEnd(app)
        app.startActivity(intent(app, testMode, style, chargingUi))
        return true
    }

    /** Bring the screen back to the front (accessibility service or screen-on receiver calls this). */
    fun bringToFront(context: Context) {
        val app = context.applicationContext
        if (isActive(app) && !authInFlight) {
            runCatching { app.startActivity(intent(app)) }
        }
    }

    /** Called in [SpectraAccessibilityService.onServiceConnected] to survive process restarts. */
    fun restoreIfActive(context: Context) {
        val app = context.applicationContext
        if (!isActive(app)) return
        scheduleAutoEnd(app)
        bringToFront(app)
    }

    /** Called in [BootReceiver] on real reboot: a real reboot ends the fake shutdown. */
    fun clearOnBoot(context: Context) {
        val app = context.applicationContext
        cancelAutoEnd()
        active = false
        authInFlight = false
        prefs(app).edit()
            .putBoolean(KEY_ACTIVE, false)
            .putBoolean(KEY_BLACK, false)
            .putBoolean(KEY_TEST_MODE, false)
            .remove(KEY_STARTED_AT)
            .remove(KEY_MAX_DURATION_MS)
            .apply()
        restoreAudio(app)
    }

    fun markBlack(context: Context, black: Boolean) {
        prefs(context).edit().putBoolean(KEY_BLACK, black).apply()
    }

    fun dismiss(context: Context) {
        val app = context.applicationContext
        cancelAutoEnd()
        FakeShutdownActivity.finishActive()
        restoreAudio(app)
        active = false
        authInFlight = false
        prefs(app).edit()
            .putBoolean(KEY_ACTIVE, false)
            .putBoolean(KEY_BLACK, false)
            .putBoolean(KEY_TEST_MODE, false)
            .remove(KEY_STARTED_AT)
            .remove(KEY_MAX_DURATION_MS)
            .apply()
    }

    private fun scheduleAutoEnd(context: Context) {
        cancelAutoEnd()
        val rem = remainingMs(context)
        if (rem <= 0L) return
        val app = context.applicationContext
        val r = Runnable {
            if (prefs(app).getBoolean(KEY_ACTIVE, false)) {
                dismiss(app)
            }
        }
        autoEndRunnable = r
        mainHandler.postDelayed(r, rem)
    }

    private fun cancelAutoEnd() {
        autoEndRunnable?.let { mainHandler.removeCallbacks(it) }
        autoEndRunnable = null
    }

    private fun intent(
        context: Context,
        testMode: Boolean = false,
        style: String? = null,
        chargingUi: Boolean? = null,
    ) = Intent(context.applicationContext, FakeShutdownActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        if (testMode) putExtra(EXTRA_TEST_MODE, true)
        if (!style.isNullOrBlank()) putExtra(EXTRA_STYLE, style)
        if (chargingUi != null) putExtra(EXTRA_CHARGING_UI, chargingUi)
    }

    /**
     * Silences streams, sets ringer silent, and enables DND (total silence or alarms-only) when
     * notification policy access is granted. Previous values are persisted so a crash or reboot
     * never leaves the phone permanently muted.
     */
    internal fun muteAudio(context: Context, allowAlarms: Boolean = true) {
        val app = context.applicationContext
        val p = prefs(app)
        val am = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null) {
            if (!p.contains(KEY_VOLUMES)) {
                p.edit().putString(KEY_VOLUMES, STREAMS.joinToString(",") { "$it:${am.getStreamVolume(it)}" }).apply()
            }
            if (!p.contains(KEY_RINGER_MODE)) {
                runCatching { p.edit().putInt(KEY_RINGER_MODE, am.ringerMode).apply() }
            }
            STREAMS.forEach { runCatching { am.setStreamVolume(it, 0, 0) } }
            runCatching { am.ringerMode = AudioManager.RINGER_MODE_SILENT }
        }

        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (nm != null && nm.isNotificationPolicyAccessGranted) {
            if (!p.contains(KEY_DND_FILTER)) {
                p.edit().putInt(KEY_DND_FILTER, nm.currentInterruptionFilter).apply()
            }
            val targetFilter = if (allowAlarms) {
                NotificationManager.INTERRUPTION_FILTER_ALARMS
            } else {
                NotificationManager.INTERRUPTION_FILTER_NONE
            }
            runCatching { nm.setInterruptionFilter(targetFilter) }
        }
    }

    internal fun restoreAudio(context: Context) {
        val app = context.applicationContext
        val p = prefs(app)
        val am = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val savedVols = p.getString(KEY_VOLUMES, null)
        if (savedVols != null && am != null) {
            savedVols.split(",").forEach { pair ->
                val parts = pair.split(":")
                if (parts.size == 2) {
                    val stream = parts[0].toIntOrNull()
                    val vol = parts[1].toIntOrNull()
                    if (stream != null && vol != null) {
                        runCatching { am.setStreamVolume(stream, vol, 0) }
                    }
                }
            }
        }
        if (p.contains(KEY_RINGER_MODE) && am != null) {
            val savedRinger = p.getInt(KEY_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
            runCatching { am.ringerMode = savedRinger }
        }
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (p.contains(KEY_DND_FILTER) && nm != null && nm.isNotificationPolicyAccessGranted) {
            val savedFilter = p.getInt(KEY_DND_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
            runCatching { nm.setInterruptionFilter(savedFilter) }
        }
        p.edit()
            .remove(KEY_VOLUMES)
            .remove(KEY_RINGER_MODE)
            .remove(KEY_DND_FILTER)
            .apply()
    }
}
