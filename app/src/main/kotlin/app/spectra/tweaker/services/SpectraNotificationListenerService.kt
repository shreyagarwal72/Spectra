// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.spectra.tweaker.features.controlcenter.CcNotificationStore
import app.spectra.tweaker.features.notifhub.NotificationHub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Spectra's [NotificationListenerService] feeding Control Center notifications, media sessions,
 * Notification Hub, and custom alarm/notification vibrations.
 */
class SpectraNotificationListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching { CcNotificationStore.onConnected(this) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        runCatching { CcNotificationStore.onDisconnected() }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        runCatching { CcNotificationStore.refresh(this) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        runCatching { CcNotificationStore.refresh(this) }
        NotificationHub.onPosted(this, sbn)
        val title = sbn.notification?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        if (sbn.packageName != packageName) {
            app.spectra.tweaker.features.flows.FlowEngine.onNotificationPosted(sbn.packageName.orEmpty(), title)
        }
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
    }
}
