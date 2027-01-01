// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.signallock

import app.spectra.tweaker.i18n.trText
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.R

object Notices {
    const val STATUS_ID = 7301
    private const val PROBLEM_ID = 7302
    private const val FALLBACK_ID = 7303
    private const val QUIET = "signallock_status"
    private const val ALERT = "signallock_alert"

    private fun manager(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).apply {
        createNotificationChannel(NotificationChannel(QUIET, trText("Signal Lock status"), NotificationManager.IMPORTANCE_LOW))
        createNotificationChannel(NotificationChannel(ALERT, trText("Signal Lock alerts"), NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun build(ctx: Context, channel: String, text: String): Notification {
        manager(ctx)
        return NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_tile_dns)
            .setContentTitle(trText("Signal Lock"))
            .setContentText(trText(text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(trText(text)))
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun show(ctx: Context, id: Int, channel: String, text: String) {
        runCatching { manager(ctx).notify(id, build(ctx, channel, text)) }
    }

    fun status(ctx: Context, text: String) = build(ctx, QUIET, text)
    fun updateStatus(ctx: Context, text: String) = show(ctx, STATUS_ID, QUIET, text)
    fun problem(ctx: Context, text: String) = show(ctx, PROBLEM_ID, ALERT, text)
    fun wrongPassword(ctx: Context, ssid: String) = problem(ctx, "Wrong password for $ssid. Remove it and add it again.")
    fun fallback(ctx: Context, ssid: String, band: String) =
        show(ctx, FALLBACK_ID, ALERT, "$ssid: $band not usable, using normal Wi-Fi for now.")
    fun cancelProblem(ctx: Context) = manager(ctx).cancel(PROBLEM_ID)
    fun cancelFallback(ctx: Context) = manager(ctx).cancel(FALLBACK_ID)
}
