// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import app.spectra.tweaker.R
import app.spectra.tweaker.features.soundscapes.SoundscapeMode

class QuickTogglesWidget : SpectraGlanceWidget() {
    @Composable
    override fun WidgetScope.Content() {
        val size = LocalSize.current
        if (config.showHeader && size.height >= 110.dp) {
            Row(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Label("Spectra", size = 14, bold = true, modifier = GlanceModifier.defaultWeight())
                if (config.showShizuku) {
                    Label(if (state.shizuku) "Shizuku ready" else "Shizuku off", size = 11, color = colors.muted)
                }
            }
        }
        // 2x2 shows a grid of two columns, wider widgets a single row.
        val perRow = if (size.width < 220.dp && size.height >= 110.dp) 2 else 4
        config.toggles.chunked(perRow).forEach { row ->
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                row.forEach { toggle ->
                    val cell = GlanceModifier.defaultWeight()
                    when (toggle) {
                        WidgetToggle.TORCH -> ShapeButton(R.drawable.widget_ic_torch, toggle.label, state.torch, widgetAction("torch"), modifier = cell)
                        WidgetToggle.DND -> ShapeButton(R.drawable.widget_ic_dnd, toggle.label, state.dnd, widgetAction("dnd"), modifier = cell)
                        WidgetToggle.SOUND -> ShapeButton(R.drawable.widget_ic_sound, toggle.label, state.playing, widgetAction("sound"), modifier = cell)
                        WidgetToggle.DNS -> ShapeButton(R.drawable.widget_ic_dns, toggle.label, state.dnsOn, widgetAction("dns"), modifier = cell)
                    }
                }
            }
        }
    }
}

class StatusWidget : SpectraGlanceWidget() {
    @Composable
    override fun WidgetScope.Content() {
        val details = listOfNotNull(
            "%.1f°C".format(state.temperature).takeIf { config.showTemperature },
            (if (state.shizuku) "Shizuku ready" else "Shizuku off").takeIf { config.showShizuku },
        ).joinToString(" • ")
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Label("${state.battery}%" + if (state.charging) " ⚡" else "", size = 24, bold = true)
                if (details.isNotEmpty()) Label(details, color = colors.muted)
            }
            ShapeButton(R.drawable.widget_ic_clean, "Clean", true, widgetAction("trim"))
        }
    }
}

class PrivateDnsWidget : SpectraGlanceWidget() {
    @Composable
    override fun WidgetScope.Content() {
        val width = LocalSize.current.width
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (width >= 140.dp) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    if (config.showHeader) Label("Private DNS", size = 13, bold = true)
                    Label(state.dnsText, size = 11, color = colors.muted)
                }
                ShapeButton(R.drawable.widget_ic_dns, if (state.dnsOn) "On" else "Off", state.dnsOn, widgetAction("dns"))
            } else {
                ShapeButton(R.drawable.widget_ic_dns, "DNS", state.dnsOn, widgetAction("dns"), modifier = GlanceModifier.defaultWeight())
            }
        }
    }
}

class SoundscapesWidget : SpectraGlanceWidget() {
    @Composable
    override fun WidgetScope.Content() {
        val height = LocalSize.current.height
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                if (config.showHeader) Label("Soundscapes", size = 11, color = colors.muted)
                Label(state.mode.label, size = 15, bold = true)
            }
            ShapeButton(
                if (state.playing) R.drawable.widget_ic_pause else R.drawable.widget_ic_play,
                if (state.playing) "Pause" else "Play",
                state.playing,
                widgetAction("sound"),
            )
        }
        if (height >= 120.dp) {
            Spacer(GlanceModifier.height(8.dp))
            SoundscapeMode.entries.chunked(3).forEach { row ->
                Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp)) {
                    row.forEach { mode ->
                        Chip(mode.label.substringBeforeLast(' '), mode == state.mode, widgetAction("mode", mode.name), GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetScope.Chip(text: String, selected: Boolean, action: androidx.glance.action.Action, modifier: GlanceModifier) {
    Box(modifier = modifier.padding(horizontal = 2.dp).clickable(action), contentAlignment = Alignment.Center) {
        Label(
            text = if (selected) "● $text" else text,
            size = 11,
            color = if (selected) colors.onSurface else colors.muted,
            bold = selected,
            modifier = GlanceModifier.padding(vertical = 6.dp),
        )
    }
}

/** White arc on transparent, so Glance can tint it correctly for day and night. */
private fun ringBitmap(fraction: Float): Bitmap {
    val px = 240
    val stroke = 22f
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
        color = android.graphics.Color.WHITE
    }
    val inset = stroke / 2
    Canvas(bitmap).drawArc(inset, inset, px - inset, px - inset, -90f, 360f * fraction.coerceIn(0f, 1f), false, paint)
    return bitmap
}

class BatteryWidget : SpectraGlanceWidget() {
    @Composable
    override fun WidgetScope.Content() {
        val size = LocalSize.current
        val footer = size.height >= 140.dp
        val ring = (min(size.width, size.height) - if (footer) 56.dp else 24.dp).coerceAtLeast(56.dp)
        Box(modifier = GlanceModifier.size(ring), contentAlignment = Alignment.Center) {
            Image(ImageProvider(ringBitmap(1f)), null, GlanceModifier.size(ring), colorFilter = ColorFilter.tint(colors.off))
            Image(ImageProvider(ringBitmap(state.battery / 100f)), null, GlanceModifier.size(ring), colorFilter = ColorFilter.tint(colors.on))
            Label("${state.battery}%", size = 20, bold = true)
        }
        if (footer) {
            val details = listOfNotNull(
                "%.1f°C".format(state.temperature).takeIf { config.showTemperature },
                "Limit ${state.chargeLimit}%".takeIf { config.showChargeLimit },
                "Charging".takeIf { state.charging },
            ).joinToString(" • ")
            Label(details, size = 11, color = colors.muted, modifier = GlanceModifier.padding(top = 4.dp))
        }
    }
}

class FreezerWidget : SpectraGlanceWidget() {
    @Composable
    override fun WidgetScope.Content() {
        val pm = context.packageManager
        val size = LocalSize.current
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                if (config.showHeader) Label("App Freezer", size = 13, bold = true)
                Label("${config.freezerApps.size} apps selected", size = 11, color = colors.muted)
            }
            ShapeButton(R.drawable.widget_ic_freeze, "Stop all", true, widgetAction("freeze"))
        }
        if (size.height >= 110.dp) {
            Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp)) {
                config.freezerApps.take((size.width.value / 52).toInt().coerceIn(1, 6)).forEach { pkg ->
                    val launch = pm.getLaunchIntentForPackage(pkg)
                    val icon = runCatching { pm.getApplicationIcon(pkg).toBitmapSized(96) }.getOrNull()
                    if (launch != null && icon != null) {
                        Image(
                            provider = ImageProvider(icon),
                            contentDescription = pkg,
                            modifier = GlanceModifier.size(40.dp).clickable(actionStartActivity(launch)),
                        )
                        Spacer(GlanceModifier.width(8.dp))
                    }
                }
            }
        }
    }
}

private fun android.graphics.drawable.Drawable.toBitmapSized(px: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    setBounds(0, 0, px, px)
    draw(Canvas(bitmap))
    return bitmap
}

data class LauncherTool(val route: String, val label: String, val icon: Int)

val LauncherTools = listOf(
    LauncherTool("private_dns", "DNS", R.drawable.widget_ic_dns),
    LauncherTool("app_freezer", "Freezer", R.drawable.widget_ic_freeze),
    LauncherTool("cache_cleaner", "Cleaner", R.drawable.widget_ic_clean),
    LauncherTool("task_manager", "Tasks", R.drawable.widget_ic_tasks),
    LauncherTool("terminal", "Terminal", R.drawable.widget_ic_terminal),
    LauncherTool("focus_soundscapes", "Sounds", R.drawable.widget_ic_sound),
    LauncherTool("battery_health", "Battery", R.drawable.widget_ic_battery),
    LauncherTool("shake_torch", "Torch", R.drawable.widget_ic_torch),
    LauncherTool("flip_to_dnd", "DND", R.drawable.widget_ic_dnd),
)

class LauncherWidget : SpectraGlanceWidget() {
    @Composable
    override fun WidgetScope.Content() {
        if (config.showHeader && LocalSize.current.height >= 140.dp) {
            Label("Spectra tools", size = 13, bold = true, modifier = GlanceModifier.padding(bottom = 6.dp))
        }
        config.launcherRoutes.mapNotNull { route -> LauncherTools.firstOrNull { it.route == route } }
            .take(8)
            .chunked(4)
            .forEach { row ->
                Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    row.forEach {
                        ShapeButton(it.icon, it.label, true, openSpectra(context, it.route), modifier = GlanceModifier.defaultWeight())
                    }
                }
            }
    }
}

// Receiver class names of the first three are unchanged so widgets already on home screens survive.
class SpectraQuickTogglesWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickTogglesWidget()
}
class SpectraStatusWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatusWidget()
}
class SpectraPrivateDnsWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PrivateDnsWidget()
}
class SpectraSoundscapesWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SoundscapesWidget()
}
class SpectraBatteryWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryWidget()
}
class SpectraFreezerWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FreezerWidget()
}
class SpectraLauncherWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LauncherWidget()
}
