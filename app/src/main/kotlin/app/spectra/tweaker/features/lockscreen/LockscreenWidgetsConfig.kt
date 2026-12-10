// SPDX-License-Identifier: GPL-3.0-or-later
// Lock screen widget frame, drawer, and visibility rules adapted from
// zacharee/LockscreenWidgets (MIT License, https://github.com/zacharee/LockscreenWidgets).
package app.spectra.tweaker.features.lockscreen

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class WidgetItemKind(val id: String) {
    APP_WIDGET("app_widget"),
    SHORTCUT("shortcut"),
    SPECTRA_CARD("spectra_card");

    companion object {
        fun fromId(id: String?): WidgetItemKind =
            entries.firstOrNull { it.id == id } ?: SPECTRA_CARD
    }
}

data class LockscreenWidgetItem(
    val id: String,
    val kind: WidgetItemKind,
    val label: String,
    val appWidgetId: Int = -1,
    val provider: String = "",
    val packageName: String = "",
    val cardKey: String = "",
    val colSpan: Int = 1,
    val rowSpan: Int = 1,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("kind", kind.id)
        put("label", label)
        put("appWidgetId", appWidgetId)
        put("provider", provider)
        put("packageName", packageName)
        put("cardKey", cardKey)
        put("colSpan", colSpan)
        put("rowSpan", rowSpan)
    }

    companion object {
        fun fromJson(o: JSONObject): LockscreenWidgetItem = LockscreenWidgetItem(
            id = o.optString("id", ""),
            kind = WidgetItemKind.fromId(o.optString("kind")),
            label = o.optString("label", ""),
            appWidgetId = o.optInt("appWidgetId", -1),
            provider = o.optString("provider", ""),
            packageName = o.optString("packageName", ""),
            cardKey = o.optString("cardKey", ""),
            colSpan = o.optInt("colSpan", 1).coerceIn(1, 4),
            rowSpan = o.optInt("rowSpan", 1).coerceIn(1, 3),
        )
    }
}

object PageIndicatorMode {
    const val AUTO = "auto"
    const val ALWAYS = "always"
    const val HIDDEN = "hidden"
}

data class LockscreenWidgetsConfig(
    val enabled: Boolean = false,
    // Built-in Spectra M3E glanceable cards
    val showBattery: Boolean = true,
    val showMedia: Boolean = true,
    val showAlarm: Boolean = true,
    val showNote: Boolean = true,
    val showQuickToggles: Boolean = true,
    // Hosted Android widgets & shortcuts
    val frameItems: List<LockscreenWidgetItem> = emptyList(),
    val drawerItems: List<LockscreenWidgetItem> = emptyList(),
    // Frame geometry & paging
    val frameCols: Int = 2,
    val frameRows: Int = 1,
    val frameWidthDp: Int = 360,
    val frameHeightDp: Int = 220,
    val posX: Int = 0,
    val topOffsetDp: Int = 220,
    val pageIndicatorBehavior: String = PageIndicatorMode.AUTO,
    val rememberPosition: Boolean = true,
    val currentPage: Int = 0,
    val lockWidgetFrame: Boolean = false,
    // Appearance & animation
    val cornerRadiusDp: Int = 28,
    val widgetCornerRadiusDp: Int = 20,
    val alpha: Float = 0.90f,
    val blurBackground: Boolean = true,
    val blurAmountDp: Int = 16,
    val maskedMode: Boolean = false,
    val maskedDimAmount: Float = 0.25f,
    val animateShowHide: Boolean = true,
    val animationDurationMs: Int = 260,
    // Smart visibility & security
    val showOnMainLockScreen: Boolean = true,
    val showInNotificationCenter: Boolean = false,
    val hideOnSecurityPage: Boolean = true,
    val hideOnNotifications: Boolean = false,
    val hideOnNotificationShade: Boolean = false,
    val hideInLandscape: Boolean = true,
    val hideOnApps: Set<String> = emptySet(),
    val hideForIds: Set<String> = emptySet(),
    val touchProtection: Boolean = false,
    val requireUnlockForSensitive: Boolean = true,
    // Side Widget Drawer
    val drawerEnabled: Boolean = false,
    val drawerCols: Int = 2,
    val drawerCornerRadiusDp: Int = 24,
    val drawerBlurBackground: Boolean = true,
    val drawerCloseOnEmptyTap: Boolean = true,
    val drawerLock: Boolean = false,
    val drawerHandleSide: String = "right",
    val drawerHandleYPercent: Float = 0.50f,
    val drawerHandleWidthDp: Int = 6,
    val drawerHandleHeightDp: Int = 96,
)

object LockscreenWidgetsPrefs {
    private const val PREF = "lockscreen_widgets_prefs"
    private const val KEY_JSON = "config_json"

    fun load(context: Context): LockscreenWidgetsConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null)
        if (raw.isNullOrBlank()) {
            // Migrate legacy flat keys if present
            val d = LockscreenWidgetsConfig()
            return d.copy(
                enabled = prefs.getBoolean("enabled", d.enabled),
                showBattery = prefs.getBoolean("battery", d.showBattery),
                showMedia = prefs.getBoolean("media", d.showMedia),
                showAlarm = prefs.getBoolean("alarm", d.showAlarm),
                showNote = prefs.getBoolean("note", d.showNote),
                showQuickToggles = prefs.getBoolean("toggles", d.showQuickToggles),
                requireUnlockForSensitive = prefs.getBoolean("unlock_sensitive", d.requireUnlockForSensitive),
                topOffsetDp = prefs.getInt("top_offset", d.topOffsetDp),
                alpha = prefs.getFloat("alpha", d.alpha),
            )
        }
        return runCatching {
            val o = JSONObject(raw)
            val d = LockscreenWidgetsConfig()
            LockscreenWidgetsConfig(
                enabled = o.optBoolean("enabled", d.enabled),
                showBattery = o.optBoolean("showBattery", d.showBattery),
                showMedia = o.optBoolean("showMedia", d.showMedia),
                showAlarm = o.optBoolean("showAlarm", d.showAlarm),
                showNote = o.optBoolean("showNote", d.showNote),
                showQuickToggles = o.optBoolean("showQuickToggles", d.showQuickToggles),
                frameItems = o.optJSONArray("frameItems").toItemList(),
                drawerItems = o.optJSONArray("drawerItems").toItemList(),
                frameCols = o.optInt("frameCols", d.frameCols).coerceIn(1, 4),
                frameRows = o.optInt("frameRows", d.frameRows).coerceIn(1, 3),
                frameWidthDp = o.optInt("frameWidthDp", d.frameWidthDp).coerceIn(220, 440),
                frameHeightDp = o.optInt("frameHeightDp", d.frameHeightDp).coerceIn(120, 520),
                posX = o.optInt("posX", d.posX),
                topOffsetDp = o.optInt("topOffsetDp", d.topOffsetDp).coerceIn(24, 600),
                pageIndicatorBehavior = o.optString("pageIndicatorBehavior", d.pageIndicatorBehavior),
                rememberPosition = o.optBoolean("rememberPosition", d.rememberPosition),
                currentPage = o.optInt("currentPage", d.currentPage),
                lockWidgetFrame = o.optBoolean("lockWidgetFrame", d.lockWidgetFrame),
                cornerRadiusDp = o.optInt("cornerRadiusDp", d.cornerRadiusDp).coerceIn(0, 36),
                widgetCornerRadiusDp = o.optInt("widgetCornerRadiusDp", d.widgetCornerRadiusDp).coerceIn(0, 28),
                alpha = o.optDouble("alpha", d.alpha.toDouble()).toFloat().coerceIn(0.2f, 1.0f),
                blurBackground = o.optBoolean("blurBackground", d.blurBackground),
                blurAmountDp = o.optInt("blurAmountDp", d.blurAmountDp).coerceIn(0, 40),
                maskedMode = o.optBoolean("maskedMode", d.maskedMode),
                maskedDimAmount = o.optDouble("maskedDimAmount", d.maskedDimAmount.toDouble()).toFloat().coerceIn(0f, 0.8f),
                animateShowHide = o.optBoolean("animateShowHide", d.animateShowHide),
                animationDurationMs = o.optInt("animationDurationMs", d.animationDurationMs).coerceIn(80, 600),
                showOnMainLockScreen = o.optBoolean("showOnMainLockScreen", d.showOnMainLockScreen),
                showInNotificationCenter = o.optBoolean("showInNotificationCenter", d.showInNotificationCenter),
                hideOnSecurityPage = o.optBoolean("hideOnSecurityPage", d.hideOnSecurityPage),
                hideOnNotifications = o.optBoolean("hideOnNotifications", d.hideOnNotifications),
                hideOnNotificationShade = o.optBoolean("hideOnNotificationShade", d.hideOnNotificationShade),
                hideInLandscape = o.optBoolean("hideInLandscape", d.hideInLandscape),
                hideOnApps = o.optJSONArray("hideOnApps").toStringSet(),
                hideForIds = o.optJSONArray("hideForIds").toStringSet(),
                touchProtection = o.optBoolean("touchProtection", d.touchProtection),
                requireUnlockForSensitive = o.optBoolean("requireUnlockForSensitive", d.requireUnlockForSensitive),
                drawerEnabled = o.optBoolean("drawerEnabled", d.drawerEnabled),
                drawerCols = o.optInt("drawerCols", d.drawerCols).coerceIn(1, 4),
                drawerCornerRadiusDp = o.optInt("drawerCornerRadiusDp", d.drawerCornerRadiusDp).coerceIn(0, 32),
                drawerBlurBackground = o.optBoolean("drawerBlurBackground", d.drawerBlurBackground),
                drawerCloseOnEmptyTap = o.optBoolean("drawerCloseOnEmptyTap", d.drawerCloseOnEmptyTap),
                drawerLock = o.optBoolean("drawerLock", d.drawerLock),
                drawerHandleSide = o.optString("drawerHandleSide", d.drawerHandleSide),
                drawerHandleYPercent = o.optDouble("drawerHandleYPercent", d.drawerHandleYPercent.toDouble()).toFloat().coerceIn(0.15f, 0.85f),
                drawerHandleWidthDp = o.optInt("drawerHandleWidthDp", d.drawerHandleWidthDp).coerceIn(4, 16),
                drawerHandleHeightDp = o.optInt("drawerHandleHeightDp", d.drawerHandleHeightDp).coerceIn(48, 180),
            )
        }.getOrDefault(LockscreenWidgetsConfig())
    }

    fun save(context: Context, cfg: LockscreenWidgetsConfig) {
        val o = JSONObject().apply {
            put("enabled", cfg.enabled)
            put("showBattery", cfg.showBattery)
            put("showMedia", cfg.showMedia)
            put("showAlarm", cfg.showAlarm)
            put("showNote", cfg.showNote)
            put("showQuickToggles", cfg.showQuickToggles)
            put("frameItems", JSONArray().apply { cfg.frameItems.forEach { put(it.toJson()) } })
            put("drawerItems", JSONArray().apply { cfg.drawerItems.forEach { put(it.toJson()) } })
            put("frameCols", cfg.frameCols)
            put("frameRows", cfg.frameRows)
            put("frameWidthDp", cfg.frameWidthDp)
            put("frameHeightDp", cfg.frameHeightDp)
            put("posX", cfg.posX)
            put("topOffsetDp", cfg.topOffsetDp)
            put("pageIndicatorBehavior", cfg.pageIndicatorBehavior)
            put("rememberPosition", cfg.rememberPosition)
            put("currentPage", cfg.currentPage)
            put("lockWidgetFrame", cfg.lockWidgetFrame)
            put("cornerRadiusDp", cfg.cornerRadiusDp)
            put("widgetCornerRadiusDp", cfg.widgetCornerRadiusDp)
            put("alpha", cfg.alpha.toDouble())
            put("blurBackground", cfg.blurBackground)
            put("blurAmountDp", cfg.blurAmountDp)
            put("maskedMode", cfg.maskedMode)
            put("maskedDimAmount", cfg.maskedDimAmount.toDouble())
            put("animateShowHide", cfg.animateShowHide)
            put("animationDurationMs", cfg.animationDurationMs)
            put("showOnMainLockScreen", cfg.showOnMainLockScreen)
            put("showInNotificationCenter", cfg.showInNotificationCenter)
            put("hideOnSecurityPage", cfg.hideOnSecurityPage)
            put("hideOnNotifications", cfg.hideOnNotifications)
            put("hideOnNotificationShade", cfg.hideOnNotificationShade)
            put("hideInLandscape", cfg.hideInLandscape)
            put("hideOnApps", JSONArray(cfg.hideOnApps.toList()))
            put("hideForIds", JSONArray(cfg.hideForIds.toList()))
            put("touchProtection", cfg.touchProtection)
            put("requireUnlockForSensitive", cfg.requireUnlockForSensitive)
            put("drawerEnabled", cfg.drawerEnabled)
            put("drawerCols", cfg.drawerCols)
            put("drawerCornerRadiusDp", cfg.drawerCornerRadiusDp)
            put("drawerBlurBackground", cfg.drawerBlurBackground)
            put("drawerCloseOnEmptyTap", cfg.drawerCloseOnEmptyTap)
            put("drawerLock", cfg.drawerLock)
            put("drawerHandleSide", cfg.drawerHandleSide)
            put("drawerHandleYPercent", cfg.drawerHandleYPercent.toDouble())
            put("drawerHandleWidthDp", cfg.drawerHandleWidthDp)
            put("drawerHandleHeightDp", cfg.drawerHandleHeightDp)
        }
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_JSON, o.toString()).apply()
    }

    private fun JSONArray?.toItemList(): List<LockscreenWidgetItem> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                optJSONObject(i)?.let { add(LockscreenWidgetItem.fromJson(it)) }
            }
        }
    }

    private fun JSONArray?.toStringSet(): Set<String> {
        if (this == null) return emptySet()
        return buildSet {
            for (i in 0 until length()) {
                optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
    }
}
