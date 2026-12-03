// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object FakeCallAlarmScheduler {

    fun canScheduleExact(context: Context): Boolean =
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /**
     * Schedules the call so it still fires after the app is closed or the phone is locked.
     * @return true if an exact alarm was used, false if it fell back to an inexact one.
     */
    fun schedule(context: Context, triggerAtMillis: Long, config: FakeCallConfig): Boolean {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, FakeCallAlarmReceiver::class.java)
            .putExtra(FakeCallAlarmReceiver.EXTRA_CONFIG, config.toBundle())
        val pendingIntent = PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return if (alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            true
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            false
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, REQUEST_CODE, Intent(context, FakeCallAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private const val REQUEST_CODE = 2001
}
