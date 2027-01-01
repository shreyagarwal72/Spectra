// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.i18n.trText
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.flagship.FlagshipTweak
import app.spectra.tweaker.features.flagship.FlagshipUnlocksHelper
import app.spectra.tweaker.features.flagship.HyperOsHelper
import app.spectra.tweaker.features.flagship.HyperOsState
import app.spectra.tweaker.features.flagship.NothingOsHelper
import app.spectra.tweaker.features.flagship.OemCategory
import app.spectra.tweaker.features.flagship.OneUiHelper
import app.spectra.tweaker.features.flagship.OneUiState
import app.spectra.tweaker.features.flagship.OplusAnimLevel
import app.spectra.tweaker.features.flagship.OplusEffectsHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.FlagshipTweakPreview
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.LocalSpectraHeaderHeight
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSplitButton
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.SpectraPullToRefreshBox
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.screens.flagship.hyperOsSection
import app.spectra.tweaker.ui.screens.flagship.nothingSection
import app.spectra.tweaker.ui.screens.flagship.oneUiSection
import app.spectra.tweaker.ui.screens.flagship.oplusSection
import app.spectra.tweaker.ui.screens.flagship.originOsSection
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.launch

private val HYPEROS_EXPERIMENTAL_IDS = setOf(
    "xiaomi_glass_blur", "xiaomi_view_smoothcorner", "xiaomi_window_smoothcorner",
    "xiaomi_mi_shadow", "xiaomi_blur_default", "xiaomi_blur_noise",
    "xiaomi_device_level", "xiaomi_linkage_state",
)

@Composable
fun FlagshipUnlocksScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedOem by remember { mutableStateOf(FlagshipUnlocksHelper.detectDefaultOem()) }
    var showAllOems by remember { mutableStateOf(false) }
    var shizukuReady by remember { mutableStateOf(ShizukuManager.isReady()) }
    var isBusy by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var writeBlocked by remember { mutableStateOf(false) }
    var showActionsSheet by remember { mutableStateOf(false) }
    var showApplyConfirm by remember { mutableStateOf(false) }
    val tweakStates = remember { mutableStateMapOf<String, Boolean>() }
    val effectStates = remember { mutableStateMapOf<String, Boolean>() }
    var animLevel by remember { mutableStateOf<OplusAnimLevel?>(null) }
    var hyperOsState by remember { mutableStateOf(HyperOsState()) }
    var showHyperOsExperimental by remember { mutableStateOf(false) }
    var nothingProxyAvailable by remember { mutableStateOf(false) }
    val nothingFeatureStates = remember { mutableStateMapOf<String, Boolean>() }
    var oneUiState by remember { mutableStateOf(OneUiState()) }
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
            animLevel = FlagshipUnlocksHelper.readOplusAnimLevel()
            hyperOsState = HyperOsHelper.readState()
            nothingProxyAvailable = NothingOsHelper.isProxyAvailable()
            nothingFeatureStates.clear()
            nothingFeatureStates.putAll(NothingOsHelper.readFeatureStates())
            oneUiState = OneUiHelper.readState()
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
                    icon = Icons.Rounded.RestartAlt,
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
                    icon = Icons.Rounded.Terminal,
                    title = "Reload SystemUI",
                    subtitle = "Restart SystemUI so blur, keyguard & prop overrides apply",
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

    if (showApplyConfirm) {
        app.spectra.tweaker.ui.m3e.PetalDialog(
            onDismissRequest = { showApplyConfirm = false },
            title = "Apply ${visibleTweaks.size} tweaks?",
            confirmText = "Apply all",
            onConfirm = {
                showApplyConfirm = false
                if (shizukuReady && !isBusy) {
                    isBusy = true
                    scope.launch {
                        val count = FlagshipUnlocksHelper.applyBatch(visibleTweaks, enable = true)
                        if (restartUiAfterChange && visibleTweaks.any { it.requiresSystemUiReload || it.oem == OemCategory.OPLUS }) FlagshipUnlocksHelper.reloadSystemUi()
                        refreshStates()
                        isBusy = false
                        SpectraSounds.toastText(context, "Applied $count/${visibleTweaks.size} flagship tweaks", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        ) {
            Text("To undo, use Reset in the actions menu next to Apply All.")
            Spacer(Modifier.height(8.dp))
            visibleTweaks.forEach { Text("• ${it.title}", style = MaterialTheme.typography.bodyMedium) }
        }
    }

    SpectraScaffold(
        title = "Flagship Unlocks",
        subtitle = "Multi-OEM overrides & presets",
        pageKey = "flagship_unlocks",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.Rounded.Refresh,
                contentDescription = trText("Refresh states"),
                onClick = { refreshStates() },
            )
        },
        contentBehindNavBar = true,
    ) { padding ->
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
                        icon = Icons.Rounded.AutoAwesome,
                        statusActive = shizukuReady && enabledInTab > 0,
                    )
                }

                if (!shizukuReady) {
                    item(key = "shizuku_warn") {
                        PetalInfoCard(
                            icon = Icons.Rounded.Warning,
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
                    if (showAllOems) {
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem(OemCategory.OPLUS.name, "Oplus"),
                                ExpressiveSegmentItem(OemCategory.XIAOMI.name, "HyperOS"),
                                ExpressiveSegmentItem(OemCategory.ORIGINOS.name, "OriginOS"),
                                ExpressiveSegmentItem(OemCategory.NOTHING.name, "Nothing"),
                                ExpressiveSegmentItem(OemCategory.SAMSUNG.name, "One UI"),
                                ExpressiveSegmentItem(OemCategory.PIXEL.name, "Pixel"),
                                ExpressiveSegmentItem(OemCategory.UNIVERSAL.name, "All"),
                            ),
                            selectedId = selectedOem.name,
                            onItemSelected = { id -> selectedOem = OemCategory.valueOf(id) },
                        )
                    } else {
                        PetalInfoCard(
                            icon = Icons.Rounded.Tune,
                            title = "Showing ${selectedOem.label}",
                            subtitle = "Tailored to your detected device. Tap to browse other OEMs.",
                            isError = false,
                            actionLabel = "Other OEMs",
                            onAction = { showAllOems = true },
                        )
                    }
                }

                item(key = "batch_actions") {
                    PetalSplitButton(
                        primaryLabel = "Apply All (${visibleTweaks.size})",
                        primaryIcon = Icons.Rounded.Bolt,
                        onPrimaryClick = { showApplyConfirm = true },
                        onSecondaryClick = { showActionsSheet = true },
                        enabled = shizukuReady && !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                when (selectedOem) {
                    OemCategory.OPLUS -> oplusSection(
                        context = context,
                        scope = scope,
                        shizukuReady = shizukuReady,
                        isBusy = isBusy,
                        writeBlocked = writeBlocked,
                        tweakStates = tweakStates,
                        effectStates = effectStates,
                        animLevel = animLevel,
                        restoreOnBoot = restoreOnBoot,
                        restartUiAfterChange = restartUiAfterChange,
                        onBusyChange = { isBusy = it },
                        onWriteBlockedChange = { writeBlocked = it },
                        onAnimLevelChange = { animLevel = it },
                        onRefresh = { refreshStates() },
                    )
                    OemCategory.XIAOMI -> hyperOsSection(
                        context = context,
                        scope = scope,
                        shizukuReady = shizukuReady,
                        isBusy = isBusy,
                        hyperOsState = hyperOsState,
                        showExperimental = showHyperOsExperimental,
                        onBusyChange = { isBusy = it },
                        onStateChange = { hyperOsState = it },
                        onToggleExperimental = { showHyperOsExperimental = !showHyperOsExperimental },
                        onRefresh = { refreshStates() },
                    )
                    OemCategory.ORIGINOS -> originOsSection(
                        context = context,
                        scope = scope,
                        shizukuReady = shizukuReady,
                        isBusy = isBusy,
                        onBusyChange = { isBusy = it },
                        onRefresh = { refreshStates() },
                    )
                    OemCategory.NOTHING -> nothingSection(
                        context = context,
                        scope = scope,
                        shizukuReady = shizukuReady,
                        isBusy = isBusy,
                        proxyAvailable = nothingProxyAvailable,
                        featureStates = nothingFeatureStates,
                    )
                    OemCategory.SAMSUNG -> oneUiSection(
                        context = context,
                        scope = scope,
                        shizukuReady = shizukuReady,
                        isBusy = isBusy,
                        oneUiState = oneUiState,
                        onBusyChange = { isBusy = it },
                        onStateChange = { oneUiState = it },
                    )
                    else -> Unit
                }

                item(key = "tweaks") {
                    val shown = visibleTweaks.filter {
                        it.id !in OplusEffectsHelper.coveredTweakIds &&
                            (showHyperOsExperimental || it.id !in HYPEROS_EXPERIMENTAL_IDS)
                    }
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
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(tweak.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            tweak.subtitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        icon = if (tweak.requiresSystemUiReload) Icons.Rounded.AutoAwesome else Icons.Rounded.Tune,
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

                if (selectedOem != OemCategory.OPLUS) {
                    item(key = "systemui") {
                        PetalSettingsSection(title = "SystemUI Service") {
                            PetalRowGroup {
                                action(
                                    icon = Icons.Rounded.Terminal,
                                    title = "Reload SystemUI",
                                    subtitle = "Restart SystemUI so blur, keyguard & prop overrides apply immediately",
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
                }

                item(key = "info") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Info,
                        title = "Safe & Reversible",
                        subtitle = "All tweaks run via Shizuku shell and can be reverted anytime with Reset Stock or a reboot (for debug.* props).",
                        isError = false,
                    )
                }
            }
        }
    }
}
