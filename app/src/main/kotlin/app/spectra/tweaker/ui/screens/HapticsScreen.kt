// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Text
import android.content.Intent
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Search
import app.spectra.tweaker.data.HapticsLogic
import app.spectra.tweaker.features.haptics.SpectraHaptics
import app.spectra.tweaker.features.haptics.SystemTouchHaptics
import app.spectra.tweaker.privilege.PrivilegeManager
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HapticsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.CUSTOM_HAPTICS_ENABLED, false).collectAsState(false)
    val scrollEnabled by AppPreferences.get(AppPreferences.HAPTICS_SCROLL_ENABLED, false).collectAsState(false)
    val tapIntensity by AppPreferences.get(AppPreferences.HAPTICS_TAP_INTENSITY, 150).collectAsState(150)
    val scrollIntensity by AppPreferences.get(AppPreferences.HAPTICS_SCROLL_INTENSITY, 80).collectAsState(80)
    val savedPattern by AppPreferences.get(AppPreferences.HAPTICS_PATTERN, "Click").collectAsState("Click")
    val savedScrollPattern by AppPreferences.get(AppPreferences.HAPTICS_SCROLL_PATTERN, HapticsLogic.DEFAULT_SCROLL)
        .collectAsState(HapticsLogic.DEFAULT_SCROLL)
    val excluded by AppPreferences.get(AppPreferences.HAPTICS_EXCLUDED_APPS, emptySet()).collectAsState(emptySet())
    val systemMuted by AppPreferences.get(AppPreferences.HAPTICS_SYSTEM_MUTED, false).collectAsState(false)
    val haptics = remember { SpectraHaptics(context) }
    var muteError by remember { mutableStateOf<String?>(null) }
    var showApps by remember { mutableStateOf(false) }
    var accessibilityEnabled by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }
    var showAccessDialog by remember { mutableStateOf(false) }

    if (showAccessDialog) {
        PermissionRequiredDialog(
            "Accessibility Service Required",
            "Custom Haptics needs the Accessibility Service. Open Settings → Accessibility → Spectra and enable it.",
            isSpecial = true,
            onOpenSettings = { PermissionManager.openAccessibilitySettings(context) },
            onDismiss = { showAccessDialog = false },
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = PermissionManager.isAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Android's touch vibration stays off only while Spectra can replace it: tap haptics on and the service enabled.
    LaunchedEffect(accessibilityEnabled) {
        val tapOn = AppPreferences.get(AppPreferences.CUSTOM_HAPTICS_ENABLED, false).first()
        if (!tapOn || !accessibilityEnabled) SystemTouchHaptics.restore(context)
    }

    suspend fun restoreIfTapOff(tapOn: Boolean) {
        if (!tapOn && !SystemTouchHaptics.restore(context)) {
            muteError = "Could not restore Android touch vibration. Start Shizuku or ADB and open this screen again."
        }
    }

    if (showApps) {
        ExcludedAppsSheet(
            excluded = excluded,
            onDismiss = { showApps = false },
            onChange = { scope.launch { AppPreferences.set(AppPreferences.HAPTICS_EXCLUDED_APPS, it) } },
        )
    }

    SpectraScaffold(
        title = "Custom Haptics",
        subtitle = "Tap & scroll vibration tuning",
        pageKey = "custom_haptics",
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
                    title = "Tap and scroll haptics",
                    subtitle = "Works in apps that report taps and scrolls",
                    statusText = if (accessibilityEnabled && (enabled || scrollEnabled)) "Active" else "Disabled",
                    icon = Icons.Rounded.Vibration,
                    statusActive = accessibilityEnabled && (enabled || scrollEnabled),
                )
            }

            if (!accessibilityEnabled) {
                item(key = "a11y_warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Accessibility Service not enabled",
                        subtitle = "Required for custom haptics",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { showAccessDialog = true },
                    )
                }
            }

            item(key = "feedback") {
                PetalSettingsSection(title = "Tap") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.TouchApp,
                            title = "Custom Tap Haptics",
                            subtitle = "Vibrate when an app reports a tap",
                            checked = enabled,
                            onCheckedChange = {
                                if (it && !accessibilityEnabled) {
                                    showAccessDialog = true
                                    return@toggle
                                }
                                scope.launch {
                                    AppPreferences.set(AppPreferences.CUSTOM_HAPTICS_ENABLED, it)
                                    restoreIfTapOff(it)
                                }
                            },
                        )
                        if (HapticsLogic.intensityMatters(savedPattern, haptics.primitives, haptics.hasAmplitude)) {
                            slider(
                                icon = Icons.Rounded.Tune,
                                title = "Tap Intensity",
                                valueLabel = "$tapIntensity/255",
                                value = tapIntensity.toFloat(),
                                onValueChange = {
                                    scope.launch { AppPreferences.set(AppPreferences.HAPTICS_TAP_INTENSITY, it.toInt()) }
                                },
                                valueRange = 10f..255f,
                            )
                        }
                        row { pos, _ ->
                            PatternChips(pos, HapticsLogic.TAP_PATTERNS, savedPattern) {
                                scope.launch { AppPreferences.set(AppPreferences.HAPTICS_PATTERN, it) }
                            }
                        }
                        action(
                            icon = Icons.Rounded.Vibration,
                            title = "Test Tap",
                            subtitle = "Plays exactly what a tap plays",
                            actionLabel = "Test",
                            onClick = { haptics.play(savedPattern, tapIntensity, systemMuted) },
                        )
                    }
                }
            }

            item(key = "scroll") {
                PetalSettingsSection(title = "Scroll") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Gesture,
                            title = "Haptics While Scrolling",
                            subtitle = "Gentle ticks while scrolling",
                            checked = scrollEnabled,
                            onCheckedChange = {
                                if (it && !accessibilityEnabled) {
                                    showAccessDialog = true
                                    return@toggle
                                }
                                scope.launch {
                                    AppPreferences.set(AppPreferences.HAPTICS_SCROLL_ENABLED, it)
                                }
                            },
                        )
                        if (HapticsLogic.intensityMatters(savedScrollPattern, haptics.primitives, haptics.hasAmplitude)) {
                            slider(
                                icon = Icons.Rounded.Tune,
                                title = "Scroll Intensity",
                                valueLabel = "$scrollIntensity/255",
                                value = scrollIntensity.toFloat(),
                                onValueChange = {
                                    scope.launch { AppPreferences.set(AppPreferences.HAPTICS_SCROLL_INTENSITY, it.toInt()) }
                                },
                                valueRange = 10f..255f,
                            )
                        }
                        row { pos, _ ->
                            PatternChips(pos, HapticsLogic.SCROLL_PATTERNS, savedScrollPattern) {
                                scope.launch { AppPreferences.set(AppPreferences.HAPTICS_SCROLL_PATTERN, it) }
                            }
                        }
                        action(
                            icon = Icons.Rounded.Vibration,
                            title = "Test Scroll",
                            subtitle = "Plays one scroll tick",
                            actionLabel = "Test",
                            onClick = { haptics.play(savedScrollPattern, scrollIntensity, systemMuted) },
                        )
                    }
                }
            }

            item(key = "control") {
                PetalSettingsSection(title = "Control") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.DoNotDisturbOn,
                            title = "Off In These Apps",
                            subtitle = "${excluded.size} selected",
                            actionLabel = "Choose",
                            onClick = { showApps = true },
                        )
                        toggle(
                            icon = Icons.Rounded.Vibration,
                            title = "Turn Off Android Touch Vibration",
                            subtitle = muteError
                                ?: "Stops double buzz. Needs Shizuku or ADB. Apps you excluded will not vibrate on touch. Turn off before uninstalling.",
                            checked = systemMuted,
                            enabled = systemMuted || (accessibilityEnabled && enabled),
                            onCheckedChange = { on ->
                                scope.launch {
                                    val shellReady = withContext(Dispatchers.IO) { PrivilegeManager.default(context).hasShell() }
                                    val ok = shellReady &&
                                        if (on) SystemTouchHaptics.mute(context) else SystemTouchHaptics.restore(context)
                                    muteError = if (ok) null else "Could not change it. Check that Shizuku or ADB is running."
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PatternChips(
    position: app.spectra.tweaker.ui.m3e.PetalGroupPosition,
    patterns: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    PetalGroupContainerCard(position = position) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            patterns.forEach { p ->
                PetalFilterChip(
                    selected = selected == p,
                    onClick = { onSelect(p) },
                    label = { Text(p, style = PetalText.chip) },
                )
            }
        }
    }
}

@Composable
private fun ExcludedAppsSheet(excluded: Set<String>, onDismiss: () -> Unit, onChange: (Set<String>) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launchable = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName }
            // Keyboards often have no launcher icon, so add them by hand.
            val keyboards = context.getSystemService(InputMethodManager::class.java)
                ?.enabledInputMethodList.orEmpty().map { it.packageName }
            (launchable + keyboards).distinct().map { pkg ->
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                pkg to label
            }.sortedBy { it.second.lowercase() }
        }
    }
    val shown = apps.filter { (pkg, label) ->
        query.isBlank() || label.contains(query.trim(), ignoreCase = true) || pkg.contains(query.trim(), ignoreCase = true)
    }

    PetalBottomSheet(onDismissRequest = onDismiss, title = "Off In These Apps") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PetalGroupTextFieldRow(
                icon = Icons.Rounded.Search,
                label = "Search apps",
                value = query,
                onValueChange = { query = it },
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(shown, key = { it.first }) { (pkg, label) ->
                    PetalRowGroup {
                        checkbox(
                            icon = Icons.Rounded.Apps,
                            title = label,
                            subtitle = pkg,
                            checked = pkg in excluded,
                            onCheckedChange = { onChange(if (it) excluded + pkg else excluded - pkg) },
                        )
                    }
                }
            }
        }
    }
}
