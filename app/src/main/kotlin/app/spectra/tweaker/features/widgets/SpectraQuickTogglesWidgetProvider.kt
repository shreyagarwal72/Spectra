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
import app.spectra.tweaker.features.soundscapes.SoundscapesManager
import app.spectra.tweaker.shizuku.ShizukuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SpectraQuickTogglesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppPreferences.init(context)
                appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in listOf(ACTION_TOGGLE_TORCH, ACTION_TOGGLE_DND, ACTION_TOGGLE_SOUNDSCAPES)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppPreferences.init(context)
                when (action) {
                    ACTION_TOGGLE_TORCH -> {
                        val cur = AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false).first()
                        AppPreferences.set(AppPreferences.SHAKE_TORCH_ENABLED, !cur)
                    }
                    ACTION_TOGGLE_DND -> {
                        val cur = AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false).first()
                        AppPreferences.set(AppPreferences.FLIP_DND_ENABLED, !cur)
                    }
                    ACTION_TOGGLE_SOUNDSCAPES -> {
                        if (SoundscapesManager.isPlaying.value) SoundscapesManager.stop()
                        else SoundscapesManager.start(SoundscapesManager.currentMode.value)
                    }
                }
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, SpectraQuickTogglesWidgetProvider::class.java))
                ids.forEach { updateWidget(context, mgr, it) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION_TOGGLE_TORCH = "app.spectra.tweaker.WIDGET_TOGGLE_TORCH"
        private const val ACTION_TOGGLE_DND = "app.spectra.tweaker.WIDGET_TOGGLE_DND"
        private const val ACTION_TOGGLE_SOUNDSCAPES = "app.spectra.tweaker.WIDGET_TOGGLE_SOUNDSCAPES"

        suspend fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val torchOn = AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false).first()
            val dndOn = AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false).first()
            val soundOn = SoundscapesManager.isPlaying.value
            val shizukuReady = ShizukuManager.isReady()

            val views = RemoteViews(context.packageName, R.layout.widget_spectra_toggles).apply {
                setTextViewText(R.id.widget_shizuku_pill, if (shizukuReady) "Shizuku Ready" else "Shizuku Off")
                setInt(
                    R.id.widget_shizuku_pill,
                    "setBackgroundResource",
                    if (shizukuReady) R.drawable.widget_m3e_pill_active else R.drawable.widget_m3e_pill
                )

                setTextViewText(R.id.txt_torch_state, if (torchOn) "Active" else "Off")
                setInt(
                    R.id.btn_torch,
                    "setBackgroundResource",
                    if (torchOn) R.drawable.widget_m3e_pill_active else R.drawable.widget_m3e_pill
                )

                setTextViewText(R.id.txt_dnd_state, if (dndOn) "Active" else "Off")
                setInt(
                    R.id.btn_dnd,
                    "setBackgroundResource",
                    if (dndOn) R.drawable.widget_m3e_pill_active else R.drawable.widget_m3e_pill
                )

                setTextViewText(R.id.txt_sound_state, if (soundOn) "Playing" else "Paused")
                setInt(
                    R.id.btn_soundscapes,
                    "setBackgroundResource",
                    if (soundOn) R.drawable.widget_m3e_pill_active else R.drawable.widget_m3e_pill
                )

                setOnClickPendingIntent(R.id.btn_torch, actionPendingIntent(context, ACTION_TOGGLE_TORCH, 101))
                setOnClickPendingIntent(R.id.btn_dnd, actionPendingIntent(context, ACTION_TOGGLE_DND, 102))
                setOnClickPendingIntent(R.id.btn_soundscapes, actionPendingIntent(context, ACTION_TOGGLE_SOUNDSCAPES, 103))

                val openApp = PendingIntent.getActivity(
                    context,
                    100,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, openApp)
            }
            mgr.updateAppWidget(widgetId, views)
        }

        private fun actionPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, SpectraQuickTogglesWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
