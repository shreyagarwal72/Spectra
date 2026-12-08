// SPDX-License-Identifier: GPL-3.0-or-later
// Demo-mode command set follows AOSP SystemUI's demo mode (also used by SystemUI Tuner, MIT); see NOTICE.
package app.spectra.tweaker.features.systemsettings

import android.content.Context
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class DemoModeConfig(
    val clock: String = "1200",
    val batteryLevel: Int = 100,
    val plugged: Boolean = false,
    val powerSave: Boolean = false,
    val wifi: Boolean = true,
    val wifiLevel: Int = 4,
    val mobile: Boolean = true,
    val mobileLevel: Int = 4,
    val mobileType: String = "none",
    val airplane: Boolean = false,
    val noSim: Boolean = false,
    val showNotifications: Boolean = false,
    val barMode: String = "transparent",
    val hideStatusIcons: Boolean = true,
) {
    fun toJson(): String = JSONObject().apply {
        put("clock", clock); put("batteryLevel", batteryLevel); put("plugged", plugged); put("powerSave", powerSave)
        put("wifi", wifi); put("wifiLevel", wifiLevel); put("mobile", mobile); put("mobileLevel", mobileLevel)
        put("mobileType", mobileType); put("airplane", airplane); put("noSim", noSim)
        put("showNotifications", showNotifications); put("barMode", barMode); put("hideStatusIcons", hideStatusIcons)
    }.toString()

    companion object {
        val MOBILE_TYPES = listOf("none", "1x", "3g", "4g", "4g+", "5g", "5ge", "5g+", "e", "g", "h", "h+", "lte", "lte+", "dis", "not", "roam")
        val BAR_MODES = listOf("opaque", "translucent", "semi-transparent", "transparent", "warning")

        fun fromJson(raw: String): DemoModeConfig = runCatching {
            if (raw.isBlank()) return DemoModeConfig()
            val o = JSONObject(raw)
            val d = DemoModeConfig()
            DemoModeConfig(
                clock = o.optString("clock", d.clock),
                batteryLevel = o.optInt("batteryLevel", d.batteryLevel),
                plugged = o.optBoolean("plugged", d.plugged),
                powerSave = o.optBoolean("powerSave", d.powerSave),
                wifi = o.optBoolean("wifi", d.wifi),
                wifiLevel = o.optInt("wifiLevel", d.wifiLevel),
                mobile = o.optBoolean("mobile", d.mobile),
                mobileLevel = o.optInt("mobileLevel", d.mobileLevel),
                mobileType = o.optString("mobileType", d.mobileType),
                airplane = o.optBoolean("airplane", d.airplane),
                noSim = o.optBoolean("noSim", d.noSim),
                showNotifications = o.optBoolean("showNotifications", d.showNotifications),
                barMode = o.optString("barMode", d.barMode),
                hideStatusIcons = o.optBoolean("hideStatusIcons", d.hideStatusIcons),
            )
        }.getOrDefault(DemoModeConfig())
    }
}

/**
 * SystemUI demo mode: freezes the status bar into a clean, fixed look for screenshots.
 * The demo broadcast needs the shell's DUMP permission, so this always goes through
 * Shizuku, wireless ADB or root.
 */
object DemoModeController {
    private const val ACTION = "com.android.systemui.demo"
    @Volatile var active: Boolean = false
        private set

    suspend fun loadConfig(): DemoModeConfig =
        runCatching { DemoModeConfig.fromJson(AppPreferences.get(AppPreferences.DEMO_MODE_CONFIG_JSON, "").first()) }
            .getOrDefault(DemoModeConfig())

    suspend fun saveConfig(cfg: DemoModeConfig) = AppPreferences.set(AppPreferences.DEMO_MODE_CONFIG_JSON, cfg.toJson())

    private fun cmd(command: String, extras: List<Pair<String, String>> = emptyList()): String =
        buildString {
            append("am broadcast -a $ACTION -e command $command")
            extras.forEach { (k, v) -> append(" -e ").append(k).append(' ').append(v) }
        }

    private fun show(b: Boolean) = if (b) "show" else "hide"

    /** Builds the full command list for [cfg]. Inputs are validated so nothing user-typed reaches the shell raw. */
    fun commandsFor(cfg: DemoModeConfig): List<String> {
        val clock = cfg.clock.filter { it.isDigit() }.take(4).padStart(4, '0')
        val batt = cfg.batteryLevel.coerceIn(0, 100)
        val wifiLevel = cfg.wifiLevel.coerceIn(0, 4)
        val mobileLevel = cfg.mobileLevel.coerceIn(0, 4)
        val type = cfg.mobileType.takeIf { it in DemoModeConfig.MOBILE_TYPES } ?: "none"
        val bar = cfg.barMode.takeIf { it in DemoModeConfig.BAR_MODES } ?: "transparent"
        val list = mutableListOf(
            cmd("enter"),
            cmd("clock", listOf("hhmm" to clock)),
            cmd("battery", listOf("level" to "$batt", "plugged" to "${cfg.plugged}", "powersave" to "${cfg.powerSave}")),
            cmd("network", listOf("wifi" to show(cfg.wifi), "level" to "$wifiLevel", "fully" to "true")),
            cmd("network", listOf("mobile" to show(cfg.mobile), "datatype" to type, "level" to "$mobileLevel", "fully" to "true")),
            cmd("network", listOf("airplane" to show(cfg.airplane))),
            cmd("network", listOf("nosim" to show(cfg.noSim))),
            cmd("notifications", listOf("visible" to "${cfg.showNotifications}")),
            cmd("bars", listOf("mode" to bar)),
        )
        if (cfg.hideStatusIcons) list += cmd("status", listOf(
            "volume" to "hide", "bluetooth" to "hide", "location" to "hide", "alarm" to "hide", "zen" to "hide",
            "mute" to "hide", "speakerphone" to "hide", "cast" to "hide", "hotspot" to "hide", "sync" to "hide",
            "eri" to "hide", "tty" to "hide",
        ))
        return list
    }

    /** Turns demo mode on with [cfg]. Returns null on success or a human error. Never throws. */
    suspend fun enter(context: Context, cfg: DemoModeConfig): String? = withContext(Dispatchers.IO) {
        try {
            if (!SystemSettingsRepository.hasShell()) return@withContext "Needs Shizuku, wireless ADB or root"
            val allow = SystemSettingsRepository.write(SettingsNamespace.GLOBAL, "sysui_demo_allowed", "1", context)
            if (allow is SettingWriteResult.Blocked) return@withContext "Could not allow demo mode: ${allow.message}"
            val failed = commandsFor(cfg).count { SystemSettingsRepository.runShell(it)?.first != 0 }
            active = failed == 0
            if (failed == 0) null else "$failed demo commands failed; your SystemUI may not support all options"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.message ?: "Demo mode failed"
        }
    }

    suspend fun exit(): String? = withContext(Dispatchers.IO) {
        try {
            if (!SystemSettingsRepository.hasShell()) return@withContext "Needs Shizuku, wireless ADB or root"
            val ok = SystemSettingsRepository.runShell(cmd("exit"))?.first == 0
            if (ok) active = false
            if (ok) null else "Exit command failed"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.message ?: "Demo mode exit failed"
        }
    }
}
