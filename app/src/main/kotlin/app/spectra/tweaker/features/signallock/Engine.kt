// SPDX-License-Identifier: MIT
// Adapted from BandLock 1.x (c) BandLock contributors, https://github.com/nourddinak/BandLock
package app.spectra.tweaker.features.signallock

import android.content.Context
import android.util.Log

/** One evaluation of every locked network: read Wi-Fi state, decide, apply. Cheap; no scan. */
object Engine {
    private const val TAG = "SignalLock"
    private const val FORCE_EVERY_MS = 60_000L
    private val lastForce = mutableMapOf<String, Long>()

    @Synchronized
    fun tick(ctx: Context) {
        val store = Store.get(ctx)
        if (!store.now.lockOn) return
        val aps = WifiReader.accessPoints(ctx)
        val conn = WifiReader.connection(ctx)
        val now = System.currentTimeMillis()
        val pinner = SuggestionPinner(ctx)
        val shizuku = ShizukuShell.state(ctx) == ShizukuShell.State.READY
        // Device MAC: app suggestions always use a randomized MAC, so the network lives only in
        // Android's saved list (written via Shizuku with the real MAC). Without Shizuku, the
        // suggestion comes back so the lock keeps working.
        val useSaved = store.now.deviceMac && shizuku

        for (net in store.now.networks) {
            val mine = aps.filter { it.ssid == net.ssid }
            val cfg = PolicyConfig(target = net.target)
            val d = LockPolicy.decide(net.ssid, net.state, mine, conn, now, cfg)
            val pw = store.password(net.ssid)
            // Only force a switch when it can't pull the phone off a different network.
            val mayForce = shizuku && (conn == null || conn.ssid == net.ssid)
            var touched = net.shizukuTouched
            val hasSuggestion = pinner.has(net.ssid)
            when (val a = d.action) {
                is Action.Pin -> {
                    Log.i(TAG, "pin ${net.ssid} -> ${bandOf(mine, a.bssid)}")
                    Notices.cancelFallback(ctx)
                    if (useSaved) {
                        touched = true
                        if (mayForce) { lastForce[net.ssid] = now; ShizukuShell.connect(net.ssid, net.security, pw, a.bssid, deviceMac = true) }
                        else ShizukuShell.save(net.ssid, net.security, pw, a.bssid)
                    } else {
                        pinner.set(net.ssid, net.security, pw, a.bssid)
                        if (mayForce) { touched = true; lastForce[net.ssid] = now; ShizukuShell.connect(net.ssid, net.security, pw, a.bssid) }
                    }
                }
                Action.Release -> {
                    Log.i(TAG, "fallback ${net.ssid}")
                    // Device MAC: unpin the saved entry so Android may use any access point.
                    if (useSaved) { touched = true; ShizukuShell.restore(net.ssid, net.security, pw, deviceMac = true) }
                    else pinner.set(net.ssid, net.security, pw, null)
                    if (mine.isNotEmpty()) Notices.fallback(ctx, net.ssid, cfg.target.label)
                }
                Action.None -> {
                    if (d.state.stuck && mayForce && now - (lastForce[net.ssid] ?: 0) > FORCE_EVERY_MS) {
                        lastForce[net.ssid] = now
                        touched = true
                        ShizukuShell.connect(net.ssid, net.security, pw, d.state.pinned!!, deviceMac = useSaved)
                    }
                    if (useSaved && hasSuggestion) {
                        // Hand over to the saved real-MAC entry before dropping the suggestion.
                        Log.i(TAG, "device MAC: ${net.ssid} moves to the saved entry")
                        touched = true
                        val pin = d.state.pinned
                        when {
                            pin != null && mayForce -> ShizukuShell.connect(net.ssid, net.security, pw, pin, deviceMac = true)
                            pin != null -> ShizukuShell.save(net.ssid, net.security, pw, pin)
                            else -> ShizukuShell.restore(net.ssid, net.security, pw, deviceMac = true)
                        }
                    }
                    // Shizuku gone, or device MAC turned off: bring the suggestion back.
                    if (!useSaved && !hasSuggestion) pinner.set(net.ssid, net.security, pw, d.state.pinned)
                }
            }
            if (useSaved && hasSuggestion) pinner.remove(net.ssid)
            if (d.state != net.state || touched != net.shizukuTouched)
                store.updateNetwork(net.ssid) { it.copy(state = d.state, shizukuTouched = touched) }
        }
    }

    private fun bandOf(aps: List<AccessPoint>, bssid: String) =
        aps.find { it.bssid == bssid }?.let { "${it.band.label} ch${it.channel} ${it.rssi}dBm" } ?: "?"
}
