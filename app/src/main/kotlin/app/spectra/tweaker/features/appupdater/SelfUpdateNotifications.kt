// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.appupdater

import app.spectra.tweaker.i18n.trText
import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.MainActivity
import app.spectra.tweaker.SpectraApp

object SelfUpdateNotifications {
    private const val ID_AVAILABLE = 4101
    private const val ID_CONFIRM = 4102
    private const val ID_FAILED = 4103
    private const val ID_UPDATED = 4104
    private const val ID_PERMISSION = 4105

    private fun canNotify(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openScreen(context: Context, code: Int): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("route", "app_updates")
        }
        return PendingIntent.getActivity(context, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun post(context: Context, id: Int, configure: NotificationCompat.Builder.() -> Unit) {
        if (!canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val b = NotificationCompat.Builder(context, SpectraApp.CHANNEL_UPDATES)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
        b.configure()
        nm.notify(id, b.build())
    }

    /** "Update available" with the update name and the first lines of the changelog. */
    fun available(context: Context, info: UpdateInfo) {
        val note = info.notes.firstOrNull()
        val summary = note?.body.orEmpty().lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .take(4).joinToString("\n") { it.removePrefix("- ").removePrefix("* ") }
        post(context, ID_AVAILABLE) {
            setContentTitle("Spectra v${info.version} is available")
            setContentText(info.title.ifBlank { "Tap to see what's new" })
            if (summary.isNotBlank()) setStyle(NotificationCompat.BigTextStyle().bigText(trText((if (info.title.isNotBlank()) info.title + "\n" else "") + summary)))
            setContentIntent(openScreen(context, ID_AVAILABLE))
        }
    }

    fun confirmInstall(context: Context, confirm: Intent) {
        val pi = PendingIntent.getActivity(context, ID_CONFIRM, confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        post(context, ID_CONFIRM) {
            setContentTitle("Spectra update is ready")
            setContentText("Tap to finish installing")
            setPriority(NotificationCompat.PRIORITY_HIGH)
            setContentIntent(pi)
        }
    }

    fun needsPermission(context: Context, info: UpdateInfo) = post(context, ID_PERMISSION) {
        setContentTitle("Allow Spectra to install updates")
        setContentText("v${info.version} is downloaded. Tap to grant permission and finish.")
        setContentIntent(openScreen(context, ID_PERMISSION))
    }

    fun failed(context: Context, message: String) = post(context, ID_FAILED) {
        setContentTitle("Spectra update failed")
        setContentText(message)
        setStyle(NotificationCompat.BigTextStyle().bigText(trText(message)))
        setContentIntent(openScreen(context, ID_FAILED))
    }

    fun updated(context: Context) {
        val v = SelfUpdater.installedVersionName(context)
        post(context, ID_UPDATED) {
            setContentTitle("Spectra updated to v$v")
            setContentText("Tap to see what's new")
            setContentIntent(openScreen(context, ID_UPDATED))
        }
    }
}
