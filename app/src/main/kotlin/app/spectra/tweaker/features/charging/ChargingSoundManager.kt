// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.charging

import android.content.*
import app.spectra.tweaker.utils.EventSound
import app.spectra.tweaker.utils.EventSounds
import kotlinx.coroutines.*

/** Power events: charger connected, removed and low battery. */
class ChargingSoundManager(private val context: Context) {
    private var scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val event = when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> EventSound.CHARGE
                Intent.ACTION_POWER_DISCONNECTED -> EventSound.UNPLUG
                Intent.ACTION_BATTERY_LOW -> EventSound.LOW
                else -> return
            }
            scope.launch { EventSounds.play(context, event) }
        }
    }

    fun start() {
        if (registered) return
        scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        context.registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
        })
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
        scope.cancel()
    }
}
