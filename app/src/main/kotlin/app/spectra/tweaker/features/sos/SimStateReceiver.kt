// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.sos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Detects SIM card removal when SIM guard is enabled. Registered at runtime by [SecurityReceivers].
 *
 * Only a real transition from a present SIM to ABSENT raises SOS. A phone that simply has no SIM
 * (boot, dual-SIM slot 2 empty) used to raise it on every broadcast.
 */
class SimStateReceiver : BroadcastReceiver() {

    companion object {
        private const val PREFS = "spectra_sim_guard"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_LAST_STATE = "last_state"
        private const val EXTRA_SIM_STATE = "ss"
        private const val EXTRA_SLOT = "slot"
        private const val STATE_ABSENT = "ABSENT"

        /** States that mean a SIM is physically present. */
        private val PRESENT = setOf("LOADED", "READY", "IMSI", "LOCKED", "PIN_REQUIRED", "PUK_REQUIRED", "NETWORK_LOCKED")

        fun isEnabled(context: Context): Boolean =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)

        fun setEnabled(context: Context, enabled: Boolean) {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply()
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != "android.intent.action.SIM_STATE_CHANGED") return
        val state = intent.getStringExtra(EXTRA_SIM_STATE) ?: return

        // Track state per slot so a transition on one SIM is not mixed up with the other.
        val key = "$KEY_LAST_STATE${intent.getIntExtra(EXTRA_SLOT, 0)}"
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getString(key, null)
        if (state in PRESENT || state == STATE_ABSENT) prefs.edit().putString(key, state).apply()

        if (!isEnabled(context)) return
        if (state == STATE_ABSENT && previous in PRESENT) {
            EmergencySosManager.triggerSos(context, auto = true, reason = "SIM card removed")
        }
    }
}
