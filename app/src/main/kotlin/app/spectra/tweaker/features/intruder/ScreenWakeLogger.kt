// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.intruder

import android.content.Context

/**
 * Stores a bounded audit log of screen-on and unlock events while armed.
 */
object ScreenWakeLogger {

    private const val PREFS = "spectra_wake_log"
    private const val KEY_EVENTS = "events"
    private const val MAX_EVENTS = 50

    fun logEvent(context: Context, label: String) {
        val entry = "${System.currentTimeMillis()}:$label"
        val current = getEvents(context).toMutableList()
        current.add(0, entry)
        val trimmed = current.take(MAX_EVENTS).joinToString("\n")
        prefs(context).edit().putString(KEY_EVENTS, trimmed).apply()
    }

    fun getEvents(context: Context): List<String> =
        prefs(context).getString(KEY_EVENTS, "")
            .orEmpty()
            .lines()
            .filter { it.isNotBlank() }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_EVENTS).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
