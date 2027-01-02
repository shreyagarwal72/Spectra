// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.intruder

import app.spectra.tweaker.i18n.trText
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.content.ContextCompat
import app.spectra.tweaker.MainActivity
import app.spectra.tweaker.R
import app.spectra.tweaker.utils.PermissionManager

/**
 * Keeps camera access alive while the phone is locked. Android only lets a camera foreground
 * service start while the app is visible, so it is armed from the UI and, after a reboot,
 * the user is asked to open Spectra once.
 */
class IntruderService : Service() {
    private var sessionId: String? = null
    private var sessionStart = 0L
    private var capturing = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_USER_PRESENT ->
                    if (IntruderStore.onUnlock(context)) record(failed = false)
                Intent.ACTION_SCREEN_OFF -> endSession()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val armed = IntruderStore.enabled(this) && hasCamera(this) && runCatching {
            startForeground(NOTIFICATION_ID, notification(this, "Intruder Selfie is on"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
        }.isSuccess
        if (!armed) {
            if (IntruderStore.enabled(this)) notifyRearm(this)
            stopSelf()
            return START_NOT_STICKY
        }
        running = this
        getSystemService(NotificationManager::class.java).cancel(REARM_ID)
        return START_STICKY
    }

    private fun record(failed: Boolean) {
        if (capturing) return
        capturing = true
        val event = IntruderEvent(failed = failed)
        val name = "${event.id}.jpg"
        IntruderCamera.capture(this, IntruderStore.photoFile(this, name)) { ok ->
            mainExecutor.execute {
                capturing = false
                IntruderStore.add(this, event.copy(photo = name.takeIf { ok }))
                if (!failed) {
                    sessionId = event.id
                    sessionStart = event.time
                }
            }
        }
    }

    /** Attach the apps opened between this unlock and the screen turning off. */
    private fun endSession() {
        val id = sessionId ?: return
        sessionId = null
        if (!PermissionManager.hasUsageStatsPermission(this)) return
        val events = getSystemService(UsageStatsManager::class.java)
            .queryEvents(sessionStart, System.currentTimeMillis()) ?: return
        val event = UsageEvents.Event()
        val packages = LinkedHashSet<String>()
        while (events.getNextEvent(event)) {
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) packages.add(event.packageName)
        }
        val labels = packages.filter { packageManager.getLaunchIntentForPackage(it) != null }.map {
            runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(it, 0)).toString() }
                .getOrDefault(it)
        }
        IntruderStore.setApps(this, id, labels)
    }

    override fun onDestroy() {
        running = null
        unregisterReceiver(receiver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "intruder_selfie"
        private const val NOTIFICATION_ID = 7341
        private const val REARM_ID = 7342
        private var running: IntruderService? = null

        fun hasCamera(c: Context) =
            c.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

        /** Call only while the app is visible. */
        fun arm(c: Context) {
            if (!IntruderStore.enabled(c) || !hasCamera(c)) return
            runCatching { ContextCompat.startForegroundService(c, Intent(c, IntruderService::class.java)) }
        }

        fun disarm(c: Context) {
            c.stopService(Intent(c, IntruderService::class.java))
            c.getSystemService(NotificationManager::class.java).cancel(REARM_ID)
        }

        fun onFailedUnlock(c: Context) {
            if (!IntruderStore.enabled(c)) return
            val service = running
            if (service != null) service.record(failed = true)
            else {
                // A camera service can't be started from the background: still log the attempt.
                IntruderStore.add(c, IntruderEvent(failed = true))
                notifyRearm(c)
            }
        }

        fun notifyRearm(c: Context) {
            c.getSystemService(NotificationManager::class.java)
                .notify(REARM_ID, notification(c, "Tap to re-arm Intruder Selfie"))
        }

        private fun notification(c: Context, text: String): Notification {
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, trText("Intruder Selfie"), NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(c, 0,
                Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE)
            return Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_tile_dnd)
                .setContentTitle(trText(text))
                .setContentIntent(open)
                .build()
        }
    }
}
