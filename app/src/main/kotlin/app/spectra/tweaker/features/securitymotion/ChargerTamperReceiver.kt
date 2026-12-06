// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.securitymotion

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.spectra.tweaker.features.sos.SecurityAlerts

/**
 * Alerts when the charger is disconnected while the device is locked and armed.
 * Registered at runtime by SecurityReceivers; POWER_DISCONNECTED is not delivered to manifest
 * receivers on Android 8+.
 */
class ChargerTamperReceiver : BroadcastReceiver() {

    companion object {
        private const val PREFS = "spectra_charger_guard"
        private const val KEY_ENABLED = "enabled"
        private const val NOTIF_ID = 7102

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
            // A toast is easy to miss on a locked screen; use a real alert notification.
            SecurityAlerts.post(
                context,
                NOTIF_ID,
                "Charger disconnected",
                "Your phone was unplugged while locked.",
            )
        }
    }
}
