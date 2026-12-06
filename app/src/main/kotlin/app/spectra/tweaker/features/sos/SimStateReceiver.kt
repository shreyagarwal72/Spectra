// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.sos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Detects SIM card removal or state changes when SIM guard is enabled.
 */
class SimStateReceiver : BroadcastReceiver() {

    companion object {
        private const val PREFS = "spectra_sim_guard"
        private const val KEY_ENABLED = "enabled"
        private const val EXTRA_SIM_STATE = "ss"
        private const val STATE_ABSENT = "ABSENT"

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
        if (!isEnabled(context)) return

        val state = intent.getStringExtra(EXTRA_SIM_STATE) ?: return
        if (state == STATE_ABSENT) {
            Toast.makeText(context, "Spectra: SIM card removed", Toast.LENGTH_LONG).show()
            EmergencySosManager.triggerSos(context)
        }
    }
}
