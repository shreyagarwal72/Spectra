// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.widgets

import app.spectra.tweaker.utils.SpectraSounds
import android.content.Context
import android.widget.Toast
import androidx.glance.GlanceId
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.appfreezer.AppFreezerHelper
import app.spectra.tweaker.features.privatedns.PrivateDnsSwitcher
import app.spectra.tweaker.features.soundscapes.SoundscapeMode
import app.spectra.tweaker.features.soundscapes.SoundscapesManager
import app.spectra.tweaker.services.SpectraForegroundService
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val COMMAND = ActionParameters.Key<String>("command")
private val ARGUMENT = ActionParameters.Key<String>("argument")

fun widgetAction(command: String, argument: String = ""): Action =
    actionRunCallback<WidgetActionCallback>(actionParametersOf(COMMAND to command, ARGUMENT to argument))

class WidgetActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val command = parameters[COMMAND] ?: return
        try {
            withContext(Dispatchers.IO) { run(context, glanceId, command, parameters[ARGUMENT].orEmpty()) }
        } catch (t: Throwable) {
            SpectraLog.w("WidgetAction", "Action $command failed", t)
        }
        WidgetRefresher.refreshAll(context)
    }

    private suspend fun run(context: Context, glanceId: GlanceId, command: String, argument: String) {
        when (command) {
            "torch" -> flip(context, AppPreferences.SHAKE_TORCH_ENABLED)
            "dnd" -> flip(context, AppPreferences.FLIP_DND_ENABLED)
            "sound" -> if (SoundscapesManager.isPlaying.value) SoundscapesManager.stop() else SoundscapesManager.start()
            "mode" -> SoundscapeMode.entries.firstOrNull { it.name == argument }?.let { SoundscapesManager.start(it) }
            "dns" -> PrivateDnsSwitcher.advance(context)
            "trim" -> {
                val ok = shizukuReady() && ShizukuProcessHelper.runCommand("pm trim-caches 999G")
                toast(context, if (ok) "App caches trimmed" else "Shizuku required to trim caches")
            }
            "freeze" -> {
                val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
                val apps = WidgetConfigStore.load(context, widgetId).freezerApps
                when {
                    apps.isEmpty() -> toast(context, "Choose apps in widget settings first")
                    !shizukuReady() -> toast(context, "Shizuku required to stop apps")
                    else -> {
                        val stopped = apps.count { AppFreezerHelper.freezeApp(it) }
                        toast(context, "Stopped $stopped of ${apps.size} apps")
                    }
                }
            }
        }
    }

    private suspend fun flip(context: Context, key: androidx.datastore.preferences.core.Preferences.Key<Boolean>) {
        AppPreferences.set(key, !AppPreferences.get(key, false).first())
        // The service applies the preference; it may not be running yet.
        runCatching { SpectraForegroundService.start(context) }
    }

    /** Shizuku's binder can arrive a moment after a cold process start. */
    private suspend fun shizukuReady(): Boolean {
        repeat(10) {
            if (ShizukuManager.isReady()) return true
            delay(100)
        }
        return false
    }

    private suspend fun toast(context: Context, text: String) = withContext(Dispatchers.Main) {
        SpectraSounds.toastText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
    }
}
