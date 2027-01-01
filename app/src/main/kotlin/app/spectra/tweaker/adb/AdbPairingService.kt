// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.adb

import app.spectra.tweaker.i18n.trText
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.core.app.ServiceCompat
import app.spectra.tweaker.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pairs with Wireless debugging without leaving the Settings screen: finds the pairing port over mDNS and
 * shows a notification with a text box for the 6-digit code (the pairing dialog closes if the user
 * switches apps, so the code can't be typed into Spectra directly).
 */
class AdbPairingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var nsd: NsdManager
    private var discovery: NsdManager.DiscoveryListener? = null
    @Volatile private var pairingPort = -1
    @Volatile private var resolving = false
    @Volatile private var busy = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nsd = getSystemService(NsdManager::class.java)
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REPLY -> {
                val code = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_CODE)?.toString().orEmpty()
                startForegroundCompat(build("Pairing…", "Checking the code", withInput = false))
                pair(code)
                return START_NOT_STICKY
            }
        }
        startForegroundCompat(build("Looking for pairing port…", "Open Wireless debugging → Pair device with pairing code", withInput = false))
        startDiscovery()
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(n: Notification) {
        ServiceCompat.startForeground(this, NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    private fun update(n: Notification) = getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n)

    private fun build(title: String, text: String, withInput: Boolean): Notification {
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(trText(title))
            .setContentText(trText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (withInput) {
            val reply = PendingIntent.getService(
                this, 1,
                Intent(this, AdbPairingService::class.java).setAction(ACTION_REPLY),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            val input = RemoteInput.Builder(KEY_CODE).setLabel("Pairing code").build()
            b.addAction(NotificationCompat.Action.Builder(0, trText("Enter pairing code"), reply).addRemoteInput(input).build())
        }
        val stop = PendingIntent.getService(
            this, 2,
            Intent(this, AdbPairingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        b.addAction(NotificationCompat.Action.Builder(0, trText("Cancel"), stop).build())
        return b.build()
    }

    @SuppressLint("NewApi")
    @Suppress("DEPRECATION")
    private fun startDiscovery() {
        if (discovery != null) return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { stopSelf() }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}

            override fun onServiceFound(info: NsdServiceInfo) {
                if (resolving) return
                resolving = true
                runCatching {
                    nsd.resolveService(info, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) { resolving = false }
                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            resolving = false
                            pairingPort = serviceInfo.port
                            scope.launch {
                                if (!busy) update(build("Pairing port found", "Tap the button, then type the code from the dialog", withInput = true))
                            }
                        }
                    })
                }.onFailure { resolving = false }
            }

            override fun onServiceLost(info: NsdServiceInfo) {
                pairingPort = -1
                scope.launch {
                    if (!busy) update(build("Looking for pairing port…", "Open Wireless debugging → Pair device with pairing code", withInput = false))
                }
            }
        }
        discovery = listener
        nsd.discoverServices(PAIRING_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    private fun pair(code: String) {
        val port = pairingPort
        if (port <= 0 || code.isBlank()) {
            update(build("No pairing port yet", "Keep the pairing dialog open and try again", withInput = true))
            return
        }
        busy = true
        scope.launch {
            val paired = SpectraAdb.pair("127.0.0.1", port, code)
            if (!paired) {
                busy = false
                update(build("Pairing failed", "Check the code and that the dialog is still open", withInput = true))
                return@launch
            }
            update(build("Paired", "Connecting…", withInput = false))
            val connected = SpectraAdb.connectWireless()
            update(build(if (connected) "Connected" else "Paired, connect failed", if (connected) "Spectra now has ADB access" else "Turn Wireless debugging on and tap Connect in Spectra", withInput = false))
            delay(2500)
            stopSelf()
        }
    }

    override fun onDestroy() {
        discovery?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        discovery = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "adb_pairing"
        private const val NOTIF_ID = 0xAD8
        private const val KEY_CODE = "pairing_code"
        private const val PAIRING_SERVICE_TYPE = "_adb-tls-pairing._tcp"
        const val ACTION_REPLY = "app.spectra.tweaker.adb.REPLY"
        const val ACTION_STOP = "app.spectra.tweaker.adb.STOP"

        private fun ensureChannel(ctx: Context) {
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, trText("ADB pairing"), NotificationManager.IMPORTANCE_HIGH),
            )
        }

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, AdbPairingService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, AdbPairingService::class.java))
        }
    }
}
