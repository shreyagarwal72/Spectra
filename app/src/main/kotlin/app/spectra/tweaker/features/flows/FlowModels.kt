// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Events that can start a flow. [intentAction] is null for callback/listener-driven triggers. */
enum class FlowTrigger(
    val label: String,
    val category: String,
    val intentAction: String? = null,
    val paramHint: String? = null,
) {
    // Power & Battery
    CHARGER_CONNECTED("Charger connected", "Power", "android.intent.action.ACTION_POWER_CONNECTED"),
    CHARGER_DISCONNECTED("Charger disconnected", "Power", "android.intent.action.ACTION_POWER_DISCONNECTED"),
    BATTERY_LOW("Battery low", "Power", "android.intent.action.BATTERY_LOW"),
    BATTERY_OKAY("Battery okay again", "Power", "android.intent.action.BATTERY_OKAY"),
    BATTERY_LEVEL_BELOW("Battery drops below %", "Power", "android.intent.action.BATTERY_CHANGED", "Percent (1-99), e.g. 20"),
    BATTERY_LEVEL_ABOVE("Battery reaches above %", "Power", "android.intent.action.BATTERY_CHANGED", "Percent (1-100), e.g. 80"),

    // Screen & Device
    SCREEN_ON("Screen turns on", "Device", "android.intent.action.SCREEN_ON"),
    SCREEN_OFF("Screen turns off", "Device", "android.intent.action.SCREEN_OFF"),
    DEVICE_UNLOCKED("Device unlocked", "Device", "android.intent.action.USER_PRESENT"),
    AIRPLANE_MODE_CHANGED("Airplane mode toggled", "Connectivity", "android.intent.action.AIRPLANE_MODE"),

    // Connectivity
    WIFI_CONNECTED("Wi-Fi connected", "Connectivity", paramHint = "Optional SSID filter (blank = any)"),
    WIFI_DISCONNECTED("Wi-Fi disconnected", "Connectivity"),
    BLUETOOTH_CONNECTED("Bluetooth device connected", "Connectivity", "android.bluetooth.device.action.ACL_CONNECTED"),
    BLUETOOTH_DISCONNECTED("Bluetooth device disconnected", "Connectivity", "android.bluetooth.device.action.ACL_DISCONNECTED"),

    // Audio
    HEADSET_PLUGGED("Wired headset plugged in", "Audio", "android.intent.action.HEADSET_PLUG"),
    HEADSET_UNPLUGGED("Wired headset unplugged", "Audio", "android.intent.action.HEADSET_PLUG"),
    RINGER_CHANGED("Ringer mode changed", "Audio", "android.media.RINGER_MODE_CHANGED"),

    // Apps, Notifications & Time
    APP_OPENED("App opened", "Apps & Time", paramHint = "Package name filter (blank = any)"),
    NOTIFICATION_POSTED("Notification received", "Apps & Time", paramHint = "Package or keyword (blank = any)"),
    TIME_TICK("Time of day (HH:MM)", "Apps & Time", "android.intent.action.TIME_TICK", "24h time, e.g. 22:30"),
    NFC_TAG_SCANNED("NFC tag scanned", "NFC & Tags", paramHint = "Tag UID or NDEF payload (blank = any)"),
    DEVICE_BOOTED("Device booted", "Device", "android.intent.action.BOOT_COMPLETED"),
    USB_CONNECTED("USB / OTG connected", "Connectivity", "android.hardware.usb.action.USB_DEVICE_ATTACHED"),
    USB_DISCONNECTED("USB / OTG disconnected", "Connectivity", "android.hardware.usb.action.USB_DEVICE_DETACHED"),
    HOTSPOT_ENABLED("Hotspot turned on", "Connectivity"),
    HOTSPOT_DISABLED("Hotspot turned off", "Connectivity"),
    VPN_CONNECTED("VPN connected", "Connectivity"),
    VPN_DISCONNECTED("VPN disconnected", "Connectivity"),
    SHAKE_DETECTED("Phone shaken", "Sensors"),
    PROXIMITY_WAVE("Proximity sensor waved", "Sensors"),
    FLIP_FACE_DOWN("Flipped face down", "Sensors"),
    BATTERY_TEMP_ABOVE("Battery temp above °C", "Power", paramHint = "Celsius, e.g. 40"),
    APP_CLOSED("App closed", "Apps & Time", paramHint = "Package name filter"),
    APP_INSTALLED("App installed", "Apps & Time", "android.intent.action.PACKAGE_ADDED"),
    APP_UNINSTALLED("App uninstalled", "Apps & Time", "android.intent.action.PACKAGE_REMOVED"),
    CUSTOM_INTENT("Custom broadcast intent", "Scripting", paramHint = "Intent action string"),
    QS_TILE_CLICKED("Quick Settings tile clicked", "Apps & Time", paramHint = "Tile label or ID"),
    BACK_TAP("Back Tap gesture", "Gestures"),
    TWIST_GESTURE("Twist gesture", "Gestures"),
    FLIP_TO_DND("Flip-to-DND gesture", "Gestures"),
    WRONG_UNLOCK_ATTEMPT("Wrong unlock attempt", "Security"),
    CHARGE_LIMIT_REACHED("Charge limit reached", "Power"),
    SIM_CHANGED("SIM card changed", "Connectivity"),
    GEOFENCE_ENTER("Entered geofence", "Location", paramHint = "Geofence name"),
    GEOFENCE_EXIT("Exited geofence", "Location", paramHint = "Geofence name"),
    EXACT_TIME("Exact time of day", "Apps & Time", paramHint = "HH:MM|MON,TUE,..."),
    EVERY_N_MINUTES("Every N minutes", "Apps & Time", paramHint = "Interval in minutes"),
    BT_DEVICE_NAME("Bluetooth device by name", "Connectivity", paramHint = "Device name filter"),
    CHARGER_TYPE_CHANGED("Charger type changed", "Power", paramHint = "AC, USB, or WIRELESS"),
    MEDIA_STARTED("Media playback started", "Audio"),
    MEDIA_STOPPED("Media playback stopped", "Audio"),
    CELL_NETWORK_CHANGED("Cell network type changed", "Connectivity", paramHint = "5G, 4G, 3G, etc."),
    MANUAL_ONLY("Manual / Shortcut only", "Apps & Time");

    companion object {
        fun fromName(name: String?): FlowTrigger? = entries.firstOrNull { it.name == name }
    }
}

/** Optional AND-gates evaluated before executing a flow's steps. */
enum class FlowConditionType(
    val label: String,
    val paramHint: String? = null,
) {
    BATTERY_BELOW("Battery below %", "Percent (1-100), e.g. 30"),
    BATTERY_ABOVE("Battery at or above %", "Percent (0-100), e.g. 80"),
    IS_CHARGING("Device is charging"),
    NOT_CHARGING("Device is not charging"),
    TIME_BETWEEN("Time between (HH:MM-HH:MM)", "e.g. 22:00-07:00"),
    WIFI_IS_CONNECTED("Wi-Fi is connected"),
    WIFI_SSID_EQUALS("Wi-Fi SSID equals", "Network name (SSID)"),
    SCREEN_IS_ON("Screen is on"),
    HEADSET_IS_PLUGGED("Headset is plugged in"),
    DARK_MODE_IS_ON("Dark theme is on"),
    SHIZUKU_READY("Shizuku / ADB is ready"),
    FOREGROUND_APP_IS("Foreground app is", "Package name"),
    BLUETOOTH_IS_CONNECTED("Bluetooth is connected"),
    AIRPLANE_MODE_IS_ON("Airplane mode is on"),
    BATTERY_SAVER_IS_ON("Battery saver is on"),
    NFC_IS_ENABLED("NFC is enabled"),
    DAY_OF_WEEK_IS("Day of week is", "e.g. MON,TUE,WED"),
    VAR_EQUALS("Variable equals", "name=value"),
    VAR_CONTAINS("Variable contains", "name=substring"),
    APP_IS_FROZEN("App is frozen", "Package name"),
    IN_GEOFENCE("Inside geofence", "Geofence name"),
    CHARGER_TYPE_IS("Charger type is", "AC, USB, or WIRELESS"),
    SCREEN_IS_LOCKED("Screen is locked"),
    MEDIA_IS_PLAYING("Media is playing"),
    APP_IS_RUNNING("App is running", "Package name");

    companion object {
        fun fromName(name: String?): FlowConditionType? = entries.firstOrNull { it.name == name }
    }
}

data class FlowCondition(
    val type: FlowConditionType,
    val param: String = "",
)

/** Actions that a flow step can execute without root. */
enum class FlowAction(
    val label: String,
    val category: String,
    val paramHint: String? = null,
) {
    // Connectivity & System (Shizuku/ADB + Android APIs)
    WIFI_ON("Turn Wi-Fi on (Shizuku)", "Connectivity"),
    WIFI_OFF("Turn Wi-Fi off (Shizuku)", "Connectivity"),
    DATA_ON("Turn Mobile Data on (Shizuku)", "Connectivity"),
    DATA_OFF("Turn Mobile Data off (Shizuku)", "Connectivity"),
    BLUETOOTH_ON("Turn Bluetooth on (Shizuku)", "Connectivity"),
    BLUETOOTH_OFF("Turn Bluetooth off (Shizuku)", "Connectivity"),
    NFC_ON("Turn NFC on (Shizuku)", "Connectivity"),
    NFC_OFF("Turn NFC off (Shizuku)", "Connectivity"),
    AIRPLANE_ON("Airplane mode on (Shizuku)", "Connectivity"),
    AIRPLANE_OFF("Airplane mode off (Shizuku)", "Connectivity"),

    // Display & System Modes
    DARK_MODE_ON("Dark theme on (Shizuku)", "Display"),
    DARK_MODE_OFF("Dark theme off (Shizuku)", "Display"),
    SAVER_ON("Battery Saver on (Shizuku)", "Display"),
    SAVER_OFF("Battery Saver off (Shizuku)", "Display"),
    ROTATE_ON("Auto-rotate on", "Display"),
    ROTATE_OFF("Auto-rotate off", "Display"),
    NIGHT_LIGHT_ON("Night Light on", "Display"),
    NIGHT_LIGHT_OFF("Night Light off", "Display"),
    EXTRA_DIM_ON("Extra dim on", "Display"),
    EXTRA_DIM_OFF("Extra dim off", "Display"),
    BRIGHTNESS_SET("Set brightness %", "Display", "Percent (0-100)"),
    AUTO_BRIGHTNESS_ON("Adaptive brightness on", "Display"),
    AUTO_BRIGHTNESS_OFF("Adaptive brightness off", "Display"),
    TORCH_ON("Turn flashlight on", "Display"),
    TORCH_OFF("Turn flashlight off", "Display"),

    // Audio & Media
    RINGER_NORMAL("Ringer: sound", "Audio & Media"),
    RINGER_VIBRATE("Ringer: vibrate", "Audio & Media"),
    RINGER_SILENT("Ringer: silent", "Audio & Media"),
    DND_ON("Do Not Disturb on", "Audio & Media"),
    DND_OFF("Do Not Disturb off", "Audio & Media"),
    MEDIA_VOLUME("Set media volume %", "Audio & Media", "Volume percent (0-100)"),
    RING_VOLUME("Set ring volume %", "Audio & Media", "Volume percent (0-100)"),
    ALARM_VOLUME("Set alarm volume %", "Audio & Media", "Volume percent (0-100)"),
    MEDIA_PLAY_PAUSE("Media: Play / Pause", "Audio & Media"),
    MEDIA_NEXT("Media: Next track", "Audio & Media"),
    MEDIA_PREV("Media: Previous track", "Audio & Media"),

    // Accessibility & UI Automation (No Root)
    GLOBAL_LOCK_SCREEN("Lock screen", "Accessibility"),
    GLOBAL_HOME("Press Home", "Accessibility"),
    GLOBAL_BACK("Press Back", "Accessibility"),
    GLOBAL_RECENTS("Open Recents", "Accessibility"),
    GLOBAL_SCREENSHOT("Take screenshot", "Accessibility"),
    OPEN_CONTROL_CENTER("Open Spectra Control Center", "Accessibility"),
    OPEN_POWER_MENU("Open Spectra Power Menu", "Accessibility"),
    TAP_SCREEN("Tap screen (x,y)", "Accessibility", "Coordinates, e.g. 540,1200"),
    SWIPE_SCREEN("Swipe screen (x1,y1,x2,y2,ms)", "Accessibility", "e.g. 540,1800,540,600,250"),

    // Apps, Scripting & Flow Control
    WAIT_SECONDS("Wait (delay)", "Scripting", "Seconds, e.g. 3 or 0.5"),
    SET_CLIPBOARD("Set clipboard text", "Scripting", "Text (supports %BATTERY, %TIME, %APP, etc.)"),
    VIBRATE("Vibrate", "Scripting", "Duration in ms, e.g. 120"),
    TOAST("Show toast", "Scripting", "Message (supports %VAR variables)"),
    NOTIFY("Show notification", "Scripting", "Text (supports %VAR variables)"),
    LAUNCH_APP("Launch app", "Apps & Web", "Package name, e.g. com.spotify.music"),
    FREEZE_APP("Freeze app", "Apps & Web", "Package name, e.g. com.instagram.android"),
    UNFREEZE_APP("Unfreeze app", "Apps & Web", "Package name, e.g. com.instagram.android"),
    FREEZE_GROUP("Freeze app group", "Apps & Web", "Group name or ID"),
    UNFREEZE_GROUP("Unfreeze app group", "Apps & Web", "Group name or ID"),
    LAUNCH_ACTIVITY("Launch activity", "Apps & Web", "Component, e.g. com.android.settings/.Settings"),
    OPEN_URL("Open URL", "Apps & Web", "URL, e.g. https://example.com"),
    HTTP_GET("HTTP GET webhook", "Apps & Web", "URL (stores body in %HTTP_RESP)"),
    HTTP_POST("HTTP POST webhook", "Apps & Web", "URL|jsonBody"),
    FORCE_STOP_APP("Force-stop app (Shizuku)", "Apps & Web", "Package name"),
    CLEAR_APP_CACHE("Clear app cache (Shizuku)", "Apps & Web", "Package name"),
    PUT_SETTING_GLOBAL("Set global setting (Shizuku)", "System", "key=value"),
    PUT_SETTING_SECURE("Set secure setting (Shizuku)", "System", "key=value"),
    PUT_SETTING_SYSTEM("Set system setting (Shizuku)", "System", "key=value"),
    INPUT_KEYEVENT("Send keyevent (Shizuku)", "System", "Keycode, e.g. 26 (power), 3 (home)"),
    INPUT_TAP("Tap screen (Shizuku)", "System", "x y, e.g. 540 1200"),
    INPUT_TEXT("Type text (Shizuku)", "System", "Text (supports %VAR)"),
    TTS_SPEAK("Speak text aloud (TTS)", "Audio & Media", "Message (supports %VAR)"),
    SEND_INTENT("Send broadcast intent", "Scripting", "action|extraKey=extraVal"),
    SET_SCREEN_TIMEOUT("Set screen timeout (sec)", "Display", "Seconds, e.g. 30, 60, 300"),
    SET_ANIMATION_SCALE("Set animation scale", "Display", "Scale, e.g. 0, 0.5, 1.0"),
    RUN_SUBFLOW("Run another flow", "Scripting", "Flow name or ID"),
    SET_GLOBAL_VAR("Set global variable", "Scripting", "name=value"),
    STOP_FLOW("Stop this flow", "Scripting"),
    TORCH_TOGGLE("Toggle flashlight", "Display"),
    DND_TOGGLE("Toggle Do Not Disturb", "Audio & Media"),
    WIFI_TOGGLE("Toggle Wi-Fi (Shizuku)", "Connectivity"),
    BLUETOOTH_TOGGLE("Toggle Bluetooth (Shizuku)", "Connectivity"),
    HOTSPOT_TOGGLE("Toggle Hotspot (Shizuku)", "Connectivity"),
    SHELL("Run shell command (Shizuku)", "Scripting", "Command (supports %VAR variables)");

    companion object {
        fun fromName(name: String?): FlowAction? = entries.firstOrNull { it.name == name }
    }
}

data class FlowStep(
    val id: String = UUID.randomUUID().toString(),
    val action: FlowAction,
    val param: String = "",
    /** What happens when this step fails. Defaults to the pre-3.0 behaviour: log it and carry on. */
    val onError: StepErrorMode = StepErrorMode.CONTINUE,
    /** Extra attempts after the first failure, used only when [onError] is [StepErrorMode.RETRY]. */
    val retries: Int = 0,
)

data class FlowRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val trigger: FlowTrigger,
    val triggerParam: String = "",
    val conditions: List<FlowCondition> = emptyList(),
    val steps: List<FlowStep> = emptyList(),
    val cooldownSec: Int = 2,
    val enabled: Boolean = true,
    /** Engine v3 block AST (If/Else-if/Else, ForEach, Repeat, While, TryCatch, RunFlow, WaitUntil). */
    val blocks: List<FlowBlock> = emptyList(),
    /** Engine v3 boolean condition tree (AND/OR/NOT/Expr). When null, legacy [conditions] are AND-gated. */
    val conditionTree: ConditionNode? = null,
) {
    /** Effective block tree for Engine v3 execution. */
    fun effectiveBlocks(): List<FlowBlock> = if (blocks.isNotEmpty()) blocks else FlowBlock.fromSteps(steps)

    /** Effective condition tree for Engine v3 evaluation. */
    fun effectiveConditionTree(): ConditionNode? = conditionTree ?: ConditionNode.fromLegacy(conditions)

    /** Convenience summary for single-line subtitles. */
    fun stepsSummary(): String {
        if (blocks.isNotEmpty()) return "${blocks.size} block${if (blocks.size == 1) "" else "s"}"
        if (steps.isEmpty()) return "No actions"
        val first = steps.first().action.label + if (steps.first().param.isNotBlank()) " (${steps.first().param})" else ""
        return if (steps.size == 1) first else "$first + ${steps.size - 1} more"
    }
}

object FlowTemplates {
    val all: List<FlowRule> = listOf(
        FlowRule(
            name = "Bedtime Quiet Mode (23:00)",
            trigger = FlowTrigger.TIME_TICK,
            triggerParam = "23:00",
            steps = listOf(
                FlowStep(action = FlowAction.DARK_MODE_ON),
                FlowStep(action = FlowAction.DND_ON),
                FlowStep(action = FlowAction.EXTRA_DIM_ON),
                FlowStep(action = FlowAction.NOTIFY, param = "Bedtime mode enabled at %TIME"),
            ),
        ),
        FlowRule(
            name = "Freeze social apps when I sleep",
            trigger = FlowTrigger.TIME_TICK,
            triggerParam = "23:30",
            steps = listOf(
                FlowStep(action = FlowAction.FREEZE_GROUP, param = "Social"),
            ),
        ),
        FlowRule(
            name = "NFC: Car Dock Mode",
            trigger = FlowTrigger.NFC_TAG_SCANNED,
            triggerParam = "car",
            steps = listOf(
                FlowStep(action = FlowAction.BLUETOOTH_ON),
                FlowStep(action = FlowAction.WIFI_OFF),
                FlowStep(action = FlowAction.MEDIA_VOLUME, param = "85"),
                FlowStep(action = FlowAction.TTS_SPEAK, param = "Car mode enabled"),
            ),
        ),
        FlowRule(
            name = "NFC: Nightstand Sleep Mode",
            trigger = FlowTrigger.NFC_TAG_SCANNED,
            triggerParam = "nightstand",
            steps = listOf(
                FlowStep(action = FlowAction.DARK_MODE_ON),
                FlowStep(action = FlowAction.DND_ON),
                FlowStep(action = FlowAction.EXTRA_DIM_ON),
                FlowStep(action = FlowAction.MEDIA_VOLUME, param = "0"),
                FlowStep(action = FlowAction.FREEZE_GROUP, param = "Social"),
            ),
        ),
        FlowRule(
            name = "Shake to Toggle Flashlight",
            trigger = FlowTrigger.SHAKE_DETECTED,
            steps = listOf(
                FlowStep(action = FlowAction.VIBRATE, param = "80"),
                FlowStep(action = FlowAction.TORCH_TOGGLE),
            ),
            cooldownSec = 2,
        ),
        FlowRule(
            name = "Home Wi-Fi (Ringer Normal, Data Off)",
            trigger = FlowTrigger.WIFI_CONNECTED,
            triggerParam = "Home",
            steps = listOf(
                FlowStep(action = FlowAction.RINGER_NORMAL),
                FlowStep(action = FlowAction.DATA_OFF),
            ),
        ),
        FlowRule(
            name = "College Wi-Fi (Vibrate & DND)",
            trigger = FlowTrigger.WIFI_CONNECTED,
            triggerParam = "College",
            steps = listOf(
                FlowStep(action = FlowAction.RINGER_VIBRATE),
                FlowStep(action = FlowAction.DND_ON),
            ),
        ),
        FlowRule(
            name = "YouTube Comfort (Long Timeout)",
            trigger = FlowTrigger.APP_OPENED,
            triggerParam = "com.google.android.youtube",
            steps = listOf(
                FlowStep(action = FlowAction.SET_SCREEN_TIMEOUT, param = "300"),
            ),
        ),
        FlowRule(
            name = "Notification → ntfy Webhook",
            trigger = FlowTrigger.NOTIFICATION_POSTED,
            triggerParam = "",
            steps = listOf(
                FlowStep(action = FlowAction.HTTP_POST, param = "https://ntfy.sh/your-topic|%NOTIF_TITLE%"),
            ),
        ),
        FlowRule(
            name = "Hotspot Auto-Off (15 min)",
            trigger = FlowTrigger.HOTSPOT_ENABLED,
            steps = listOf(
                FlowStep(action = FlowAction.WAIT_SECONDS, param = "900"),
                FlowStep(action = FlowAction.HOTSPOT_TOGGLE),
            ),
        ),
        FlowRule(
            name = "Night Routine",
            trigger = FlowTrigger.TIME_TICK,
            triggerParam = "23:00",
            steps = listOf(
                FlowStep(action = FlowAction.DARK_MODE_ON),
                FlowStep(action = FlowAction.DND_ON),
                FlowStep(action = FlowAction.EXTRA_DIM_ON),
                FlowStep(action = FlowAction.SAVER_ON),
            ),
        ),
        FlowRule(
            name = "Battery Overheat Alert (>42°C)",
            trigger = FlowTrigger.BATTERY_TEMP_ABOVE,
            triggerParam = "42",
            steps = listOf(
                FlowStep(action = FlowAction.SAVER_ON),
                FlowStep(action = FlowAction.NOTIFY, param = "Battery temperature high (%TEMP°C)"),
            ),
            cooldownSec = 300,
        ),
        FlowRule(
            name = "Headphones Music Ready",
            trigger = FlowTrigger.HEADSET_PLUGGED,
            steps = listOf(
                FlowStep(action = FlowAction.MEDIA_VOLUME, param = "60"),
                FlowStep(action = FlowAction.WAIT_SECONDS, param = "1"),
                FlowStep(action = FlowAction.MEDIA_PLAY_PAUSE),
            ),
        ),
        FlowRule(
            name = "Battery 80% Charge Alert",
            trigger = FlowTrigger.BATTERY_LEVEL_ABOVE,
            triggerParam = "80",
            conditions = listOf(FlowCondition(FlowConditionType.IS_CHARGING)),
            steps = listOf(
                FlowStep(action = FlowAction.VIBRATE, param = "250"),
                FlowStep(action = FlowAction.NOTIFY, param = "Battery reached %BATTERY% — unplug to protect battery health"),
            ),
            cooldownSec = 300,
        ),
        FlowRule(
            name = "Low Battery Power Saver (<20%)",
            trigger = FlowTrigger.BATTERY_LEVEL_BELOW,
            triggerParam = "20",
            conditions = listOf(FlowCondition(FlowConditionType.NOT_CHARGING)),
            steps = listOf(
                FlowStep(action = FlowAction.SAVER_ON),
                FlowStep(action = FlowAction.BRIGHTNESS_SET, param = "25"),
                FlowStep(action = FlowAction.NOTIFY, param = "Power saver enabled at %BATTERY%"),
            ),
            cooldownSec = 300,
        ),
        FlowRule(
            name = "Screen Off Cleanup",
            trigger = FlowTrigger.SCREEN_OFF,
            steps = listOf(
                FlowStep(action = FlowAction.WAIT_SECONDS, param = "30"),
                FlowStep(action = FlowAction.TORCH_OFF),
            ),
            cooldownSec = 10,
        ),
    )
}

/** Outcome of reading stored Flows JSON. Nothing is hidden: dropped entries are counted so callers can back up first. */
data class FlowDecodeResult(
    val rules: List<FlowRule>,
    /** Schema of the stored data: 1 (single-action rules), 2 (multi-step array) or the `schema` field. */
    val schema: Int,
    /** Entries that could not be read (unknown trigger or action from a newer build, or malformed). */
    val skippedRules: Int,
    /** Steps or conditions inside readable rules that were dropped for the same reason. */
    val skippedParts: Int,
    /** True when the data was written by a newer schema than this build knows. */
    val fromNewerSchema: Boolean,
    /** True when stored in a shape older than [FlowCodec.SCHEMA] (a bare array), so saving rewrites it. */
    val isLegacyShape: Boolean,
) {
    /** Saving over this data would lose or reshape something, so keep a copy of the original first. */
    val needsBackupBeforeSave: Boolean
        get() = (isLegacyShape && rules.isNotEmpty()) || fromNewerSchema || skippedRules > 0 || skippedParts > 0
}

object FlowCodec {
    /** Current schema. 3 adds Engine v3 `blocks` AST and `conditionTree`; reads schema 1 and 2 seamlessly. */
    const val SCHEMA = 3

    fun encode(rules: List<FlowRule>): String {
        val arr = JSONArray()
        rules.forEach { rule ->
            val condArr = JSONArray()
            rule.conditions.forEach { c ->
                condArr.put(JSONObject().put("type", c.type.name).put("param", c.param))
            }
            val stepArr = JSONArray()
            rule.steps.forEach { s ->
                val so = JSONObject().put("id", s.id).put("action", s.action.name).put("param", s.param)
                // Written only when set, so flows that never use them stay byte-for-byte compatible.
                if (s.onError != StepErrorMode.CONTINUE) so.put("onError", s.onError.name)
                if (s.retries > 0) so.put("retries", s.retries)
                stepArr.put(so)
            }
            val ro = JSONObject()
                .put("id", rule.id)
                .put("name", rule.name)
                .put("trigger", rule.trigger.name)
                .put("triggerParam", rule.triggerParam)
                .put("conditions", condArr)
                .put("steps", stepArr)
                .put("cooldownSec", rule.cooldownSec)
                .put("enabled", rule.enabled)
            if (rule.blocks.isNotEmpty()) {
                ro.put("blocks", JSONArray().apply { rule.blocks.forEach { put(it.toJson()) } })
            }
            if (rule.conditionTree != null) {
                ro.put("conditionTree", rule.conditionTree.toJson())
            }
            arr.put(ro)
        }
        return JSONObject().put("schema", SCHEMA).put("rules", arr).toString()
    }

    fun decode(json: String?): List<FlowRule> = decodeResult(json).rules

    /**
     * Tolerant parser. Reads the `{schema, rules}` wrapper, a bare array of multi-step rules (v2 as stored before
     * the wrapper existed) and legacy single-action rules (v1). Never throws.
     */
    fun decodeResult(json: String?): FlowDecodeResult {
        val empty = FlowDecodeResult(emptyList(), SCHEMA, 0, 0, fromNewerSchema = false, isLegacyShape = false)
        if (json.isNullOrBlank()) return empty
        return try {
            val trimmed = json.trim()
            val arr: JSONArray
            var schema = 2
            var legacyShape = false
            if (trimmed.startsWith("[")) {
                arr = JSONArray(trimmed)
                legacyShape = true
            } else {
                val root = JSONObject(trimmed)
                schema = root.optInt("schema", 2)
                arr = root.optJSONArray("rules") ?: JSONArray()
            }

            var skippedRules = 0
            var skippedParts = 0
            var sawLegacyV1 = false
            val rules = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i)
                if (o == null) { skippedRules++; return@mapNotNull null }
                val trigger = FlowTrigger.fromName(o.optString("trigger"))
                if (trigger == null) { skippedRules++; return@mapNotNull null }

                val conditions = mutableListOf<FlowCondition>()
                o.optJSONArray("conditions")?.let { cArr ->
                    for (j in 0 until cArr.length()) {
                        val co = cArr.optJSONObject(j)
                        val type = FlowConditionType.fromName(co?.optString("type"))
                        if (co == null || type == null) { skippedParts++; continue }
                        conditions += FlowCondition(type, co.optString("param"))
                    }
                }

                val steps = mutableListOf<FlowStep>()
                val stepArr = o.optJSONArray("steps")
                if (stepArr != null) {
                    for (j in 0 until stepArr.length()) {
                        val so = stepArr.optJSONObject(j)
                        val act = FlowAction.fromName(so?.optString("action"))
                        if (so == null || act == null) { skippedParts++; continue }
                        steps += FlowStep(
                            id = so.optString("id").ifBlank { UUID.randomUUID().toString() },
                            action = act,
                            param = so.optString("param"),
                            onError = StepErrorMode.fromName(so.optString("onError")),
                            retries = so.optInt("retries", 0).coerceIn(0, MAX_STEP_RETRIES),
                        )
                    }
                } else {
                    // Legacy single-action migration.
                    sawLegacyV1 = true
                    val legacyAction = FlowAction.fromName(o.optString("action"))
                    if (legacyAction == null) { skippedRules++; return@mapNotNull null }
                    steps += FlowStep(action = legacyAction, param = o.optString("param"))
                }
                val blocks = o.optJSONArray("blocks")?.let { bArr ->
                    (0 until bArr.length()).mapNotNull { FlowBlock.fromJson(bArr.optJSONObject(it)) }
                } ?: emptyList()
                val conditionTree = ConditionNode.fromJson(o.optJSONObject("conditionTree"))

                if (steps.isEmpty() && blocks.isEmpty()) { skippedRules++; return@mapNotNull null }

                FlowRule(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = o.optString("name").ifBlank {
                        val firstLabel = steps.firstOrNull()?.action?.label ?: "${blocks.size} blocks"
                        "${trigger.label} → $firstLabel"
                    },
                    trigger = trigger,
                    triggerParam = o.optString("triggerParam"),
                    conditions = conditions,
                    steps = steps,
                    cooldownSec = o.optInt("cooldownSec", 2).coerceIn(0, 86400),
                    enabled = o.optBoolean("enabled", true),
                    blocks = blocks,
                    conditionTree = conditionTree,
                )
            }
            FlowDecodeResult(
                rules = rules,
                schema = if (sawLegacyV1 && legacyShape) 1 else schema,
                skippedRules = skippedRules,
                skippedParts = skippedParts,
                fromNewerSchema = schema > SCHEMA,
                isLegacyShape = legacyShape,
            )
        } catch (_: Exception) {
            // Unreadable data: report it as skipped content so callers back it up instead of overwriting it.
            FlowDecodeResult(emptyList(), SCHEMA, skippedRules = if (json.isBlank()) 0 else 1, skippedParts = 0, fromNewerSchema = false, isLegacyShape = false)
        }
    }
}
