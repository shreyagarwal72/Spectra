// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.coolappstore.spectra.features.flagship.FlagshipUnlocksHelper
import com.coolappstore.spectra.features.flagship.OemCategory
import com.coolappstore.spectra.shizuku.ShizukuManager
import com.coolappstore.spectra.ui.m3e.ExpressiveButtonGroup
import com.coolappstore.spectra.ui.m3e.ExpressiveSegmentItem
import com.coolappstore.spectra.ui.m3e.HeaderActionIcon
import com.coolappstore.spectra.ui.m3e.PetalBottomSheet
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalSplitButton
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.PetalTonalButton
import com.coolappstore.spectra.ui.m3e.SpectraPullToRefreshBox
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.launch

@Composable
fun FlagshipUnlocksScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedOem by remember { mutableStateOf(FlagshipUnlocksHelper.detectDefaultOem()) }
    var shizukuReady by remember { mutableStateOf(ShizukuManager.isReady()) }
    var isBusy by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showActionsSheet by remember { mutableStateOf(false) }
    val tweakStates = remember { mutableStateMapOf<String, Boolean>() }

    val visibleTweaks = remember(selectedOem) {
        FlagshipUnlocksHelper.allTweaks.filter { it.oem == selectedOem }
    }

    fun refreshStates() {
        shizukuReady = ShizukuManager.isReady()
        if (!shizukuReady) return
        scope.launch {
            isRefreshing = true
            val map = FlagshipUnlocksHelper.readStates(FlagshipUnlocksHelper.allTweaks)
            tweakStates.clear()
            tweakStates.putAll(map)
            isRefreshing = false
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
                            refreshStates()
                            isBusy = false
                            Toast.makeText(context, "Reset $count tweaks to stock", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                action(
                    icon = Icons.Rounded.Terminal,
                    title = "Reload SystemUI",
                    subtitle = "Restart SystemUI so Gauss blur, keyguard & capsule props apply",
                    actionLabel = "Reload",
                    enabled = shizukuReady && !isBusy,
                    onClick = {
                        showActionsSheet = false
                        scope.launch {
                            val ok = FlagshipUnlocksHelper.reloadSystemUi()
                            Toast.makeText(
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
                icon = Icons.Rounded.Refresh,
                contentDescription = "Refresh states",
                onClick = { refreshStates() },
            )
        },
    ) { padding ->
        SpectraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { refreshStates() },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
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
                                Toast.makeText(context, "Start Shizuku service first", Toast.LENGTH_SHORT).show()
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
                    primaryIcon = Icons.Rounded.Bolt,
                    onPrimaryClick = {
                        if (!shizukuReady || isBusy) return@PetalSplitButton
                        isBusy = true
                        scope.launch {
                            val count = FlagshipUnlocksHelper.applyBatch(visibleTweaks, enable = true)
                            refreshStates()
                            isBusy = false
                            Toast.makeText(context, "Applied $count/${visibleTweaks.size} flagship tweaks", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onSecondaryClick = { showActionsSheet = true },
                    enabled = shizukuReady && !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "tweaks") {
                PetalSettingsSection(title = selectedOem.label) {
                    PetalRowGroup {
                        visibleTweaks.forEach { tweak ->
                            val checked = tweakStates[tweak.id] == true
                            toggle(
                                icon = if (tweak.requiresSystemUiReload) Icons.Rounded.AutoAwesome else Icons.Rounded.Tune,
                                title = tweak.title,
                                subtitle = tweak.subtitle,
                                checked = checked,
                                enabled = shizukuReady && !isBusy,
                                onCheckedChange = { enable ->
                                    scope.launch {
                                        val ok = FlagshipUnlocksHelper.applyTweak(tweak, enable)
                                        if (ok) {
                                            tweakStates[tweak.id] = enable
                                        } else {
                                            Toast.makeText(context, "Failed to apply ${tweak.title}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            item(key = "systemui") {
                PetalSettingsSection(title = "SystemUI Service") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.Terminal,
                            title = "Reload SystemUI",
                            subtitle = "Restart SystemUI so Gauss blur, keyguard & capsule props apply immediately",
                            actionLabel = "Reload",
                            enabled = shizukuReady && !isBusy,
                            onClick = {
                                scope.launch {
                                    val ok = FlagshipUnlocksHelper.reloadSystemUi()
                                    Toast.makeText(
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
