// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.VariableFontFactory
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.ShapeLine
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Update
import app.spectra.tweaker.ui.kit.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import app.spectra.tweaker.ui.kit.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.BuildConfig
import app.spectra.tweaker.R
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.data.rememberCachedPref
import app.spectra.tweaker.utils.LiveActionManager
import app.spectra.tweaker.ui.m3e.AppFont
import app.spectra.tweaker.ui.m3e.ColorStyle
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.GSFlexPreset
import app.spectra.tweaker.ui.m3e.PetalBadgeVariant
import app.spectra.tweaker.ui.m3e.PetalBlurMethod
import app.spectra.tweaker.ui.m3e.PetalBlurMode
import app.spectra.tweaker.ui.m3e.PetalBlurPrefs
import app.spectra.tweaker.ui.m3e.PetalBlurSurface
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.PetalGroup
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupNavigationRow
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupSliderRow
import app.spectra.tweaker.ui.m3e.PetalGroupToggleRow
import app.spectra.tweaker.ui.m3e.PetalMaterialShapes
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraColorPickerDialog
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.rememberPetalBlurState
import app.spectra.tweaker.utils.Sfx
import app.spectra.tweaker.utils.SpectraSounds
import app.spectra.tweaker.ui.navigation.Screen
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val dynamicColor by rememberCachedPref(AppPreferences.DYNAMIC_COLOR, true)
    val themeMode by rememberCachedPref(AppPreferences.DARK_THEME, 0)
    val amoledEnabled by rememberCachedPref(AppPreferences.AMOLED_ENABLED, false)
    val bloomEnabled by rememberCachedPref(AppPreferences.BLOOM_ENABLED, false)
    val uiStyleName by rememberCachedPref(AppPreferences.UI_STYLE, "M3E")
    val launchStyle by rememberCachedPref(AppPreferences.LAUNCH_ANIMATION_STYLE, "SPECTRUM")
    val sfxEnabled by rememberCachedPref(AppPreferences.SFX_ENABLED, true)
    val sfxVolume by rememberCachedPref(AppPreferences.SFX_VOLUME, 0.7f)
    val sfxTaps by rememberCachedPref(AppPreferences.SFX_TAPS, true)
    val sfxToggles by rememberCachedPref(AppPreferences.SFX_TOGGLES, true)
    val sfxNav by rememberCachedPref(AppPreferences.SFX_NAV, true)
    val sfxStatus by rememberCachedPref(AppPreferences.SFX_STATUS, true)
    val shapesEnabled by rememberCachedPref(AppPreferences.EXPRESSIVE_SHAPES_ENABLED, true)
    val expressiveHeaderEnabled by rememberCachedPref(AppPreferences.EXPRESSIVE_HEADER_ENABLED, true)
    val homeWatermarkGlyphs by rememberCachedPref(AppPreferences.HOME_WATERMARK_GLYPHS_ENABLED, false)
    val holidayTheme by rememberCachedPref(AppPreferences.HOLIDAY_THEME, "auto")
    val holidayTilt by rememberCachedPref(AppPreferences.HOLIDAY_TILT, false)
    val bentoColorStyle by rememberCachedPref(AppPreferences.BENTO_COLOR_STYLE, "theme")
    val appFontName by rememberCachedPref(AppPreferences.APP_FONT, AppFont.SPECTRA.name)
    val fontPresetName by rememberCachedPref(AppPreferences.FONT_PRESET, GSFlexPreset.SIGNATURE.name)
    val colorStyleName by rememberCachedPref(AppPreferences.COLOR_STYLE, ColorStyle.EXPRESSIVE.name)
    val customPrimary by rememberCachedPref(AppPreferences.CUSTOM_PRIMARY_COLOR, "")
    val iconStyleSolid by rememberCachedPref(AppPreferences.ICON_STYLE_SOLID, true)
    val legacySliderUi by rememberCachedPref(AppPreferences.LEGACY_SLIDER_UI, false)
    val navbarBlur by rememberCachedPref(AppPreferences.NAVBAR_BLUR_ENABLED, true)
    val headerBlur by rememberCachedPref(AppPreferences.HEADER_BLUR_ENABLED, true)
    val navbarLabels by rememberCachedPref(AppPreferences.NAVBAR_LABELS_ENABLED, false)
    val liveActionsEnabled by rememberCachedPref(AppPreferences.LIVE_ACTIONS_ENABLED, true)
    val allowExternalAutomation by rememberCachedPref(AppPreferences.ALLOW_EXTERNAL_AUTOMATION, false)
    val screenshotBlock by rememberCachedPref(AppPreferences.SCREENSHOT_BLOCK_ENABLED, false)

    var showAdbPermDialog by remember { mutableStateOf(false) }
    val adbGrantCmd = remember(context.packageName) {
        PermissionManager.buildGrantAllAdbCommand(context.packageName)
    }
    var permA11y by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }
    var permOverlay by remember { mutableStateOf(PermissionManager.hasOverlayPermission(context)) }
    var permNotif by remember { mutableStateOf(PermissionManager.isNotificationListenerEnabled(context)) }
    var permUsage by remember { mutableStateOf(PermissionManager.hasUsageStatsPermission(context)) }
    var permAlarm by remember { mutableStateOf(PermissionManager.hasExactAlarmPermission(context)) }
    var permShizuku by remember { mutableStateOf(PermissionManager.isShizukuGranted()) }
    var permPostNotif by remember { mutableStateOf(PermissionManager.hasPostNotifications(context)) }
    var permCamera by remember { mutableStateOf(PermissionManager.hasCamera(context)) }
    var permAudio by remember { mutableStateOf(PermissionManager.hasRecordAudio(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            permA11y = PermissionManager.isAccessibilityEnabled(context)
            permOverlay = PermissionManager.hasOverlayPermission(context)
            permNotif = PermissionManager.isNotificationListenerEnabled(context)
            permUsage = PermissionManager.hasUsageStatsPermission(context)
            permAlarm = PermissionManager.hasExactAlarmPermission(context)
            permShizuku = PermissionManager.isShizukuGranted()
            permPostNotif = PermissionManager.hasPostNotifications(context)
            permCamera = PermissionManager.hasCamera(context)
            permAudio = PermissionManager.hasRecordAudio(context)
            delay(2000L)
        }
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permPostNotif = PermissionManager.hasPostNotifications(context)
        permCamera = PermissionManager.hasCamera(context)
        permAudio = PermissionManager.hasRecordAudio(context)
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = JSONObject().apply {
                    put("app", "spectra")
                    put("version", BuildConfig.VERSION_NAME)
                    put("dynamic_color", dynamicColor)
                    put("dark_theme", themeMode)
                    put("amoled_enabled", amoledEnabled)
                    put("bloom_enabled", bloomEnabled)
                    put("ui_style", uiStyleName)
                    put("app_font", appFontName)
                    put("launch_animation_style", launchStyle)
                    put("font_preset", fontPresetName)
                    put("color_style", colorStyleName)
                    put("custom_primary_color", customPrimary)
                    put("icon_style_solid", iconStyleSolid)
                    put("legacy_slider_ui", legacySliderUi)
                    put("shake_torch_enabled", AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false).first())
                    put("twist_camera_enabled", AppPreferences.get(AppPreferences.TWIST_CAMERA_ENABLED, false).first())
                    put("custom_haptics_enabled", AppPreferences.get(AppPreferences.CUSTOM_HAPTICS_ENABLED, false).first())
                    put("haptics_scroll_enabled", AppPreferences.get(AppPreferences.HAPTICS_SCROLL_ENABLED, false).first())
                    put("haptics_tap_intensity", AppPreferences.get(AppPreferences.HAPTICS_TAP_INTENSITY, 150).first())
                    put("haptics_scroll_intensity", AppPreferences.get(AppPreferences.HAPTICS_SCROLL_INTENSITY, 80).first())
                    put("haptics_pattern", AppPreferences.get(AppPreferences.HAPTICS_PATTERN, "Click").first())
                    put("haptics_scroll_pattern", AppPreferences.get(AppPreferences.HAPTICS_SCROLL_PATTERN, "Short").first())
                    put("haptics_excluded_apps", org.json.JSONArray(AppPreferences.get(AppPreferences.HAPTICS_EXCLUDED_APPS, emptySet()).first().toList()))
                    put("double_tap_back_enabled", AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_ENABLED, false).first())
                    put("flip_dnd_enabled", AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false).first())
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toString(2).toByteArray()) }
                }
                SpectraSounds.toastText(context, "Spectra backup saved", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                SpectraSounds.toastText(context, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                }
                val json = JSONObject(text)
                if (json.has("dynamic_color")) AppPreferences.set(AppPreferences.DYNAMIC_COLOR, json.getBoolean("dynamic_color"))
                if (json.has("dark_theme")) AppPreferences.set(AppPreferences.DARK_THEME, json.getInt("dark_theme"))
                if (json.has("amoled_enabled")) AppPreferences.set(AppPreferences.AMOLED_ENABLED, json.getBoolean("amoled_enabled"))
                if (json.has("bloom_enabled")) AppPreferences.set(AppPreferences.BLOOM_ENABLED, json.getBoolean("bloom_enabled"))
                if (json.has("ui_style")) {
                    val resolved = app.spectra.tweaker.ui.glass.UiStyle.resolve(json.getString("ui_style")).name
                    AppPreferences.set(AppPreferences.UI_STYLE, resolved)
                }
                if (json.has("app_font")) AppPreferences.set(AppPreferences.APP_FONT, json.getString("app_font"))
                if (json.has("launch_animation_style")) AppPreferences.set(AppPreferences.LAUNCH_ANIMATION_STYLE, json.getString("launch_animation_style"))
                if (json.has("font_preset")) AppPreferences.set(AppPreferences.FONT_PRESET, json.getString("font_preset"))
                if (json.has("color_style")) AppPreferences.set(AppPreferences.COLOR_STYLE, json.getString("color_style"))
                if (json.has("custom_primary_color")) AppPreferences.set(AppPreferences.CUSTOM_PRIMARY_COLOR, json.getString("custom_primary_color"))
                if (json.has("icon_style_solid")) AppPreferences.set(AppPreferences.ICON_STYLE_SOLID, json.getBoolean("icon_style_solid"))
                if (json.has("legacy_slider_ui")) AppPreferences.set(AppPreferences.LEGACY_SLIDER_UI, json.getBoolean("legacy_slider_ui"))
                if (json.has("shake_torch_enabled")) AppPreferences.set(AppPreferences.SHAKE_TORCH_ENABLED, json.getBoolean("shake_torch_enabled"))
                if (json.has("twist_camera_enabled")) AppPreferences.set(AppPreferences.TWIST_CAMERA_ENABLED, json.getBoolean("twist_camera_enabled"))
                if (json.has("custom_haptics_enabled")) AppPreferences.set(AppPreferences.CUSTOM_HAPTICS_ENABLED, json.getBoolean("custom_haptics_enabled"))
                if (json.has("haptics_scroll_enabled")) AppPreferences.set(AppPreferences.HAPTICS_SCROLL_ENABLED, json.getBoolean("haptics_scroll_enabled"))
                if (json.has("haptics_tap_intensity")) AppPreferences.set(AppPreferences.HAPTICS_TAP_INTENSITY, json.getInt("haptics_tap_intensity").coerceIn(10, 255))
                if (json.has("haptics_scroll_intensity")) AppPreferences.set(AppPreferences.HAPTICS_SCROLL_INTENSITY, json.getInt("haptics_scroll_intensity").coerceIn(10, 255))
                if (json.has("haptics_pattern")) AppPreferences.set(AppPreferences.HAPTICS_PATTERN, json.getString("haptics_pattern"))
                if (json.has("haptics_scroll_pattern")) AppPreferences.set(AppPreferences.HAPTICS_SCROLL_PATTERN, json.getString("haptics_scroll_pattern"))
                json.optJSONArray("haptics_excluded_apps")?.let { list ->
                    AppPreferences.set(AppPreferences.HAPTICS_EXCLUDED_APPS, List(list.length()) { list.getString(it) }.toSet())
                }
                if (!AppPreferences.get(AppPreferences.CUSTOM_HAPTICS_ENABLED, false).first()) {
                    app.spectra.tweaker.features.haptics.SystemTouchHaptics.restore(context)
                }
                if (json.has("double_tap_back_enabled")) AppPreferences.set(AppPreferences.DOUBLE_TAP_BACK_ENABLED, json.getBoolean("double_tap_back_enabled"))
                if (json.has("flip_dnd_enabled")) AppPreferences.set(AppPreferences.FLIP_DND_ENABLED, json.getBoolean("flip_dnd_enabled"))
                SpectraSounds.toastText(context, "Settings restored", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                SpectraSounds.toastText(context, "Restore failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    var showColorPicker by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showBuildInfoSheet by remember { mutableStateOf(false) }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    if (showColorPicker) {
        SpectraColorPickerDialog(
            initialHex = customPrimary.ifBlank { "#6750A4" },
            onDismiss = { showColorPicker = false },
            onColorSelected = { hex ->
                scope.launch {
                    AppPreferences.set(AppPreferences.DYNAMIC_COLOR, false)
                    AppPreferences.set(AppPreferences.CUSTOM_PRIMARY_COLOR, hex)
                }
            },
        )
    }

    if (showResetDialog) {
        PetalBottomSheet(
            onDismissRequest = { showResetDialog = false },
            title = "Reset All Settings?",
        ) {
            Text(
                "This resets all Spectra preferences and theme options back to defaults.",
                style = PetalText.dialogBody,
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetalTonalButton(
                    onClick = { showResetDialog = false },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel", style = PetalText.button)
                }
                PetalButton(
                    onClick = {
                        showResetDialog = false
                        scope.launch {
                            app.spectra.tweaker.features.haptics.SystemTouchHaptics.restore(context)
                            AppPreferences.clearAll()
                            AppPreferences.markWelcomeSeen(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
                            SpectraSounds.toastText(context, "All settings reset", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Reset", style = PetalText.button)
                }
            }
        }
    }

    if (showBuildInfoSheet) {
        val diagText = remember {
            """
            Spectra Build & System Diagnostics
            Version: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})
            Package: ${context.packageName}
            Build Type: ${BuildConfig.BUILD_TYPE}
            UI: Jetpack Compose / Material 3 Expressive
            Android OS: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
            Device: ${Build.MANUFACTURER} ${Build.MODEL}
            ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}
            """.trimIndent()
        }
        PetalBottomSheet(
            onDismissRequest = { showBuildInfoSheet = false },
            title = "Build & System Diagnostics",
        ) {
            Text(diagText, style = PetalText.monoText)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetalTonalButton(
                    onClick = { showBuildInfoSheet = false },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Close", style = PetalText.button)
                }
                PetalButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Spectra Diagnostics", diagText))
                        SpectraSounds.toastText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                        showBuildInfoSheet = false
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Copy", style = PetalText.button)
                }
            }
        }
    }

    SpectraScaffold(
        title = "Settings",
        subtitle = "Material 3 Expressive · v${BuildConfig.VERSION_NAME}",
        pageKey = "spectra_settings",
        onBack = null,
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "sec_theme") {
                PetalSettingsSection(title = "Theme & Color") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Theme Mode", style = PetalText.rowTitle)
                            val themeId = when (themeMode) {
                                1 -> "light"
                                2, 3 -> "dark"
                                else -> "system"
                            }
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("system", "System"),
                                    ExpressiveSegmentItem("light", "Light"),
                                    ExpressiveSegmentItem("dark", "Dark"),
                                ),
                                selectedId = themeId,
                                onItemSelected = { id ->
                                    val mode = when (id) {
                                        "light" -> 1
                                        "dark" -> 2
                                        else -> 0
                                    }
                                    scope.launch { AppPreferences.set(AppPreferences.DARK_THEME, mode) }
                                },
                            )
                        }
                    }

                    PetalSettingsToggleRow(
                        title = "Dynamic Color (Monet)",
                        subtitle = "Adapt palette from your wallpaper",
                        icon = SpectraIcons.Palette,
                        checked = dynamicColor,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.DYNAMIC_COLOR, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )

                    PetalSettingsToggleRow(
                        title = "AMOLED Pure Black",
                        subtitle = "True #000000 window surface in dark mode",
                        icon = SpectraIcons.DarkMode,
                        checked = amoledEnabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.AMOLED_ENABLED, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )

                    PetalGroupContainerCard(position = PetalGroupPosition.MIDDLE) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("UI Style", style = PetalText.rowTitle)
                            val styleOptions = listOf(
                                "M3E" to "M3E",
                                "MIUIX" to "Miuix (beta)",
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                styleOptions.forEach { (key, label) ->
                                    val selected = app.spectra.tweaker.ui.glass.UiStyle.resolve(uiStyleName).name == key
                                    val previewBg = when (key) {
                                        "MIUIX" -> if (MaterialTheme.colorScheme.background == Color.Black) Color(0xFF1C1C1C) else Color(0xFFF5F5F5)
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                    val previewCorner = when (key) {
                                        "MIUIX" -> 12.dp
                                        else -> 16.dp
                                    }
                                    Surface(
                                        onClick = { scope.launch { AppPreferences.set(AppPreferences.UI_STYLE, key) } },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(34.dp)
                                                    .clip(RoundedCornerShape(previewCorner))
                                                    .background(previewBg),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 28.dp, height = 8.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (selected) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                        ),
                                                )
                                            }
                                            Text(
                                                text = label,
                                                style = PetalText.badge,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PetalSettingsToggleRow(
                        title = "Expressive Bloom Background",
                        subtitle = "Morphing Material 3 shapes behind cards",
                        icon = SpectraIcons.AutoAwesome,
                        checked = bloomEnabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.BLOOM_ENABLED, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )

                    PetalGroupContainerCard(position = PetalGroupPosition.MIDDLE) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Launch Animation", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("DEPTH", "Prism Depth"),
                                    ExpressiveSegmentItem("SPECTRUM", "Spectrum Reveal"),
                                ),
                                selectedId = launchStyle,
                                onItemSelected = { id ->
                                    scope.launch { AppPreferences.set(AppPreferences.LAUNCH_ANIMATION_STYLE, id) }
                                },
                            )
                        }
                    }

                    PetalSettingsToggleRow(
                        title = "Expressive Icon Shapes",
                        subtitle = "Cookie, clover & flower badge silhouettes",
                        icon = SpectraIcons.ShapeLine,
                        checked = shapesEnabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.EXPRESSIVE_SHAPES_ENABLED, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )

                    PetalSettingsToggleRow(
                        title = "Expressive Header",
                        subtitle = "Tinted M3E header with decorative accents",
                        icon = SpectraIcons.Palette,
                        checked = expressiveHeaderEnabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.EXPRESSIVE_HEADER_ENABLED, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )

                    PetalSettingsToggleRow(
                        title = "Home Card Watermark Glyphs",
                        subtitle = "Large tinted M3E glyph icons on Home feature cards",
                        icon = SpectraIcons.AutoAwesome,
                        checked = homeWatermarkGlyphs,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.HOME_WATERMARK_GLYPHS_ENABLED, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )

                    PetalGroupContainerCard(position = PetalGroupPosition.MIDDLE) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Holiday theme", style = PetalText.rowTitle)
                            Text("Winter Spectrum decorations. Automatic: 20 December to 2 January.", style = PetalText.rowSubtitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("auto", "Automatic"),
                                    ExpressiveSegmentItem("on", "On"),
                                    ExpressiveSegmentItem("off", "Off"),
                                ),
                                selectedId = holidayTheme,
                                onItemSelected = { id ->
                                    scope.launch { AppPreferences.set(AppPreferences.HOLIDAY_THEME, id) }
                                },
                            )
                        }
                    }

                    PetalSettingsToggleRow(
                        title = "Snow follows tilt",
                        subtitle = "Header flakes lean with your phone. Uses the accelerometer",
                        icon = SpectraIcons.AutoAwesome,
                        checked = holidayTilt,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.HOLIDAY_TILT, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )

                    PetalGroupContainerCard(position = PetalGroupPosition.MIDDLE) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Bento Colors", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("theme", "Theme"),
                                    ExpressiveSegmentItem("soft", "Soft colors"),
                                ),
                                selectedId = bentoColorStyle,
                                onItemSelected = { id ->
                                    scope.launch { AppPreferences.set(AppPreferences.BENTO_COLOR_STYLE, id) }
                                },
                            )
                        }
                    }

                    PetalGroupContainerCard(position = PetalGroupPosition.MIDDLE) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Color Style", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = ColorStyle.entries.map { ExpressiveSegmentItem(it.name, it.label) },
                                selectedId = colorStyleName,
                                onItemSelected = { id ->
                                    scope.launch { AppPreferences.set(AppPreferences.COLOR_STYLE, id) }
                                },
                            )
                        }
                    }

                    PetalGroupRow(
                        icon = SpectraIcons.AutoAwesome,
                        title = "Aurora colours",
                        subtitle = "Christmas Gift: tap to apply",
                        position = PetalGroupPosition.MIDDLE,
                        onClick = { scope.launch { app.spectra.tweaker.ui.launch.applyAuroraColours() } },
                    ) {}

                    PetalGroupRow(
                        icon = SpectraIcons.ColorLens,
                        title = "Custom Seed Accent",
                        subtitle = if (dynamicColor) "Disables Dynamic Color when picked" else customPrimary.ifBlank { "Default seed" },
                        position = PetalGroupPosition.BOTTOM,
                        onClick = { showColorPicker = true },
                    ) {
                        val preview = try {
                            Color(android.graphics.Color.parseColor(customPrimary.ifBlank { "#6750A4" }))
                        } catch (_: Throwable) {
                            MaterialTheme.colorScheme.primary
                        }
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(preview)
                        )
                    }
                }
            }

            item(key = "sec_app_icon") {
                AppIconPickerSection()
            }

            item(key = "sec_blur") {
                val blurPrefs = remember(context) {
                    androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
                }
                val sheetBlurState = rememberPetalBlurState(PetalBlurSurface.SHEETS)
                var blurEnabled by remember { mutableStateOf(blurPrefs.getBoolean(PetalBlurPrefs.KEY_ENABLED, true)) }
                var blurMethod by remember { mutableStateOf(PetalBlurPrefs.method(blurPrefs)) }
                var blurStrength by remember { mutableStateOf(PetalBlurPrefs.strengthDp(blurPrefs)) }
                var blurDim by remember { mutableStateOf(PetalBlurPrefs.dim(blurPrefs)) }
                var backBlurEnabled by remember {
                    mutableStateOf(blurPrefs.getBoolean(PetalBlurSurface.PREDICTIVE_BACK.key, true))
                }
                val activeLabel = when (sheetBlurState.mode) {
                    PetalBlurMode.SYSTEM -> "Active: System Blur"
                    PetalBlurMode.IN_APP -> "Active: In-App Blur"
                    PetalBlurMode.NONE -> "Inactive"
                }

                PetalSettingsSection(title = "Background Blur") {
                    PetalSettingsToggleRow(
                        title = "Navbar Backdrop Blur",
                        subtitle = "Real gaussian blur on the content behind the bottom bar",
                        icon = SpectraIcons.BlurOn,
                        checked = navbarBlur,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.NAVBAR_BLUR_ENABLED, it) } },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalSettingsToggleRow(
                        title = "Header Glass Blur",
                        subtitle = "Header turns see-through and blurs the content under it while you scroll",
                        icon = SpectraIcons.BlurOn,
                        checked = headerBlur,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.HEADER_BLUR_ENABLED, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalSettingsToggleRow(
                        title = "Navbar Tab Labels",
                        subtitle = "Selected tab expands to show its name",
                        icon = SpectraIcons.BlurOn,
                        checked = navbarLabels,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.NAVBAR_LABELS_ENABLED, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    if (LiveActionManager.isSupported()) {
                        PetalSettingsToggleRow(
                            title = "Live Actions",
                            subtitle = "Show status bar Live Updates instead of normal notifications",
                            icon = SpectraIcons.Notifications,
                            checked = liveActionsEnabled,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.LIVE_ACTIONS_ENABLED, it) } },
                            position = PetalGroupPosition.MIDDLE,
                        )
                    }
                    PetalGroupToggleRow(
                        icon = SpectraIcons.BlurOn,
                        title = "Blur Effects",
                        subtitle = if (blurEnabled) "Sheets, dialogs & back gesture \u00B7 $activeLabel" else "Disabled",
                        checked = blurEnabled,
                        onCheckedChange = { enabled ->
                            blurEnabled = enabled
                            blurPrefs.edit().putBoolean(PetalBlurPrefs.KEY_ENABLED, enabled).apply()
                        },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    if (blurEnabled) {
                        PetalGroupContainerCard(position = PetalGroupPosition.MIDDLE) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("Blur Engine", style = PetalText.rowTitle)
                                ExpressiveButtonGroup(
                                    items = PetalBlurMethod.entries.map {
                                        ExpressiveSegmentItem(it.id, it.label)
                                    },
                                    selectedId = blurMethod.id,
                                    onItemSelected = { id ->
                                        val next = PetalBlurMethod.fromId(id)
                                        blurMethod = next
                                        blurPrefs.edit().putString(PetalBlurPrefs.KEY_METHOD, next.id).apply()
                                    },
                                )
                            }
                        }
                        PetalGroupToggleRow(
                            icon = SpectraIcons.BlurOn,
                            title = "Blur During Back Gesture",
                            subtitle = "Depth-blur the screen behind while swiping back",
                            checked = backBlurEnabled,
                            onCheckedChange = { on ->
                                backBlurEnabled = on
                                blurPrefs.edit().putBoolean(PetalBlurSurface.PREDICTIVE_BACK.key, on).apply()
                            },
                            position = PetalGroupPosition.MIDDLE,
                        )
                        PetalGroupSliderRow(
                            icon = SpectraIcons.BlurOn,
                            title = "Blur Strength",
                            valueLabel = "${blurStrength.toInt()} dp",
                            value = blurStrength,
                            onValueChange = { v ->
                                blurStrength = v
                                blurPrefs.edit().putFloat(PetalBlurPrefs.KEY_STRENGTH, v).apply()
                            },
                            valueRange = 4f..PetalBlurPrefs.MAX_STRENGTH_DP,
                            position = PetalGroupPosition.MIDDLE,
                        )
                        PetalGroupSliderRow(
                            icon = SpectraIcons.BlurOn,
                            title = "Backdrop Dim",
                            valueLabel = "${(blurDim * 100).toInt()}%",
                            value = blurDim,
                            onValueChange = { v ->
                                blurDim = v
                                blurPrefs.edit().putFloat(PetalBlurPrefs.KEY_DIM, v).apply()
                            },
                            valueRange = 0f..PetalBlurPrefs.MAX_DIM,
                            position = PetalGroupPosition.BOTTOM,
                        )
                    }
                }
            }

            item(key = "sec_motion") {
                val motionLevel by remember { AppPreferences.get(AppPreferences.MOTION_LEVEL, 0) }.collectAsState(0)
                PetalSettingsSection(title = "Motion") {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Full", "Subtle", "Off").forEachIndexed { level, name ->
                            PetalFilterChip(
                                selected = motionLevel == level,
                                onClick = { scope.launch { AppPreferences.set(AppPreferences.MOTION_LEVEL, level) } },
                                label = { Text(name) },
                            )
                        }
                    }
                }
            }

            item(key = "sec_sounds") {
                PetalSettingsSection(title = "Sound Effects") {
                    PetalSettingsToggleRow(
                        title = "Sound Effects",
                        subtitle = "Soft sounds for taps, switches, navigation and results",
                        icon = SpectraIcons.VolumeUp,
                        checked = sfxEnabled,
                        onCheckedChange = {
                            scope.launch { AppPreferences.set(AppPreferences.SFX_ENABLED, it) }
                            if (it) SpectraSounds.preview(Sfx.TOGGLE_ON, sfxVolume)
                        },
                        position = PetalGroupPosition.TOP,
                    )
                    if (sfxEnabled) {
                        PetalGroupSliderRow(
                            icon = SpectraIcons.VolumeUp,
                            title = "Volume",
                            subtitle = "Follows your media volume",
                            valueLabel = "${(sfxVolume * 100).toInt()}%",
                            value = sfxVolume,
                            onValueChange = { v -> scope.launch { AppPreferences.set(AppPreferences.SFX_VOLUME, v) } },
                            onValueChangeFinished = { SpectraSounds.preview(Sfx.SELECT, sfxVolume) },
                            position = PetalGroupPosition.MIDDLE,
                        )
                        PetalSettingsToggleRow(
                            title = "Tap Sounds",
                            subtitle = "Buttons, rows and cards",
                            icon = SpectraIcons.TouchApp,
                            checked = sfxTaps,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.SFX_TAPS, it) }
                                if (it) SpectraSounds.preview(Sfx.CLICK, sfxVolume)
                            },
                            position = PetalGroupPosition.MIDDLE,
                        )
                        PetalSettingsToggleRow(
                            title = "Switch & Slider Sounds",
                            subtitle = "Toggles, chips, segmented buttons and sliders",
                            icon = SpectraIcons.TouchApp,
                            checked = sfxToggles,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.SFX_TOGGLES, it) }
                                if (it) SpectraSounds.preview(Sfx.TOGGLE_ON, sfxVolume)
                            },
                            position = PetalGroupPosition.MIDDLE,
                        )
                        PetalSettingsToggleRow(
                            title = "Navigation Sounds",
                            subtitle = "Bottom bar, back gesture, dialogs and sheets",
                            icon = SpectraIcons.TouchApp,
                            checked = sfxNav,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.SFX_NAV, it) }
                                if (it) SpectraSounds.preview(Sfx.NAV, sfxVolume)
                            },
                            position = PetalGroupPosition.MIDDLE,
                        )
                        PetalSettingsToggleRow(
                            title = "Status Sounds",
                            subtitle = "Confirm, refresh, success and error",
                            icon = SpectraIcons.TouchApp,
                            checked = sfxStatus,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.SFX_STATUS, it) }
                                if (it) SpectraSounds.preview(Sfx.SUCCESS, sfxVolume)
                            },
                            position = PetalGroupPosition.BOTTOM,
                        )
                    }
                }
            }

            item(key = "sec_language") {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(androidx.compose.ui.res.stringResource(app.spectra.tweaker.R.string.language_title), style = PetalText.rowTitle)
                        app.spectra.tweaker.ui.m3e.SpectraLanguagePicker()
                    }
                }
            }

            item(key = "sec_fonts") {
                PetalSettingsSection(title = "Typography & Icons") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(SpectraIcons.FontDownload, null, tint = MaterialTheme.colorScheme.primary)
                                Text("Variable Font Family", style = PetalText.rowTitle)
                            }
                            app.spectra.tweaker.ui.m3e.SpectraChoiceGrid(
                                choices = AppFont.entries.map {
                                    app.spectra.tweaker.ui.m3e.SpectraChoice(it.name, it.label, VariableFontFactory.familyFor(it))
                                },
                                selectedId = AppFont.fromName(appFontName).name,
                                onSelect = { id -> scope.launch { AppPreferences.set(AppPreferences.APP_FONT, id) } },
                            )
                            if (appFontName == AppFont.SPECTRA.name) {
                                Text("Variable Axis Preset", style = PetalText.sectionHeader)
                                app.spectra.tweaker.ui.m3e.SpectraChoiceGrid(
                                    choices = GSFlexPreset.entries.map {
                                        app.spectra.tweaker.ui.m3e.SpectraChoice(it.name, it.label)
                                    },
                                    selectedId = GSFlexPreset.fromName(fontPresetName).name,
                                    onSelect = { id -> scope.launch { AppPreferences.set(AppPreferences.FONT_PRESET, id) } },
                                )
                            }
                        }
                    }

                    PetalSettingsToggleRow(
                        title = "Solid Icons",
                        subtitle = "Use solid filled icons and badges across the app",
                        icon = SpectraIcons.Palette,
                        checked = iconStyleSolid,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.ICON_STYLE_SOLID, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )

                    PetalSettingsToggleRow(
                        title = "Legacy Slider UI",
                        subtitle = "Use the old star-thumb slider instead of the pill slider",
                        icon = SpectraIcons.Tune,
                        checked = legacySliderUi,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.LEGACY_SLIDER_UI, it) } },
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
            }

            item(key = "sec_perms") {
                PetalSettingsSection(title = "Permissions") {
                    val permRows = listOf(
                        Triple("Post Notifications", permPostNotif) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permPostNotif) {
                                runtimePermLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                            } else {
                                context.startActivity(
                                    Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        Triple("Accessibility Service", permA11y) { PermissionManager.openAccessibilitySettings(context) },
                        Triple("Display Over Other Apps", permOverlay) { PermissionManager.openOverlaySettings(context) },
                        Triple("Notification Listener", permNotif) { PermissionManager.openNotificationListenerSettings(context) },
                        Triple("Usage Access", permUsage) { PermissionManager.openUsageAccessSettings(context) },
                        Triple("Exact Alarms", permAlarm) { PermissionManager.openExactAlarmSettings(context) },
                        Triple("Shizuku Bridge", permShizuku) { PermissionManager.requestShizukuPermission(context) },
                    )
                    val permIcons = listOf(
                        SpectraIcons.Notifications,
                        SpectraIcons.AccessibilityNew,
                        SpectraIcons.Layers,
                        SpectraIcons.Notifications,
                        SpectraIcons.BarChart,
                        SpectraIcons.Schedule,
                        SpectraIcons.Terminal,
                    )
                    PetalGroup(rowCount = permRows.size + 1) { idx, pos ->
                        if (idx < permRows.size) {
                            val (label, granted, action) = permRows[idx]
                            PetalGroupRow(
                                icon = permIcons[idx],
                                title = label,
                                subtitle = if (granted) "Granted & ready" else "Tap to grant",
                                position = pos,
                                iconContainer = if (granted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                iconTint = if (granted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                onClick = action,
                            )
                        } else {
                            val runtimeGranted = permPostNotif && permCamera && permAudio
                            PetalGroupRow(
                                icon = SpectraIcons.Security,
                                title = "Runtime Permissions",
                                subtitle = if (runtimeGranted) "Camera, Mic & Notifications granted" else "Tap to request Camera, Mic & Notifications",
                                position = pos,
                                iconContainer = if (runtimeGranted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                iconTint = if (runtimeGranted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = {
                                    val perms = buildList {
                                        add(Manifest.permission.CAMERA)
                                        add(Manifest.permission.RECORD_AUDIO)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }.toTypedArray()
                                    runtimePermLauncher.launch(perms)
                                },
                            )
                        }
                    }

                    PetalGroupRow(
                        icon = SpectraIcons.Terminal,
                        title = "Grant All via ADB",
                        subtitle = "Copy one-line adb shell command or run via Shizuku",
                        position = PetalGroupPosition.SINGLE,
                        onClick = { showAdbPermDialog = true },
                    )
                }
            }

            item(key = "sec_data") {
                PetalSettingsSection(title = "Backup & Updates") {
                    PetalSettingsToggleRow(
                        title = "Allow External Automation",
                        subtitle = "Allow Tasker / third-party apps to trigger freeze & lock intents",
                        icon = SpectraIcons.Security,
                        checked = allowExternalAutomation,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.ALLOW_EXTERNAL_AUTOMATION, it) } },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalSettingsToggleRow(
                        title = "Block Screenshots in Spectra",
                        subtitle = "Prevent screenshots & screen recording of Spectra windows",
                        icon = SpectraIcons.Security,
                        checked = screenshotBlock,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREENSHOT_BLOCK_ENABLED, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupNavigationRow(
                        title = "App updates",
                        subtitle = "Check for updates, changelogs and auto-install",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.SystemUpdateAlt,
                        variant = PetalBadgeVariant.PRIMARY,
                        onClick = { navController.navigate(app.spectra.tweaker.ui.navigation.Screen.AppUpdates.route) },
                    )
                    PetalGroupNavigationRow(
                        title = "Rate & Review Spectra",
                        subtitle = "Leave a rating, read what others say",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.Star,
                        variant = PetalBadgeVariant.TERTIARY,
                        onClick = { navController.navigate(app.spectra.tweaker.ui.navigation.Screen.Reviews.route) },
                    )
                    PetalGroupNavigationRow(
                        title = "Widgets",
                        subtitle = "Customise and add home screen widgets",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.Layers,
                        onClick = { navController.navigate(Screen.Widgets.route) },
                    )
                    PetalGroupNavigationRow(
                        title = "Backup Settings",
                        subtitle = "Export Spectra configuration to JSON",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.Backup,
                        variant = PetalBadgeVariant.SECONDARY,
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                            backupLauncher.launch("spectra_backup_$stamp.json")
                        },
                    )
                    PetalGroupNavigationRow(
                        title = "Restore Settings",
                        subtitle = "Import configuration from JSON backup",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.Restore,
                        variant = PetalBadgeVariant.TERTIARY,
                        onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                    )
                    PetalGroupRow(
                        icon = SpectraIcons.DeleteForever,
                        title = "Reset All Settings",
                        subtitle = "Restore factory defaults",
                        position = PetalGroupPosition.BOTTOM,
                        iconContainer = MaterialTheme.colorScheme.errorContainer,
                        iconTint = MaterialTheme.colorScheme.onErrorContainer,
                        danger = true,
                        onClick = { showResetDialog = true },
                    )
                }
            }

            item(key = "sec_developer") {
                PetalSettingsSection(title = "Developer & Community") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(PetalMaterialShapes.Flower.toShape())
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.avatar_developer),
                                        contentDescription = "Developer Profile Picture",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Vanshu (@shreyagarwal72)",
                                        style = PetalText.cardTitle,
                                    )
                                    Text(
                                        text = "Lead Architect & Android Developer",
                                        style = PetalText.rowSubtitle,
                                    )
                                }
                            }

                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("github", "GitHub"),
                                    ExpressiveSegmentItem("tg_channel", "Telegram"),
                                    ExpressiveSegmentItem("tg_dm", "Contact"),
                                ),
                                selectedId = "",
                                onItemSelected = { id ->
                                    when (id) {
                                        "github" -> openExternalUrl("https://github.com/shreyagarwal72")
                                        "tg_channel" -> openExternalUrl("https://t.me/championworkspace")
                                        "tg_dm" -> openExternalUrl("https://t.me/hereyourchampion?text=Hello%20from%20Spectra")
                                    }
                                },
                            )
                        }
                    }

                    PetalGroupContainerCard(position = PetalGroupPosition.BOTTOM) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Developer Created Apps",
                                style = PetalText.rowTitle,
                            )
                            Text(
                                text = "Explore other open-source apps & projects by Vanshu",
                                style = PetalText.rowSubtitle,
                            )
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("petal", "Petal Browser"),
                                    ExpressiveSegmentItem("switcher5g", "Switcher 5G"),
                                ),
                                selectedId = "",
                                onItemSelected = { id ->
                                    when (id) {
                                        "petal" -> openExternalUrl("https://petal-browser.pages.dev")
                                        "switcher5g" -> openExternalUrl("https://switcher5g.pages.dev/")
                                    }
                                },
                            )
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("mellune", "Mellune"),
                                    ExpressiveSegmentItem("nextup", "Nextup Resources"),
                                ),
                                selectedId = "",
                                onItemSelected = { id ->
                                    when (id) {
                                        "mellune" -> openExternalUrl("https://github.com/shreyagarwal72/mellune")
                                        "nextup" -> openExternalUrl("https://nextup-resource.vercel.app")
                                    }
                                },
                            )
                        }
                    }

                    PetalGroupRow(
                        icon = SpectraIcons.Terminal,
                        title = "Grant All via ADB",
                        subtitle = "Copy one-line adb shell command or run via Shizuku",
                        position = PetalGroupPosition.SINGLE,
                        onClick = { showAdbPermDialog = true },
                    )
                }
            }

            item(key = "sec_about") {
                PetalSettingsSection(title = "About Spectra") {
                    PetalGroupNavigationRow(
                        title = "Spectra on GitHub",
                        subtitle = "shreyagarwal72/Spectra · Source code & stars",
                        position = PetalGroupPosition.TOP,
                        icon = SpectraIcons.Code,
                        variant = PetalBadgeVariant.PRIMARY,
                        onClick = { openExternalUrl("https://github.com/shreyagarwal72/Spectra") },
                    )
                    PetalGroupNavigationRow(
                        title = "Releases & Changelog",
                        subtitle = "Download latest builds & view release notes",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.Update,
                        variant = PetalBadgeVariant.SECONDARY,
                        onClick = { openExternalUrl("https://github.com/shreyagarwal72/Spectra/releases") },
                    )
                    PetalGroupNavigationRow(
                        title = "Community Discussions",
                        subtitle = "Share ideas, showcases & feedback",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.Star,
                        variant = PetalBadgeVariant.TERTIARY,
                        onClick = { openExternalUrl("https://github.com/shreyagarwal72/Spectra/discussions") },
                    )
                    PetalGroupNavigationRow(
                        title = "Telegram Channel",
                        subtitle = "Announcements & releases · @unknown_labs",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.Campaign,
                        variant = PetalBadgeVariant.PRIMARY,
                        onClick = { openExternalUrl("https://t.me/unknown_labs") },
                    )
                    PetalGroupNavigationRow(
                        title = "Telegram Support Group",
                        subtitle = "Get help & chat · @championworkspace",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.Groups,
                        variant = PetalBadgeVariant.SECONDARY,
                        onClick = { openExternalUrl("https://t.me/championworkspace") },
                    )
                    PetalGroupNavigationRow(
                        title = "Report Bug / Request Feature",
                        subtitle = "Open an issue on GitHub",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.BugReport,
                        variant = PetalBadgeVariant.SURFACE_TONAL,
                        onClick = { openExternalUrl("https://github.com/shreyagarwal72/Spectra/issues") },
                    )
                    PetalGroupNavigationRow(
                        title = "Build & System Diagnostics",
                        subtitle = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${Build.MODEL}",
                        position = PetalGroupPosition.MIDDLE,
                        icon = SpectraIcons.Info,
                        variant = PetalBadgeVariant.PRIMARY,
                        onClick = { showBuildInfoSheet = true },
                    )
                    PetalGroupNavigationRow(
                        title = "License",
                        subtitle = "GNU General Public License v3.0 or later (GPL-3.0-or-later)",
                        position = PetalGroupPosition.BOTTOM,
                        icon = SpectraIcons.Gavel,
                        variant = PetalBadgeVariant.SECONDARY,
                        onClick = { openExternalUrl("https://github.com/shreyagarwal72/Spectra/blob/main/LICENSE") },
                    )
                }
            }

        }
    }

    if (showAdbPermDialog) {
        PetalDialog(
            onDismissRequest = { showAdbPermDialog = false },
            title = "Grant All via ADB",
            confirmText = "Copy Command",
            onConfirm = {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Spectra ADB Permissions", adbGrantCmd))
                SpectraSounds.toastText(context, "ADB command copied", Toast.LENGTH_SHORT).show()
                showAdbPermDialog = false
            },
            dismissText = "Close",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Run this command from your computer with USB Debugging enabled to grant all Spectra permissions at once:",
                    style = PetalText.rowSubtitle,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = adbGrantCmd,
                        style = PetalText.monoText,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                if (PermissionManager.isShizukuGranted()) {
                    PetalTonalButton(
                        onClick = {
                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                app.spectra.tweaker.shizuku.ShizukuProcessHelper.runCommand(
                                    PermissionManager.buildGrantAllShellScript(context.packageName)
                                )
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    SpectraSounds.toastText(context, "Permissions granted via Shizuku", Toast.LENGTH_SHORT).show()
                                    showAdbPermDialog = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Run via Shizuku", style = PetalText.button) }
                }
            }
        }
    }
}
