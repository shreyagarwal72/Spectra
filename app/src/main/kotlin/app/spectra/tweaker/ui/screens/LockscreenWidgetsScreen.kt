// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.lockscreen.LockscreenAppWidgetHost
import app.spectra.tweaker.features.lockscreen.LockscreenDrawerOverlay
import app.spectra.tweaker.features.lockscreen.LockscreenWidgetItem
import app.spectra.tweaker.features.lockscreen.LockscreenWidgetsConfig
import app.spectra.tweaker.features.lockscreen.LockscreenWidgetsContent
import app.spectra.tweaker.features.lockscreen.LockscreenWidgetsOverlay
import app.spectra.tweaker.features.lockscreen.LockscreenWidgetsPrefs
import app.spectra.tweaker.features.lockscreen.PageIndicatorMode
import app.spectra.tweaker.features.lockscreen.WidgetItemKind
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalSliderRow
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

private enum class WidgetTarget { FRAME, DRAWER }

private data class WidgetProviderEntry(
    val info: AppWidgetProviderInfo,
    val label: String,
    val pkgLabel: String,
)

private data class ShortcutAppEntry(
    val packageName: String,
    val label: String,
)

@Composable
fun LockscreenWidgetsScreen(navController: NavController) {
    val context = LocalContext.current
    var cfg by remember { mutableStateOf(LockscreenWidgetsPrefs.load(context)) }

    fun update(block: (LockscreenWidgetsConfig) -> LockscreenWidgetsConfig) {
        val next = block(cfg)
        cfg = next
        LockscreenWidgetsPrefs.save(context, next)
        LockscreenDrawerOverlay.syncHandle(context, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
    }

    var pickerTarget by remember { mutableStateOf<WidgetTarget?>(null) }
    var shortcutTarget by remember { mutableStateOf<WidgetTarget?>(null) }
    var editingItem by remember { mutableStateOf<Pair<WidgetTarget, LockscreenWidgetItem>?>(null) }
    var showHideAppsSheet by remember { mutableStateOf(false) }

    var pendingBindId by remember { mutableIntStateOf(-1) }
    var pendingBindInfo by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var pendingBindTarget by remember { mutableStateOf(WidgetTarget.FRAME) }

    var providers by remember { mutableStateOf<List<WidgetProviderEntry>>(emptyList()) }
    var apps by remember { mutableStateOf<List<ShortcutAppEntry>>(emptyList()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val awm = AppWidgetManager.getInstance(context)
            val loadedProviders = awm.installedProviders.map { info ->
                val lbl = runCatching { info.loadLabel(pm) }.getOrDefault(info.provider.shortClassName)
                val pkgLbl = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                }.getOrDefault(info.provider.packageName)
                WidgetProviderEntry(info, lbl, pkgLbl)
            }.sortedBy { it.pkgLabel.lowercase() }

            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val loadedApps = pm.queryIntentActivities(mainIntent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .distinct()
                .map { pkg ->
                    val lbl = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                    ShortcutAppEntry(pkg, lbl)
                }.sortedBy { it.label.lowercase() }

            withContext(Dispatchers.Main) {
                providers = loadedProviders
                apps = loadedApps
            }
        }
    }

    fun commitAddedWidget(target: WidgetTarget, id: Int, info: AppWidgetProviderInfo) {
        val lbl = runCatching { info.loadLabel(context.packageManager) }.getOrDefault(info.provider.shortClassName)
        val item = LockscreenWidgetItem(
            id = UUID.randomUUID().toString(),
            kind = WidgetItemKind.APP_WIDGET,
            label = lbl,
            appWidgetId = id,
            provider = info.provider.flattenToString(),
            packageName = info.provider.packageName,
            colSpan = 1,
            rowSpan = 1,
        )
        update { c ->
            if (target == WidgetTarget.FRAME) c.copy(frameItems = c.frameItems + item)
            else c.copy(drawerItems = c.drawerItems + item)
        }
        SpectraSounds.toastText(context, "Added \"$lbl\"", Toast.LENGTH_SHORT).show()
    }

    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val info = pendingBindInfo
        val id = pendingBindId
        val target = pendingBindTarget
        pendingBindId = -1
        pendingBindInfo = null
        if (res.resultCode == Activity.RESULT_OK && info != null && id >= 0) {
            commitAddedWidget(target, id, info)
        } else if (id >= 0) {
            LockscreenAppWidgetHost.deleteId(context, id)
        }
    }

    fun tryAddWidget(target: WidgetTarget, info: AppWidgetProviderInfo) {
        val id = LockscreenAppWidgetHost.allocateId(context)
        val awm = AppWidgetManager.getInstance(context)
        val bound = awm.bindAppWidgetIdIfAllowed(id, info.provider)
        if (bound) {
            commitAddedWidget(target, id, info)
        } else {
            pendingBindId = id
            pendingBindInfo = info
            pendingBindTarget = target
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            }
            runCatching { bindLauncher.launch(bindIntent) }.onFailure {
                LockscreenAppWidgetHost.deleteId(context, id)
                SpectraSounds.toastText(context, "Could not bind widget", Toast.LENGTH_SHORT).show()
            }
        }
    }

    pickerTarget?.let { target ->
        WidgetProviderPickerSheet(
            providers = providers,
            onDismiss = { pickerTarget = null },
            onSelect = { entry ->
                pickerTarget = null
                tryAddWidget(target, entry.info)
            },
        )
    }

    shortcutTarget?.let { target ->
        ShortcutAppPickerSheet(
            apps = apps,
            onDismiss = { shortcutTarget = null },
            onSelect = { app ->
                shortcutTarget = null
                val item = LockscreenWidgetItem(
                    id = UUID.randomUUID().toString(),
                    kind = WidgetItemKind.SHORTCUT,
                    label = app.label,
                    packageName = app.packageName,
                )
                update { c ->
                    if (target == WidgetTarget.FRAME) c.copy(frameItems = c.frameItems + item)
                    else c.copy(drawerItems = c.drawerItems + item)
                }
            },
        )
    }

    editingItem?.let { (target, item) ->
        EditWidgetItemSheet(
            item = item,
            maxCols = if (target == WidgetTarget.FRAME) cfg.frameCols else cfg.drawerCols,
            onDismiss = { editingItem = null },
            onUpdate = { updated ->
                editingItem = null
                update { c ->
                    if (target == WidgetTarget.FRAME) {
                        c.copy(frameItems = c.frameItems.map { if (it.id == updated.id) updated else it })
                    } else {
                        c.copy(drawerItems = c.drawerItems.map { if (it.id == updated.id) updated else it })
                    }
                }
            },
            onMove = { delta ->
                update { c ->
                    val list = (if (target == WidgetTarget.FRAME) c.frameItems else c.drawerItems).toMutableList()
                    val idx = list.indexOfFirst { it.id == item.id }
                    val nextIdx = (idx + delta).coerceIn(0, (list.size - 1).coerceAtLeast(0))
                    if (idx >= 0 && nextIdx != idx) {
                        val moved = list.removeAt(idx)
                        list.add(nextIdx, moved)
                    }
                    if (target == WidgetTarget.FRAME) c.copy(frameItems = list) else c.copy(drawerItems = list)
                }
            },
            onDelete = {
                editingItem = null
                if (item.appWidgetId >= 0) LockscreenAppWidgetHost.deleteId(context, item.appWidgetId)
                update { c ->
                    if (target == WidgetTarget.FRAME) c.copy(frameItems = c.frameItems.filterNot { it.id == item.id })
                    else c.copy(drawerItems = c.drawerItems.filterNot { it.id == item.id })
                }
            },
        )
    }

    if (showHideAppsSheet) {
        HideOnAppsSheet(
            apps = apps,
            selected = cfg.hideOnApps,
            onDismiss = { showHideAppsSheet = false },
            onToggle = { pkg ->
                update { c ->
                    val next = if (pkg in c.hideOnApps) c.hideOnApps - pkg else c.hideOnApps + pkg
                    c.copy(hideOnApps = next)
                }
            },
        )
    }

    SpectraScaffold(
        title = "Lock Screen Widgets",
        subtitle = "Android Widgets, Glanceable Cards & Side Drawer",
        pageKey = "lockscreen_widgets",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Lock Screen Widgets",
                    subtitle = "Host any Android widget, app shortcut & Spectra M3E glanceables on your lock screen and side drawer",
                    statusText = when {
                        cfg.enabled && cfg.drawerEnabled -> "Frame + Drawer"
                        cfg.enabled -> "Frame Active"
                        cfg.drawerEnabled -> "Drawer Active"
                        else -> "Off"
                    },
                    icon = Icons.Rounded.Widgets,
                    statusActive = cfg.enabled || cfg.drawerEnabled,
                )
            }

            item(key = "preview") {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    SpectraExpressiveTheme(darkTheme = true) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(vertical = 12.dp),
                        ) {
                            LockscreenWidgetsContent(cfg = cfg, previewMode = true)
                        }
                    }
                }
            }

            item(key = "test_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PetalButton(
                        onClick = {
                            update { it.copy(enabled = true) }
                            LockscreenWidgetsOverlay.show(context, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Widgets, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Frame", style = PetalText.button)
                    }
                    PetalTonalButton(
                        onClick = { LockscreenWidgetsOverlay.dismiss(context) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Dismiss", style = PetalText.button) }
                }
            }

            item(key = "master") {
                PetalSettingsSection(title = "Overlay & Security") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Widgets,
                            title = "Enable Lock Screen Frame",
                            subtitle = "Show the widget frame on lock screen via Accessibility",
                            checked = cfg.enabled,
                            onCheckedChange = { v -> update { it.copy(enabled = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.PhoneAndroid,
                            title = "Enable Side Widget Drawer",
                            subtitle = "Swipe-in edge handle to open widgets anywhere",
                            checked = cfg.drawerEnabled,
                            onCheckedChange = { v -> update { it.copy(drawerEnabled = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Lock,
                            title = "Lock Frame Position",
                            subtitle = "Prevent long-press dragging and resizing on the overlay",
                            checked = cfg.lockWidgetFrame,
                            onCheckedChange = { v -> update { it.copy(lockWidgetFrame = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.TouchApp,
                            title = "Touch Protection",
                            subtitle = "Require an initial tap to arm touches on the lock screen",
                            checked = cfg.touchProtection,
                            onCheckedChange = { v -> update { it.copy(touchProtection = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Security,
                            title = "Require Unlock for Sensitive",
                            subtitle = "Guard DND and camera shortcuts while keyguard is locked",
                            checked = cfg.requireUnlockForSensitive,
                            onCheckedChange = { v -> update { it.copy(requireUnlockForSensitive = v) } },
                        )
                    }
                }
            }

            item(key = "frame_widgets") {
                PetalSettingsSection(title = "Frame Widgets & Shortcuts") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.Add,
                            title = "Add Android Widget",
                            subtitle = "Host any installed home-screen widget in the lock frame",
                            actionLabel = "Add",
                            onClick = { pickerTarget = WidgetTarget.FRAME },
                        )
                        action(
                            icon = Icons.Rounded.Apps,
                            title = "Add App Shortcut",
                            subtitle = "Quick-launch any app from the widget frame",
                            actionLabel = "Add",
                            onClick = { shortcutTarget = WidgetTarget.FRAME },
                        )
                        cfg.frameItems.forEach { item ->
                            action(
                                icon = if (item.kind == WidgetItemKind.SHORTCUT) Icons.Rounded.Apps else Icons.Rounded.Widgets,
                                title = item.label,
                                subtitle = "${item.colSpan}×${item.rowSpan} · ${item.kind.id.replace('_', ' ')}",
                                actionLabel = "Edit",
                                onClick = { editingItem = WidgetTarget.FRAME to item },
                            )
                        }
                    }
                }
            }

            item(key = "glanceables") {
                PetalSettingsSection(title = "Built-in M3E Glanceables") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Battery Card",
                            subtitle = "Level & charging status",
                            checked = cfg.showBattery,
                            onCheckedChange = { v -> update { it.copy(showBattery = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.MusicNote,
                            title = "Now Playing Card",
                            subtitle = "Album art, animated bars & playback controls",
                            checked = cfg.showMedia,
                            onCheckedChange = { v -> update { it.copy(showMedia = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Alarm,
                            title = "Next Alarm Card",
                            checked = cfg.showAlarm,
                            onCheckedChange = { v -> update { it.copy(showAlarm = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.EditNote,
                            title = "Quick Note Card",
                            checked = cfg.showNote,
                            onCheckedChange = { v -> update { it.copy(showNote = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.ToggleOn,
                            title = "Quick-Toggle Pills",
                            subtitle = "Flashlight, DND, Camera & Hub",
                            checked = cfg.showQuickToggles,
                            onCheckedChange = { v -> update { it.copy(showQuickToggles = v) } },
                        )
                    }
                }
            }

            item(key = "layout_appearance") {
                PetalSettingsSection(title = "Frame Layout & Appearance") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Grid Columns (${cfg.frameCols})", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = (1..4).map { ExpressiveSegmentItem(it.toString(), "$it Col") },
                                selectedId = cfg.frameCols.toString(),
                                onItemSelected = { id -> id.toIntOrNull()?.let { v -> update { it.copy(frameCols = v) } } },
                            )
                            Text("Page Indicator", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem(PageIndicatorMode.AUTO, "Auto"),
                                    ExpressiveSegmentItem(PageIndicatorMode.ALWAYS, "Always"),
                                    ExpressiveSegmentItem(PageIndicatorMode.HIDDEN, "Hidden"),
                                ),
                                selectedId = cfg.pageIndicatorBehavior,
                                onItemSelected = { mode -> update { it.copy(pageIndicatorBehavior = mode) } },
                            )
                        }
                    }
                    PetalGroupContainerCard(position = PetalGroupPosition.MIDDLE) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PetalSliderRow(
                                title = "Frame Width",
                                valueLabel = "${cfg.frameWidthDp} dp",
                                value = cfg.frameWidthDp.toFloat(),
                                onValueChange = { v -> update { it.copy(frameWidthDp = v.roundToInt()) } },
                                valueRange = 220f..440f,
                            )
                            PetalSliderRow(
                                title = "Top Offset",
                                valueLabel = "${cfg.topOffsetDp} dp",
                                value = cfg.topOffsetDp.toFloat(),
                                onValueChange = { v -> update { it.copy(topOffsetDp = v.roundToInt()) } },
                                valueRange = 40f..560f,
                            )
                            PetalSliderRow(
                                title = "Frame Corner Radius",
                                valueLabel = "${cfg.cornerRadiusDp} dp",
                                value = cfg.cornerRadiusDp.toFloat(),
                                onValueChange = { v -> update { it.copy(cornerRadiusDp = v.roundToInt()) } },
                                valueRange = 0f..36f,
                            )
                            PetalSliderRow(
                                title = "Widget Corner Radius",
                                valueLabel = "${cfg.widgetCornerRadiusDp} dp",
                                value = cfg.widgetCornerRadiusDp.toFloat(),
                                onValueChange = { v -> update { it.copy(widgetCornerRadiusDp = v.roundToInt()) } },
                                valueRange = 0f..28f,
                            )
                            PetalSliderRow(
                                title = "Opacity",
                                valueLabel = "${(cfg.alpha * 100).roundToInt()}%",
                                value = cfg.alpha,
                                onValueChange = { v -> update { it.copy(alpha = v) } },
                                valueRange = 0.25f..1.0f,
                            )
                        }
                    }
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.BlurOn,
                            title = "Blur Background",
                            subtitle = "Live window blur behind the widget frame (Android 12+)",
                            checked = cfg.blurBackground,
                            onCheckedChange = { v -> update { it.copy(blurBackground = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.VisibilityOff,
                            title = "Masked Mode",
                            subtitle = "Transparent wallpaper-tinted scrim instead of solid surface",
                            checked = cfg.maskedMode,
                            onCheckedChange = { v -> update { it.copy(maskedMode = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Widgets,
                            title = "Remember Last Page",
                            checked = cfg.rememberPosition,
                            onCheckedChange = { v -> update { it.copy(rememberPosition = v) } },
                        )
                    }
                }
            }

            item(key = "visibility_rules") {
                PetalSettingsSection(title = "Visibility & Context Rules") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Lock,
                            title = "Show on Main Lock Screen",
                            checked = cfg.showOnMainLockScreen,
                            onCheckedChange = { v -> update { it.copy(showOnMainLockScreen = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Widgets,
                            title = "Show in Notification Shade",
                            checked = cfg.showInNotificationCenter,
                            onCheckedChange = { v -> update { it.copy(showInNotificationCenter = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Security,
                            title = "Hide on Security / PIN Page",
                            checked = cfg.hideOnSecurityPage,
                            onCheckedChange = { v -> update { it.copy(hideOnSecurityPage = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.NotificationsOff,
                            title = "Hide When Notifications Present",
                            checked = cfg.hideOnNotifications,
                            onCheckedChange = { v -> update { it.copy(hideOnNotifications = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.VisibilityOff,
                            title = "Hide When Shade Expanded",
                            checked = cfg.hideOnNotificationShade,
                            onCheckedChange = { v -> update { it.copy(hideOnNotificationShade = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.ScreenRotation,
                            title = "Hide in Landscape",
                            checked = cfg.hideInLandscape,
                            onCheckedChange = { v -> update { it.copy(hideInLandscape = v) } },
                        )
                        action(
                            icon = Icons.Rounded.Apps,
                            title = "Hide on Specific Apps",
                            subtitle = if (cfg.hideOnApps.isEmpty()) "None selected" else "${cfg.hideOnApps.size} app(s) hidden",
                            actionLabel = "Choose",
                            onClick = { showHideAppsSheet = true },
                        )
                    }
                }
            }

            item(key = "drawer_settings") {
                PetalSettingsSection(title = "Side Widget Drawer") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Handle Side", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("left", "Left"),
                                    ExpressiveSegmentItem("right", "Right"),
                                ),
                                selectedId = cfg.drawerHandleSide,
                                onItemSelected = { side -> update { it.copy(drawerHandleSide = side) } },
                            )
                            PetalSliderRow(
                                title = "Handle Vertical Position",
                                valueLabel = "${(cfg.drawerHandleYPercent * 100).roundToInt()}%",
                                value = cfg.drawerHandleYPercent,
                                onValueChange = { v -> update { it.copy(drawerHandleYPercent = v) } },
                                valueRange = 0.15f..0.85f,
                            )
                            PetalSliderRow(
                                title = "Handle Height",
                                valueLabel = "${cfg.drawerHandleHeightDp} dp",
                                value = cfg.drawerHandleHeightDp.toFloat(),
                                onValueChange = { v -> update { it.copy(drawerHandleHeightDp = v.roundToInt()) } },
                                valueRange = 48f..180f,
                            )
                        }
                    }
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.Add,
                            title = "Add Widget to Drawer",
                            subtitle = "${cfg.drawerItems.size} widget(s) in drawer",
                            actionLabel = "Add",
                            onClick = { pickerTarget = WidgetTarget.DRAWER },
                        )
                        action(
                            icon = Icons.Rounded.Apps,
                            title = "Add Shortcut to Drawer",
                            actionLabel = "Add",
                            onClick = { shortcutTarget = WidgetTarget.DRAWER },
                        )
                        action(
                            icon = Icons.Rounded.Widgets,
                            title = "Open Drawer Preview",
                            actionLabel = "Open",
                            onClick = { LockscreenDrawerOverlay.openDrawer(context, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) },
                        )
                        cfg.drawerItems.forEach { item ->
                            action(
                                icon = if (item.kind == WidgetItemKind.SHORTCUT) Icons.Rounded.Apps else Icons.Rounded.Widgets,
                                title = item.label,
                                subtitle = "${item.colSpan}×${item.rowSpan} · Drawer",
                                actionLabel = "Edit",
                                onClick = { editingItem = WidgetTarget.DRAWER to item },
                            )
                        }
                        toggle(
                            icon = Icons.Rounded.BlurOn,
                            title = "Drawer Background Blur",
                            checked = cfg.drawerBlurBackground,
                            onCheckedChange = { v -> update { it.copy(drawerBlurBackground = v) } },
                        )
                        toggle(
                            icon = Icons.Rounded.TouchApp,
                            title = "Close Drawer on Empty Tap",
                            checked = cfg.drawerCloseOnEmptyTap,
                            onCheckedChange = { v -> update { it.copy(drawerCloseOnEmptyTap = v) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetProviderPickerSheet(
    providers: List<WidgetProviderEntry>,
    onDismiss: () -> Unit,
    onSelect: (WidgetProviderEntry) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(providers, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) providers else providers.filter {
            it.label.lowercase().contains(q) || it.pkgLabel.lowercase().contains(q)
        }
    }
    PetalBottomSheet(onDismissRequest = onDismiss, title = "Add Android Widget") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PetalGroupTextFieldRow(
                icon = Icons.Rounded.Search,
                label = "Search widgets or apps",
                value = query,
                onValueChange = { query = it },
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { it.info.provider.flattenToString() }) { entry ->
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.Widgets,
                            title = entry.label,
                            subtitle = entry.pkgLabel,
                            actionLabel = "Add",
                            onClick = { onSelect(entry) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutAppPickerSheet(
    apps: List<ShortcutAppEntry>,
    onDismiss: () -> Unit,
    onSelect: (ShortcutAppEntry) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }
    PetalBottomSheet(onDismissRequest = onDismiss, title = "Add App Shortcut") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PetalGroupTextFieldRow(
                icon = Icons.Rounded.Search,
                label = "Search apps",
                value = query,
                onValueChange = { query = it },
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.Apps,
                            title = app.label,
                            subtitle = app.packageName,
                            actionLabel = "Add",
                            onClick = { onSelect(app) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditWidgetItemSheet(
    item: LockscreenWidgetItem,
    maxCols: Int,
    onDismiss: () -> Unit,
    onUpdate: (LockscreenWidgetItem) -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    var colSpan by remember { mutableIntStateOf(item.colSpan.coerceIn(1, maxCols)) }
    var rowSpan by remember { mutableIntStateOf(item.rowSpan.coerceIn(1, 3)) }

    PetalBottomSheet(onDismissRequest = onDismiss, title = item.label) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Column Span ($colSpan / $maxCols)", style = PetalText.rowTitle)
            ExpressiveButtonGroup(
                items = (1..maxCols.coerceAtLeast(1)).map { ExpressiveSegmentItem(it.toString(), "$it Col") },
                selectedId = colSpan.toString(),
                onItemSelected = { id -> id.toIntOrNull()?.let { colSpan = it } },
            )
            Text("Height Span ($rowSpan)", style = PetalText.rowTitle)
            ExpressiveButtonGroup(
                items = (1..3).map { ExpressiveSegmentItem(it.toString(), "${it}× Height") },
                selectedId = rowSpan.toString(),
                onItemSelected = { id -> id.toIntOrNull()?.let { rowSpan = it } },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetalTonalButton(onClick = { onMove(-1) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.ArrowUpward, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Move Up", style = PetalText.button)
                }
                PetalTonalButton(onClick = { onMove(1) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.ArrowDownward, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Move Down", style = PetalText.button)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetalTonalButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", style = PetalText.button)
                }
                PetalButton(
                    onClick = { onUpdate(item.copy(colSpan = colSpan, rowSpan = rowSpan)) },
                    modifier = Modifier.weight(1f),
                ) { Text("Save", style = PetalText.button) }
            }
        }
    }
}

@Composable
private fun HideOnAppsSheet(
    apps: List<ShortcutAppEntry>,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onToggle: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }
    PetalBottomSheet(onDismissRequest = onDismiss, title = "Hide on Apps") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PetalGroupTextFieldRow(
                icon = Icons.Rounded.Search,
                label = "Search apps",
                value = query,
                onValueChange = { query = it },
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    PetalSettingsToggleRow(
                        icon = Icons.Rounded.Apps,
                        title = app.label,
                        subtitle = app.packageName,
                        checked = app.packageName in selected,
                        onCheckedChange = { onToggle(app.packageName) },
                    )
                }
            }
        }
    }
}
