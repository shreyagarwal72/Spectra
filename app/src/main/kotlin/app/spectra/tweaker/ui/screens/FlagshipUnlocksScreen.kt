// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.flagship.FlagshipUnlocksHelper
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.flagship.OemCategory
import app.spectra.tweaker.features.flagship.OplusEffectsHelper
import app.spectra.tweaker.features.flagship.FlagshipTweak
import app.spectra.tweaker.ui.m3e.FlagshipTweakPreview
import app.spectra.tweaker.ui.m3e.OplusAodPreview
import app.spectra.tweaker.ui.m3e.OplusEffectPreview
import androidx.compose.foundation.clickable
import androidx.compose.material3.RadioButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalSwitch
import androidx.compose.runtime.collectAsState
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSplitButton
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraPullToRefreshBox
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.LocalSpectraHeaderHeight
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch

@Composable
fun FlagshipUnlocksScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedOem by remember { mutableStateOf(FlagshipUnlocksHelper.detectDefaultOem()) }
    var shizukuReady by remember { mutableStateOf(ShizukuManager.isReady()) }
    var isBusy by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var writeBlocked by remember { mutableStateOf(false) }
    var showActionsSheet by remember { mutableStateOf(false) }
    val tweakStates = remember { mutableStateMapOf<String, Boolean>() }
    val effectStates = remember { mutableStateMapOf<String, Boolean>() }
    val appInstalled = remember { mutableStateMapOf<String, Boolean>() }
    val restoreOnBoot by AppPreferences.get(AppPreferences.OPLUS_FX_RESTORE_ON_BOOT, true).collectAsState(true)
    val restartUiAfterChange by AppPreferences.get(AppPreferences.OPLUS_FX_RESTART_UI, true).collectAsState(true)

    val visibleTweaks = remember(selectedOem) {
        FlagshipUnlocksHelper.allTweaks.filter { it.oem == selectedOem }
    }

    fun refreshStates() {
        shizukuReady = ShizukuManager.isReady()
        if (!shizukuReady) return
        scope.launch {
            isRefreshing = true
            FlagshipUnlocksHelper.probeSettingsWrite()
            writeBlocked = FlagshipUnlocksHelper.permissionBlocked
            val map = FlagshipUnlocksHelper.readStates(FlagshipUnlocksHelper.allTweaks)
            tweakStates.clear()
            tweakStates.putAll(map)
            effectStates.clear()
            effectStates.putAll(OplusEffectsHelper.readStates())
            OplusEffectsHelper.hiddenAiApps.forEach { appInstalled[it.packageName] = OplusEffectsHelper.isInstalled(it.packageName) }
            isRefreshing = false
        }
    }

    fun toggleTweak(tweak: FlagshipTweak, enable: Boolean) {
        scope.launch {
            val ok = FlagshipUnlocksHelper.applyTweak(tweak, enable)
            if (ok) {
                tweakStates[tweak.id] = enable
                if (restartUiAfterChange && (tweak.requiresSystemUiReload || tweak.oem == OemCategory.OPLUS)) {
                    if (!FlagshipUnlocksHelper.reloadSystemUi()) {
                        SpectraSounds.toastText(context, "Saved, but System UI did not restart — use Force Stop", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                writeBlocked = FlagshipUnlocksHelper.permissionBlocked
                SpectraSounds.toastText(context, FlagshipUnlocksHelper.lastError ?: "Failed to apply ${tweak.title}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (showActionsSheet) {
        PetalBottomSheet(
            onDismissRequest = { showActionsSheet = false },
            title = "Flagship Actions",
        ) {
            PetalRowGroup {
                action(
                    icon = SpectraIcons.RestartAlt,
                    title = "Reset ${selectedOem.label} to Stock",
                    subtitle = "Revert all overrides in this tab back to OEM defaults",
                    actionLabel = "Reset",
                    enabled = shizukuReady && !isBusy,
                    onClick = {
                        showActionsSheet = false
                        isBusy = true
                        scope.launch {
                            val count = FlagshipUnlocksHelper.applyBatch(visibleTweaks, enable = false)
                            if (restartUiAfterChange && visibleTweaks.any { it.requiresSystemUiReload || it.oem == OemCategory.OPLUS }) FlagshipUnlocksHelper.reloadSystemUi()
                            refreshStates()
                            isBusy = false
                            SpectraSounds.toastText(context, "Reset $count tweaks to stock", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                action(
                    icon = SpectraIcons.Terminal,
                    title = "Reload SystemUI",
                    subtitle = "Restart SystemUI so Gauss blur, keyguard & capsule props apply",
                    actionLabel = "Reload",
                    enabled = shizukuReady && !isBusy,
                    onClick = {
                        showActionsSheet = false
                        scope.launch {
                            val ok = FlagshipUnlocksHelper.reloadSystemUi()
                            SpectraSounds.toastText(
                                context,
                                if (ok) "SystemUI reloaded" else "Failed to reload SystemUI — check Shizuku",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
            }
        }
    }

    LaunchedEffect(Unit) { refreshStates() }

    val enabledInTab = visibleTweaks.count { tweakStates[it.id] == true }

    SpectraScaffold(
        title = "Flagship Unlocks",
        subtitle = "Z Tweaks & multi-OEM overrides",
        pageKey = "flagship_unlocks",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = SpectraIcons.Refresh,
                contentDescription = "Refresh states",
                onClick = { refreshStates() },
            )
        }, contentBehindNavBar = true) { padding ->
        SpectraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { refreshStates() },
            modifier = Modifier.fillMaxSize().padding(padding).padding(top = LocalSpectraHeaderHeight.current),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = spectraNavBarContentPadding(includeHeader = false),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "${Build.BRAND.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
                    subtitle = "${selectedOem.label} · $enabledInTab of ${visibleTweaks.size} unlocked",
                    statusText = if (shizukuReady) "Shizuku Ready" else "Shizuku Needed",
                    icon = SpectraIcons.AutoAwesome,
                    statusActive = shizukuReady && enabledInTab > 0,
                )
            }

            if (!shizukuReady) {
                item(key = "shizuku_warn") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Shizuku Permission Required",
                        subtitle = "Flagship Unlocks executes privileged settings & system properties via Shizuku without root.",
                        isError = true,
                        actionLabel = if (ShizukuManager.isRunning()) "Grant" else "Setup",
                        onAction = {
                            if (ShizukuManager.isRunning()) {
                                ShizukuManager.requestPermission()
                            } else {
                                SpectraSounds.toastText(context, "Start Shizuku service first", Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }
            }

            item(key = "oem_chips") {
                ExpressiveButtonGroup(
                    items = listOf(
                        ExpressiveSegmentItem(OemCategory.OPLUS.name, "Oplus"),
                        ExpressiveSegmentItem(OemCategory.XIAOMI.name, "HyperOS"),
                        ExpressiveSegmentItem(OemCategory.SAMSUNG.name, "One UI"),
                        ExpressiveSegmentItem(OemCategory.PIXEL.name, "Pixel"),
                        ExpressiveSegmentItem(OemCategory.UNIVERSAL.name, "All"),
                    ),
                    selectedId = selectedOem.name,
                    onItemSelected = { id -> selectedOem = OemCategory.valueOf(id) },
                )
            }

            item(key = "batch_actions") {
                PetalSplitButton(
                    primaryLabel = "Apply All (${visibleTweaks.size})",
                    primaryIcon = SpectraIcons.Bolt,
                    onPrimaryClick = {
                        if (!shizukuReady || isBusy) return@PetalSplitButton
                        isBusy = true
                        scope.launch {
                            val count = FlagshipUnlocksHelper.applyBatch(visibleTweaks, enable = true)
                            if (restartUiAfterChange && visibleTweaks.any { it.requiresSystemUiReload || it.oem == OemCategory.OPLUS }) FlagshipUnlocksHelper.reloadSystemUi()
                            refreshStates()
                            isBusy = false
                            SpectraSounds.toastText(context, "Applied $count/${visibleTweaks.size} flagship tweaks", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onSecondaryClick = { showActionsSheet = true },
                    enabled = shizukuReady && !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (selectedOem == OemCategory.OPLUS) {
                if (writeBlocked) {
                    item(key = "oplus_blocked") {
                        PetalInfoCard(
                            icon = SpectraIcons.Warning,
                            title = "Settings writes are blocked",
                            subtitle = FlagshipUnlocksHelper.PERMISSION_HINT,
                            isError = true,
                            actionLabel = "Open",
                            onAction = {
                                try {
                                    context.startActivity(
                                        android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                } catch (_: Exception) {
                                    SpectraSounds.toastText(context, "Open Settings > Developer options manually", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }

                item(key = "oplus_effects") {
                    PetalSettingsSection(title = "Effects") {
                        OplusEffectsHelper.effects.forEach { fx ->
                            val on = effectStates[fx.id] == true
                            PetalGroupContainerCard {
                                Box(Modifier.padding(12.dp)) {
                                    OplusEffectPreview(style = fx.style, enabled = on)
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(fx.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                                        Text(
                                            fx.description,
                                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    PetalSwitch(
                                        checked = on,
                                        enabled = shizukuReady && !isBusy,
                                        onCheckedChange = { enable ->
                                            scope.launch {
                                                isBusy = true
                                                val res = OplusEffectsHelper.setEffect(fx, enable, restartUiAfterChange)
                                                writeBlocked = FlagshipUnlocksHelper.permissionBlocked
                                                if (res.applied) effectStates[fx.id] = enable
                                                SpectraSounds.toastText(
                                                    context,
                                                    when {
                                                        !res.applied -> FlagshipUnlocksHelper.lastError
                                                            ?: "Failed to ${if (enable) "apply" else "disable"} ${fx.title}"
                                                        res.uiRestarted == false -> "${fx.title} saved, but System UI did not restart — use Force Stop System UI"
                                                        else -> "${fx.title} ${if (enable) "on" else "off"}"
                                                    },
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                                refreshStates()
                                                isBusy = false
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "oplus_aod") {
                    val aodTweak = FlagshipUnlocksHelper.allTweaks.first { it.id == "oplus_full_screen_aod" }
                    val aodFull = tweakStates[aodTweak.id] == true
                    val aodColor = androidx.compose.material3.MaterialTheme.colorScheme.primary
                    fun pickAod(full: Boolean) {
                        if (!shizukuReady || isBusy || full == aodFull) return
                        scope.launch {
                            isBusy = true
                            val ok = FlagshipUnlocksHelper.applyTweak(aodTweak, full)
                            if (ok) {
                                tweakStates[aodTweak.id] = full
                                if (restartUiAfterChange && !FlagshipUnlocksHelper.reloadSystemUi()) {
                                    SpectraSounds.toastText(context, "Saved, but System UI did not restart — use Force Stop", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                writeBlocked = FlagshipUnlocksHelper.permissionBlocked
                                SpectraSounds.toastText(context, FlagshipUnlocksHelper.lastError ?: "Failed to change AOD style", Toast.LENGTH_SHORT).show()
                            }
                            isBusy = false
                        }
                    }
                    PetalSettingsSection(title = "Always-On Display") {
                        PetalGroupContainerCard {
                            Row(
                                Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                listOf(true to "Full-screen AOD", false to "Partial screen").forEach { (full, label) ->
                                    val sel = aodFull == full
                                    Column(
                                        Modifier.weight(1f).clickable { pickAod(full) },
                                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OplusAodPreview(fullScreen = full, selected = sel, selectedColor = aodColor)
                                        Text(
                                            label,
                                            style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                                            color = if (sel) aodColor else androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                        )
                                        RadioButton(selected = sel, onClick = { pickAod(full) }, enabled = shizukuReady && !isBusy)
                                    }
                                }
                            }
                            Text(
                                "Full-screen shows your wallpaper on AOD. Turn Always-On Display on in system Settings first.",
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            )
                        }
                    }
                }

                item(key = "oplus_behaviour") {
                    PetalSettingsSection(title = "Behaviour") {
                        PetalRowGroup {
                            toggle(
                                icon = SpectraIcons.Power,
                                title = "Turn Back On After Restart",
                                subtitle = "When Shizuku starts after a reboot, the effects you had on come back by themselves.",
                                checked = restoreOnBoot,
                                onCheckedChange = { v -> scope.launch { AppPreferences.set(AppPreferences.OPLUS_FX_RESTORE_ON_BOOT, v) } },
                            )
                            toggle(
                                icon = SpectraIcons.Refresh,
                                title = "Restart System UI After A Change",
                                subtitle = "Needed for changes to show. The screen flickers and your phone locks for a moment.",
                                checked = restartUiAfterChange,
                                onCheckedChange = { v -> scope.launch { AppPreferences.set(AppPreferences.OPLUS_FX_RESTART_UI, v) } },
                            )
                            action(
                                icon = SpectraIcons.Terminal,
                                title = "Restart UI Now",
                                subtitle = "Restart System UI so pending effects show immediately",
                                actionLabel = "Restart",
                                enabled = shizukuReady && !isBusy,
                                onClick = {
                                    scope.launch {
                                        val ok = FlagshipUnlocksHelper.reloadSystemUi()
                                        SpectraSounds.toastText(context, if (ok) "System UI restarted" else "Couldn't restart System UI — try Force Stop", Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                            action(
                                icon = SpectraIcons.Warning,
                                title = "Force Stop System UI",
                                subtitle = "Stronger restart when Restart UI Now does nothing. The screen flickers",
                                actionLabel = "Stop",
                                enabled = shizukuReady && !isBusy,
                                onClick = {
                                    scope.launch {
                                        val ok = FlagshipUnlocksHelper.forceStopSystemUi()
                                        SpectraSounds.toastText(context, if (ok) "System UI restarted" else "Force stop failed — check Shizuku", Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                            action(
                                icon = SpectraIcons.Info,
                                title = "Copy Oplus Diagnostics",
                                subtitle = "Copies device info and every blur, glass, AOD and material key your phone has, so a tweak that does nothing can be checked",
                                actionLabel = "Copy",
                                enabled = shizukuReady && !isBusy,
                                onClick = {
                                    scope.launch {
                                        val text = FlagshipUnlocksHelper.diagnostics()
                                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Spectra diagnostics", text))
                                        SpectraSounds.toastText(context, "Diagnostics copied (${text.length} chars)", Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                            action(
                                icon = SpectraIcons.RestartAlt,
                                title = "Reset To Stock",
                                subtitle = "Turn every effect above off and restore the OEM look",
                                actionLabel = "Reset",
                                enabled = shizukuReady && !isBusy,
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        val res = OplusEffectsHelper.resetToStock(restartUiAfterChange)
                                        refreshStates()
                                        isBusy = false
                                        SpectraSounds.toastText(
                                            context,
                                            when {
                                                !res.applied -> "Some effects could not be reset"
                                                res.uiRestarted == false -> "Reset done, but System UI did not restart — use Force Stop"
                                                else -> "Reset to stock"
                                            },
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                            )
                        }
                    }
                }

                item(key = "oplus_hidden_ai") {
                    PetalSettingsSection(title = "Hidden AI Apps") {
                        PetalInfoCard(
                            icon = SpectraIcons.Info,
                            title = "OnePlus AI apps on this phone",
                            subtitle = "These are built in but not installed for you. If they install as normal apps, features that need system access may not work. You can remove them any time.",
                            isError = false,
                        )
                        PetalRowGroup {
                            OplusEffectsHelper.hiddenAiApps.forEach { app ->
                                val installed = appInstalled[app.packageName] == true
                                action(
                                    icon = SpectraIcons.AutoAwesome,
                                    title = "${app.title} · ${if (installed) "Installed" else "Not installed"}",
                                    subtitle = app.description,
                                    actionLabel = "Open",
                                    enabled = installed,
                                    onClick = {
                                        val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                        val launched = intent != null && runCatching {
                                            context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }.isSuccess
                                        if (!launched) {
                                            SpectraSounds.toastText(context, "Can't open ${app.title}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                                action(
                                    icon = SpectraIcons.DeleteSweep,
                                    title = "Remove ${app.title}",
                                    subtitle = "Per-user uninstall; the system copy stays and can be restored",
                                    actionLabel = "Remove",
                                    enabled = shizukuReady && installed && !isBusy,
                                    onClick = {
                                        scope.launch {
                                            val ok = OplusEffectsHelper.removeApp(app.packageName)
                                            appInstalled[app.packageName] = OplusEffectsHelper.isInstalled(app.packageName)
                                            SpectraSounds.toastText(context, if (ok) "${app.title} removed" else "Couldn't remove ${app.title}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "tweaks") {
                val shown = visibleTweaks.filter { it.id !in OplusEffectsHelper.coveredTweakIds }
                val cardTweaks = shown.filter { it.preview != null }
                val rowTweaks = shown.filter { it.preview == null }
                PetalSettingsSection(title = selectedOem.label) {
                    cardTweaks.forEach { tweak ->
                        val on = tweakStates[tweak.id] == true
                        PetalGroupContainerCard {
                            Box(Modifier.padding(12.dp)) {
                                FlagshipTweakPreview(kind = tweak.preview!!, enabled = on)
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(tweak.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                                    Text(
                                        tweak.subtitle,
                                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                PetalSwitch(
                                    checked = on,
                                    enabled = shizukuReady && !isBusy,
                                    onCheckedChange = { enable -> toggleTweak(tweak, enable) },
                                )
                            }
                        }
                    }
                    if (rowTweaks.isNotEmpty()) {
                        PetalRowGroup {
                            rowTweaks.forEach { tweak ->
                                toggle(
                                    icon = if (tweak.requiresSystemUiReload) SpectraIcons.AutoAwesome else SpectraIcons.Tune,
                                    title = tweak.title,
                                    subtitle = tweak.subtitle,
                                    checked = tweakStates[tweak.id] == true,
                                    enabled = shizukuReady && !isBusy,
                                    onCheckedChange = { enable -> toggleTweak(tweak, enable) },
                                )
                            }
                        }
                    }
                }
            }

            if (selectedOem != OemCategory.OPLUS) item(key = "systemui") {
                PetalSettingsSection(title = "SystemUI Service") {
                    PetalRowGroup {
                        action(
                            icon = SpectraIcons.Terminal,
                            title = "Reload SystemUI",
                            subtitle = "Restart SystemUI so Gauss blur, keyguard & capsule props apply immediately",
                            actionLabel = "Reload",
                            enabled = shizukuReady && !isBusy,
                            onClick = {
                                scope.launch {
                                    val ok = FlagshipUnlocksHelper.reloadSystemUi()
                                    SpectraSounds.toastText(
                                        context,
                                        if (ok) "SystemUI reloaded" else "Failed to reload SystemUI — check Shizuku",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        )
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "Safe & Reversible",
                    subtitle = "All tweaks run via Shizuku shell and can be reverted anytime with Reset Stock or a reboot (for debug.* props).",
                    isError = false,
                )
            }
        }
        }
    }
}
