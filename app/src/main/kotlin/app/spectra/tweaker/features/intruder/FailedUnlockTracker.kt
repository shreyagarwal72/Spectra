// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.intruder

import android.content.Context
import app.spectra.tweaker.features.sos.EmergencySosManager

/**
 * Tracks consecutive failed unlock attempts and escalates to Emergency SOS
 * once the configured threshold is reached.
 */
object FailedUnlockTracker {

    private const val PREFS = "spectra_failed_unlocks"
    private const val KEY_COUNT = "count"
    private const val KEY_THRESHOLD = "threshold"

    fun getThreshold(context: Context): Int =
        prefs(context).getInt(KEY_THRESHOLD, 3)

    fun setThreshold(context: Context, threshold: Int) {
        prefs(context).edit().putInt(KEY_THRESHOLD, threshold.coerceIn(1, 10)).apply()
    }

    fun recordFailure(context: Context): Int {
        val next = prefs(context).getInt(KEY_COUNT, 0) + 1
        prefs(context).edit().putInt(KEY_COUNT, next).apply()
        if (next >= getThreshold(context)) {
            EmergencySosManager.triggerSos(context)
        }
        return next
    }

    fun reset(context: Context) {
        prefs(context).edit().putInt(KEY_COUNT, 0).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
