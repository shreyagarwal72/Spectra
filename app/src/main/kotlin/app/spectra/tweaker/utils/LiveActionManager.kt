// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.utils

import app.spectra.tweaker.i18n.trText
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.R
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

object LiveActionManager {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val dismissJobs = ConcurrentHashMap<String, Job>()

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= 36

    suspend fun isEnabled(context: Context): Boolean {
        if (!isSupported()) return false
        return AppPreferences.get(AppPreferences.LIVE_ACTIONS_ENABLED, true).first()
    }

    fun show(
        context: Context,
        featureKey: String,
        channelId: String,
        title: String,
        text: String,
        shortCriticalText: String = "Active",
        progress: Int? = null,
        maxProgress: Int = 100,
        indeterminate: Boolean = false,
        autoDismissMs: Long = 5000L,
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notifId = featureKey.hashCode()

        // Cancel any pending auto-dismiss for this featureKey so updates don't get cut short
        dismissJobs.remove(featureKey)?.cancel()

        scope.launch {
            val useLive = isEnabled(context)
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(trText(title))
                .setContentText(trText(text))
                .setOnlyAlertOnce(true)
                .setOngoing(useLive || (progress != null && progress < maxProgress))

            if (progress != null) {
                builder.setProgress(maxProgress, progress.coerceIn(0, maxProgress), indeterminate)
            }

            if (useLive) {
                // Request Android 16+ Live Update promotion via reflection for forward/backward SDK compatibility
                runCatching {
                    Notification.Builder::class.java
                    builder.javaClass.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                        .invoke(builder, true)
                }
                runCatching {
                    builder.javaClass.getMethod("setShortCriticalText", CharSequence::class.java)
                        .invoke(builder, shortCriticalText)
                }
            }

            nm.notify(notifId, builder.build())

            val isOngoingTask = progress != null && !indeterminate && progress < maxProgress
            if (!isOngoingTask && autoDismissMs > 0L) {
                dismissJobs[featureKey] = scope.launch {
                    delay(autoDismissMs)
                    nm.cancel(notifId)
                    dismissJobs.remove(featureKey)
                }
            }
        }
    }

    fun cancel(context: Context, featureKey: String) {
        dismissJobs.remove(featureKey)?.cancel()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(featureKey.hashCode())
    }
}
