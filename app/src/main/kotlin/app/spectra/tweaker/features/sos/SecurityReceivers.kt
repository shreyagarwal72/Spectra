// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.sos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import app.spectra.tweaker.features.applock.AppLockManager
import app.spectra.tweaker.features.securitymotion.ChargerTamperReceiver

/**
 * Registers the anti-theft receivers while the foreground service runs.
 *
 * BATTERY_LOW/OKAY and ACTION_POWER_DISCONNECTED are not delivered to manifest receivers on
 * Android 8+, and SIM_STATE_CHANGED is unreliable there, so they have to be registered at runtime
 * (the same approach Hammer takes with its EnableReceivers service).
 */
object SecurityReceivers {

    private val battery = LowBatteryLocationReceiver()
    private val sim = SimStateReceiver()
    private val charger = ChargerTamperReceiver()

    /** Screen off re-arms App Lock: the 30 s unlock grace must not survive a locked phone. */
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) AppLockManager.clearSessions()
        }
    }

    private var registered = false

    @Synchronized
    fun register(context: Context) {
        if (registered) return
        val app = context.applicationContext
        listOf(
            battery to arrayOf(Intent.ACTION_BATTERY_LOW, Intent.ACTION_BATTERY_OKAY),
            sim to arrayOf("android.intent.action.SIM_STATE_CHANGED"),
            charger to arrayOf(Intent.ACTION_POWER_DISCONNECTED),
            screen to arrayOf(Intent.ACTION_SCREEN_OFF),
        ).forEach { (receiver, actions) ->
            runCatching {
                val filter = IntentFilter().apply { actions.forEach { addAction(it) } }
                ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            }
        }
        registered = true
    }

    @Synchronized
    fun unregister(context: Context) {
        if (!registered) return
        val app = context.applicationContext
        listOf(battery, sim, charger, screen).forEach { runCatching { app.unregisterReceiver(it) } }
        registered = false
    }
}
