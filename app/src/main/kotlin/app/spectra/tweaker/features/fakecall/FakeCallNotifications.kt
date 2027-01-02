// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import app.spectra.tweaker.i18n.trText
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.Person

object FakeCallNotifications {
    const val CH_INCOMING = "fake_call_incoming"
    const val CH_ONGOING = "fake_call_ongoing"
    const val CH_MISSED = "fake_call_missed"
    const val ID_CALL = 9001
    const val ID_MISSED = 9002

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_INCOMING, trText("Incoming fake calls"), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ONGOING, trText("Ongoing fake call"), NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_MISSED, trText("Missed fake calls"), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    private fun activityIntent(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx,
        1,
        Intent(ctx, FakeCallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun serviceIntent(ctx: Context, action: String, code: Int): PendingIntent = PendingIntent.getService(
        ctx,
        code,
        Intent(ctx, FakeCallService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun placeholder(ctx: Context) = NotificationCompat.Builder(ctx, CH_ONGOING)
        .setSmallIcon(android.R.drawable.ic_menu_call)
        .setContentTitle(trText("Call"))
        .setOngoing(true)
        .build()

    fun build(ctx: Context, s: FakeCallState): android.app.Notification {
        val person = Person.Builder().setName(s.config.displayName).setImportant(true).build()
        val open = activityIntent(ctx)
        return if (s.phase == CallPhase.RINGING) {
            NotificationCompat.Builder(ctx, CH_INCOMING)
                .setSmallIcon(android.R.drawable.ic_menu_call)
                .setContentTitle(s.config.displayName)
                .setContentText(trText(s.config.displayNumber.ifBlank { "Incoming call" }))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .setFullScreenIntent(open, true)
                .setStyle(
                    NotificationCompat.CallStyle.forIncomingCall(
                        person,
                        serviceIntent(ctx, FakeCallService.ACTION_DECLINE, 11),
                        serviceIntent(ctx, FakeCallService.ACTION_ANSWER, 12),
                    ),
                )
                .build()
        } else {
            NotificationCompat.Builder(ctx, CH_ONGOING)
                .setSmallIcon(android.R.drawable.ic_menu_call)
                .setContentTitle(s.config.displayName)
                .setContentText(trText(if (s.onHold) "On hold" else "Ongoing call"))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setUsesChronometer(true)
                .setWhen(System.currentTimeMillis() - s.elapsedSec * 1000L)
                .setContentIntent(open)
                .setStyle(
                    NotificationCompat.CallStyle.forOngoingCall(
                        person,
                        serviceIntent(ctx, FakeCallService.ACTION_END, 13),
                    ),
                )
                .build()
        }
    }

    fun showMissed(ctx: Context, config: FakeCallConfig) {
        ensureChannels(ctx)
        val n = NotificationCompat.Builder(ctx, CH_MISSED)
            .setSmallIcon(android.R.drawable.sym_call_missed)
            .setContentTitle(trText("Missed call"))
            .setContentText(config.displayName)
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setAutoCancel(true)
            .build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(ID_MISSED, n) }
    }
}
