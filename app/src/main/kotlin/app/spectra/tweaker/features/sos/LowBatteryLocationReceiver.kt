// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.sos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Low-battery ping: saves the last-known coordinates and tells the SOS contacts once per low-battery
 * episode. Registered at runtime by [SecurityReceivers]; BATTERY_LOW/OKAY are not delivered to
 * manifest receivers on Android 8+.
 */
class LowBatteryLocationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BATTERY_LOW -> EmergencySosManager.onBatteryLow(context)
            Intent.ACTION_BATTERY_OKAY -> EmergencySosManager.onBatteryOkay(context)
        }
    }
}
