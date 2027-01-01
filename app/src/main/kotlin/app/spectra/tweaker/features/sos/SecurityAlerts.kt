// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.sos

import app.spectra.tweaker.i18n.trText
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.SpectraApp

/** Shared high-priority alert notification for the anti-theft features. */
object SecurityAlerts {

    fun post(
        context: Context,
        id: Int,
        title: String,
        text: String,
        contentIntent: PendingIntent? = null,
    ) {
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val builder = NotificationCompat.Builder(context.applicationContext, SpectraApp.CHANNEL_ALERTS)
                .setContentTitle(trText(title))
                .setContentText(trText(text))
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
            if (contentIntent != null) builder.setContentIntent(contentIntent)
            nm.notify(id, builder.build())
        }
    }
}
