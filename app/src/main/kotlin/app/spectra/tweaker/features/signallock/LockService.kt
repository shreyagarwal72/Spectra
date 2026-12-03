// SPDX-License-Identifier: MIT
// Adapted from BandLock 1.x (c) BandLock contributors, https://github.com/nourddinak/BandLock
package app.spectra.tweaker.features.signallock

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The watcher. Re-evaluates on Wi-Fi changes, on new scan results and every 10 s, and requests
 * scans sparingly: Android allows apps about 4 scans per 2 minutes, and scans cost battery.
 */
class LockService : Service() {
    private val exec = Executors.newSingleThreadScheduledExecutor()
    private var lastScan = 0L
    private var lastText = ""

    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = post()
        override fun onLost(network: Network) = post()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = post()
    }
    private val authListener = WifiManager.SuggestionConnectionStatusListener { suggestion, status ->
        if (status != WifiManager.STATUS_SUGGESTION_CONNECTION_FAILURE_AUTHENTICATION) return@SuggestionConnectionStatusListener
        val ssid = suggestion.ssid?.removeSurrounding("\"") ?: return@SuggestionConnectionStatusListener
        Log.w(TAG, "password rejected for $ssid")
        Store.get(this).updateNetwork(ssid) { it.copy(authFailed = true) }
        Notices.wrongPassword(this, ssid)
    }
    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = post()
    }

    override fun onCreate() {
        super.onCreate()
        try {
            startForeground(
                Notices.STATUS_ID, Notices.status(this, "Starting…"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } catch (e: Exception) {
            // Android refused (e.g. started from background without background location).
            // Fail safe: never leave a pin without a watcher.
            Log.w(TAG, "foreground start refused: ${e.javaClass.simpleName}")
            Lock.setEnabled(this, false)
            Notices.problem(this, "Lock turned off: Android didn't let BandLock run in the background. Open BandLock to turn it on again.")
            stopSelf()
            return
        }
        getSystemService(ConnectivityManager::class.java).registerNetworkCallback(
            NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), netCallback,
        )
        ContextCompat.registerReceiver(
            this, scanReceiver, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        WifiReader.wifi(this).addSuggestionConnectionStatusListener(exec, authListener)
        exec.scheduleWithFixedDelay(::loop, 0, 10, TimeUnit.SECONDS)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        post()
        return START_STICKY
    }

    private fun post() {
        if (!exec.isShutdown) exec.execute(::evaluate)
    }

    private fun loop() {
        evaluate()
        val nets = Store.get(this).now.networks
        val unsettled = nets.any { it.state.pinned == null || it.state.troubleSince != null || it.state.stuck }
        val screenOn = getSystemService(PowerManager::class.java).isInteractive
        val every = when {
            unsettled && screenOn -> 30_000L
            unsettled -> 120_000L
            screenOn -> 60_000L
            else -> 300_000L
        }
        val now = System.currentTimeMillis()
        if (now - lastScan >= every && WifiReader.requestScan(this)) lastScan = now
    }

    private fun evaluate() = runCatching {
        val store = Store.get(this)
        if (!store.now.lockOn) { stopSelf(); return@runCatching }
        Engine.tick(this)
        val conn = WifiReader.connection(this)
        val text = store.now.networks.joinToString("\n") { n ->
            "${n.ssid}: ${statusLabel(true, n.state, conn)}"
        }.ifEmpty { "No networks" }
        if (text != lastText) { lastText = text; Notices.updateStatus(this, text) }
    }.onFailure { Log.w(TAG, "evaluate failed", it) }

    override fun onDestroy() {
        exec.shutdownNow()
        runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(netCallback) }
        runCatching { unregisterReceiver(scanReceiver) }
        runCatching { WifiReader.wifi(this).removeSuggestionConnectionStatusListener(authListener) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    companion object {
        private const val TAG = "SignalLock"

        /** Returns false if Android refused to start it right now. */
        fun start(ctx: Context): Boolean = runCatching {
            ctx.startForegroundService(Intent(ctx, LockService::class.java))
        }.onFailure { Log.w(TAG, "service start refused: ${it.javaClass.simpleName}") }.isSuccess
    }
}
