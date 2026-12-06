// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.securitymotion

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Alerts when the charger is disconnected while the device is locked and armed.
 */
class ChargerTamperReceiver : BroadcastReceiver() {

    companion object {
        private const val PREFS = "spectra_charger_guard"
        private const val KEY_ENABLED = "enabled"

        fun isEnabled(context: Context): Boolean =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)

        fun setEnabled(context: Context, enabled: Boolean) {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply()
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_POWER_DISCONNECTED) return
        if (!isEnabled(context)) return

        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardLocked == true) {
            Toast.makeText(context, "Spectra: Charger disconnected while locked", Toast.LENGTH_LONG).show()
        }
    }
}
