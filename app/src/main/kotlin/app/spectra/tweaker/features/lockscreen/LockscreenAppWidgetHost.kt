// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.lockscreen

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.ViewGroup
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages Spectra's [AppWidgetHost] for hosting real Android home-screen widgets
 * inside the Lock Screen Widget Frame and Side Widget Drawer.
 */
object LockscreenAppWidgetHost {
    private const val HOST_ID = 0x53504C57 // "SPLW"
    @Volatile private var host: AppWidgetHost? = null
    @Volatile private var listening = false
    private val viewCache = ConcurrentHashMap<Int, AppWidgetHostView>()

    fun getHost(context: Context): AppWidgetHost {
        return host ?: synchronized(this) {
            host ?: AppWidgetHost(context.applicationContext, HOST_ID).also { host = it }
        }
    }

    fun startListening(context: Context) {
        if (listening) return
        runCatching {
            getHost(context).startListening()
            listening = true
        }
    }

    fun stopListening(context: Context) {
        if (!listening) return
        runCatching {
            getHost(context).stopListening()
        }
        listening = false
    }

    fun allocateId(context: Context): Int = getHost(context).allocateAppWidgetId()

    fun deleteId(context: Context, appWidgetId: Int) {
        if (appWidgetId < 0) return
        viewCache.remove(appWidgetId)
        runCatching { getHost(context).deleteAppWidgetId(appWidgetId) }
    }

    fun findProvider(context: Context, providerFlat: String): AppWidgetProviderInfo? {
        val cn = ComponentName.unflattenFromString(providerFlat) ?: return null
        val awm = AppWidgetManager.getInstance(context)
        return awm.installedProviders.firstOrNull { it.provider == cn }
    }

    fun getOrCreateView(
        context: Context,
        appWidgetId: Int,
        providerFlat: String,
        widthDp: Int,
        heightDp: Int,
    ): AppWidgetHostView? {
        if (appWidgetId < 0) return null
        val awm = AppWidgetManager.getInstance(context)
        val info = awm.getAppWidgetInfo(appWidgetId) ?: findProvider(context, providerFlat) ?: return null
        val cached = viewCache[appWidgetId]
        val view = cached ?: runCatching {
            getHost(context).createView(context.applicationContext, appWidgetId, info)
        }.getOrNull()?.also { v ->
            v.setPadding(0, 0, 0, 0)
            viewCache[appWidgetId] = v
        } ?: return null

        // Detach from any previous parent before re-attaching to a new Compose AndroidView
        (view.parent as? ViewGroup)?.removeView(view)
        runCatching {
            val opts = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
            }
            view.updateAppWidgetOptions(opts)
        }
        return view
    }
}
