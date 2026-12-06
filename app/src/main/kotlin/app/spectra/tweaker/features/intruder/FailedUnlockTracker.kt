// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.intruder

import android.content.Context
import app.spectra.tweaker.features.sos.EmergencySosManager

/**
 * Tracks consecutive failed unlock attempts and escalates to Emergency SOS
 * once the configured threshold is reached.
 *
 * Failures only count as "consecutive" inside [WINDOW_MS]; before, three typos spread over weeks
 * would raise SOS, and every failure after the threshold raised it again.
 */
object FailedUnlockTracker {

    private const val PREFS = "spectra_failed_unlocks"
    private const val KEY_COUNT = "count"
    private const val KEY_LAST = "last_ms"
    private const val KEY_THRESHOLD = "threshold"
    private const val WINDOW_MS = 10 * 60_000L

    fun getThreshold(context: Context): Int =
        prefs(context).getInt(KEY_THRESHOLD, 3)

    fun setThreshold(context: Context, threshold: Int) {
        prefs(context).edit().putInt(KEY_THRESHOLD, threshold.coerceIn(1, 10)).apply()
    }

    fun recordFailure(context: Context): Int {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val base = if (now - p.getLong(KEY_LAST, 0L) > WINDOW_MS) 0 else p.getInt(KEY_COUNT, 0)
        val next = base + 1
        p.edit().putInt(KEY_COUNT, next).putLong(KEY_LAST, now).apply()
        if (next == getThreshold(context)) {
            EmergencySosManager.triggerSos(context, auto = true, reason = "$next failed unlock attempts")
        }
        return next
    }

    fun reset(context: Context) {
        prefs(context).edit().putInt(KEY_COUNT, 0).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
