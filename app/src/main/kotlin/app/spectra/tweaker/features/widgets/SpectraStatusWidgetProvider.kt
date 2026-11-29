// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.RemoteViews
import android.widget.Toast
import app.spectra.tweaker.MainActivity
import app.spectra.tweaker.R
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SpectraStatusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_TRIM_CACHE) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val ok = ShizukuManager.isReady() && ShizukuProcessHelper.runCommand("pm trim-caches 999G")
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        if (ok) "App caches trimmed" else "Shizuku required to trim caches",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, SpectraStatusWidgetProvider::class.java))
                ids.forEach { updateWidget(context, mgr, it) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION_TRIM_CACHE = "app.spectra.tweaker.WIDGET_TRIM_CACHE"

        fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val battIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = battIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = battIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
            val tempC = (battIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
            val status = battIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val shizukuText = if (ShizukuManager.isReady()) "Shizuku Ready" else "Shizuku Off"

            val views = RemoteViews(context.packageName, R.layout.widget_spectra_status).apply {
                setTextViewText(
                    R.id.status_battery_title,
                    if (pct >= 0) "Battery $pct% ${if (charging) "⚡" else ""}" else "Spectra Status"
                )
                setTextViewText(
                    R.id.status_subtitle,
                    "${"%.1f".format(tempC)}°C • $shizukuText"
                )

                val openApp = PendingIntent.getActivity(
                    context,
                    200,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.status_widget_root, openApp)

                val trimPi = PendingIntent.getBroadcast(
                    context,
                    201,
                    Intent(context, SpectraStatusWidgetProvider::class.java).apply {
                        action = ACTION_TRIM_CACHE
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.btn_trim_cache, trimPi)
            }
            mgr.updateAppWidget(widgetId, views)
        }
    }
}
