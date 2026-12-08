// SPDX-License-Identifier: GPL-3.0-or-later
package com.aistra.hail.services

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.aistra.hail.app.HailApi
import com.aistra.hail.app.HailData
import com.aistra.hail.receiver.ScreenOffReceiver
import app.spectra.tweaker.R
import app.spectra.tweaker.services.SpectraAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AutoFreezeService : NotificationListenerService() {
    private val channelID = javaClass.simpleName
    private val lockReceiver by lazy { ScreenOffReceiver() }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        lateinit var instance: AutoFreezeService private set

        val isInstanceInitialized: Boolean
            get() = ::instance.isInitialized
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        val freezeAuto = PendingIntent.getActivity(
            applicationContext, 0, Intent(HailApi.ACTION_FREEZE_AUTO), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, channelID)
            .setContentTitle(getString(R.string.auto_freeze_notification_title))
            .setSmallIcon(R.drawable.ic_round_frozen)
            .addAction(R.drawable.ic_round_frozen, getString(R.string.auto_freeze), freezeAuto)
        if (HailData.checkedList.any { it.whitelisted }) {
            val freezeNonWhitelisted = PendingIntent.getActivity(
                applicationContext, 0,
                Intent(HailApi.ACTION_FREEZE_NON_WHITELISTED),
                PendingIntent.FLAG_IMMUTABLE
            )
            notification.addAction(
                R.drawable.ic_round_frozen,
                getString(R.string.action_freeze_non_whitelisted),
                freezeNonWhitelisted
            )
        }
        startForeground(100, notification.build())
        return START_STICKY
    }

    private fun createNotificationChannel() {
        val name = getString(R.string.auto_freeze)
        val importance = NotificationManagerCompat.IMPORTANCE_LOW
        val channel = NotificationChannelCompat.Builder(channelID, importance).setName(name).build()
        NotificationManagerCompat.from(this).createNotificationChannel(channel)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(lockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(lockReceiver, filter)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching { app.spectra.tweaker.features.controlcenter.CcNotificationStore.onConnected(this) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        runCatching { app.spectra.tweaker.features.controlcenter.CcNotificationStore.onDisconnected() }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        runCatching { app.spectra.tweaker.features.controlcenter.CcNotificationStore.refresh(this) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        runCatching { app.spectra.tweaker.features.controlcenter.CcNotificationStore.refresh(this) }
        app.spectra.tweaker.features.notifhub.NotificationHub.onPosted(this, sbn)
        scope.launch {
            val svc = SpectraAccessibilityService.instance ?: return@launch
            if (sbn.notification?.category == Notification.CATEGORY_ALARM) {
                svc.triggerAlarmVibration()
            } else {
                svc.triggerNotifVibration()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        try { unregisterReceiver(lockReceiver) } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("AutoFreezeService", "Handled Exception", e) }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }
}
