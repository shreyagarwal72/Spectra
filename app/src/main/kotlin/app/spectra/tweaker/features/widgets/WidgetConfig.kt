// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.widgets

import android.content.Context
import com.google.gson.Gson

enum class WidgetKind(val title: String, val receiver: Class<*>) {
    TOGGLES("Quick Toggles", SpectraQuickTogglesWidgetProvider::class.java),
    STATUS("Status & Cache", SpectraStatusWidgetProvider::class.java),
    DNS("Private DNS", SpectraPrivateDnsWidgetProvider::class.java),
    SOUNDSCAPES("Soundscapes", SpectraSoundscapesWidgetProvider::class.java),
    BATTERY("Battery Ring", SpectraBatteryWidgetProvider::class.java),
    FREEZER("App Freezer", SpectraFreezerWidgetProvider::class.java),
    LAUNCHER("Tool Launcher", SpectraLauncherWidgetProvider::class.java),
}

enum class WidgetColorSource(val label: String) { SYSTEM("Material You"), APP("App theme"), CUSTOM("Custom") }
enum class WidgetDarkMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }
enum class WidgetShape(val label: String) { PILL("Pill"), SQUIRCLE("Squircle"), COOKIE("Cookie"), FLOWER("Flower"), CLOVER("Clover"), GEM("Gem") }

enum class WidgetToggle(val label: String) { TORCH("Torch"), DND("Flip DND"), SOUND("Sound"), DNS("DNS") }

/** Everything a user can change. One global copy, plus optional per-widget overrides. */
data class WidgetConfig(
    val colorSource: WidgetColorSource = WidgetColorSource.SYSTEM,
    val customHex: String = "#6750A4",
    val darkMode: WidgetDarkMode = WidgetDarkMode.SYSTEM,
    val amoled: Boolean = false,
    val opacity: Float = 1f,
    val cornerRadius: Int = 28,
    val shape: WidgetShape = WidgetShape.SQUIRCLE,
    val compact: Boolean = false,
    val showHeader: Boolean = true,
    val showLabels: Boolean = true,
    val textScale: Float = 1f,
    val openAppOnTap: Boolean = true,
    val toggles: List<WidgetToggle> = listOf(WidgetToggle.TORCH, WidgetToggle.DND, WidgetToggle.SOUND),
    val showTemperature: Boolean = true,
    val showShizuku: Boolean = true,
    val showChargeLimit: Boolean = true,
    val launcherRoutes: List<String> = listOf("private_dns", "app_freezer", "task_manager", "terminal"),
    val freezerApps: List<String> = emptyList(),
)

object WidgetConfigStore {
    private const val FILE = "spectra_widgets"
    private const val GLOBAL = "global"
    private const val REFRESH = "refresh_minutes"
    private val gson = Gson()

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private fun key(widgetId: Int?) = if (widgetId == null) GLOBAL else "widget_$widgetId"

    fun hasOverride(context: Context, widgetId: Int): Boolean = prefs(context).contains(key(widgetId))

    fun load(context: Context, widgetId: Int? = null): WidgetConfig {
        val p = prefs(context)
        val json = p.getString(key(widgetId), null) ?: p.getString(GLOBAL, null) ?: return WidgetConfig()
        // Gson skips Kotlin defaults, so merge the saved fields over a default instance.
        return runCatching {
            val merged = gson.toJsonTree(WidgetConfig()).asJsonObject
            gson.fromJson(json, com.google.gson.JsonObject::class.java).entrySet()
                .forEach { merged.add(it.key, it.value) }
            gson.fromJson(merged, WidgetConfig::class.java)
        }.getOrDefault(WidgetConfig())
    }

    fun save(context: Context, config: WidgetConfig, widgetId: Int? = null) {
        prefs(context).edit().putString(key(widgetId), gson.toJson(config)).apply()
    }

    fun reset(context: Context, widgetId: Int? = null) {
        prefs(context).edit().remove(key(widgetId)).apply()
    }

    fun refreshMinutes(context: Context): Int = prefs(context).getInt(REFRESH, 30)
    fun setRefreshMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(REFRESH, minutes).apply()
    }
}
