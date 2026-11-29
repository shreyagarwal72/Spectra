// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.spectra.tweaker.MainActivity
import app.spectra.tweaker.R
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.privatedns.PrivateDnsHelper
import app.spectra.tweaker.features.privatedns.PrivateDnsMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SpectraPrivateDnsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_TOGGLE_DNS) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppPreferences.init(context)
                val cur = PrivateDnsHelper.readState(context)
                if (cur.mode == PrivateDnsMode.HOSTNAME) {
                    PrivateDnsHelper.applyMode(context, PrivateDnsMode.AUTOMATIC)
                } else {
                    val target = cur.hostname.ifBlank {
                        AppPreferences.get(AppPreferences.PRIVATE_DNS_HOSTNAME, "dns.adguard-dns.com").first()
                    }
                    PrivateDnsHelper.applyHostname(context, target)
                }
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, SpectraPrivateDnsWidgetProvider::class.java))
                ids.forEach { updateWidget(context, mgr, it) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION_TOGGLE_DNS = "app.spectra.tweaker.WIDGET_TOGGLE_DNS"

        fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val state = PrivateDnsHelper.readState(context)
            val isOn = state.mode == PrivateDnsMode.HOSTNAME

            val views = RemoteViews(context.packageName, R.layout.widget_spectra_dns).apply {
                setTextViewText(R.id.dns_widget_host, if (isOn) state.hostname else state.mode.label)
                setTextViewText(R.id.btn_dns_toggle, if (isOn) "On" else "Auto")
                setInt(
                    R.id.btn_dns_toggle,
                    "setBackgroundResource",
                    if (isOn) R.drawable.widget_m3e_pill_active else R.drawable.widget_m3e_pill
                )

                val openApp = PendingIntent.getActivity(
                    context,
                    300,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.dns_widget_root, openApp)

                val togglePi = PendingIntent.getBroadcast(
                    context,
                    301,
                    Intent(context, SpectraPrivateDnsWidgetProvider::class.java).apply {
                        action = ACTION_TOGGLE_DNS
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.btn_dns_toggle, togglePi)
            }
            mgr.updateAppWidget(widgetId, views)
        }
    }
}
