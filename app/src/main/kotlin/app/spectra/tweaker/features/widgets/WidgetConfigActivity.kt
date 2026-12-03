// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import app.spectra.tweaker.ui.screens.WidgetSettingsContent

/** Opened by the launcher when a widget is reconfigured. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Only widgets that belong to Spectra can be edited.
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider
        if (provider == null || provider.packageName != packageName) {
            finish()
            return
        }
        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        val kind = WidgetKind.entries.firstOrNull { it.receiver.name == provider.className }
        setContent {
            SpectraExpressiveTheme {
                WidgetSettingsContent(widgetId = widgetId, widgetKind = kind, onBack = { finish() })
            }
        }
    }
}
