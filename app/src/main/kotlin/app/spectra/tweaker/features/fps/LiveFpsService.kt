// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fps

import app.spectra.tweaker.i18n.trText
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Foreground service that owns the Live FPS overlay, so the pill survives the app being backgrounded and
 * the notification's "Turn Off" action simply stops the service.
 */
class LiveFpsService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, trText("Live FPS Monitor"), NotificationManager.IMPORTANCE_LOW),
        )
        val stop = PendingIntent.getService(
            this, 0,
            Intent(this, LiveFpsService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle(trText("Live FPS Monitor active"))
            .setContentText(trText("Tap Turn Off to hide the floating FPS overlay"))
            .setOngoing(true)
            .addAction(0, trText("Turn Off"), stop)
            .build()
        ServiceCompat.startForeground(this, NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        LiveFpsOverlay.start(this)
        if (!LiveFpsOverlay.isShowing()) {
            // The window could not be added (overlay permission missing): do not keep a dead service alive.
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        LiveFpsOverlay.stop(this)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "spectra_live_fps"
        private const val NOTIF_ID = 4102
        private const val ACTION_STOP = "app.spectra.tweaker.ACTION_STOP_LIVE_FPS"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, LiveFpsService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LiveFpsService::class.java))
        }
    }
}
