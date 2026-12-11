// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.VibratorManager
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
    val patterns = listOf("Click", "Tick", "Heavy Click", "Double Click", "Soft", "Custom")
    var selectedPattern by remember { mutableIntStateOf(0) }
    LaunchedEffect(savedPattern) { selectedPattern = patterns.indexOf(savedPattern).takeIf { it >= 0 } ?: 0 }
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
                    title = "Custom Haptic Engine",
                    subtitle = "Custom feedback for taps and scrolling",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = SpectraIcons.Vibration,
                    statusActive = enabled,
                )
            }

            if (!accessibilityEnabled) {
                item(key = "a11y_warn") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Accessibility Service not enabled",
                        subtitle = "Required for custom haptics",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { showAccessDialog = true },
                    )
                }
            }

            item(key = "feedback") {
                PetalSettingsSection(title = "Haptic Feedback") {
                    PetalRowGroup {
                        toggle(
                            icon = SpectraIcons.TouchApp,
                            title = "Custom Tap Haptics",
                            subtitle = "Haptic feedback on every tap",
                            checked = enabled,
                            onCheckedChange = {
                                if (!accessibilityEnabled) {
                                    showAccessDialog = true
                                    return@toggle
                                }
                                scope.launch { AppPreferences.set(AppPreferences.CUSTOM_HAPTICS_ENABLED, it) }
                            },
                        )
                        toggle(
                            icon = SpectraIcons.Gesture,
                            title = "Haptics While Scrolling",
                            subtitle = "Gentle ticks while scrolling",
                            checked = scrollEnabled,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.HAPTICS_SCROLL_ENABLED, it) }
                            },
                        )
                        slider(
                            icon = SpectraIcons.Tune,
                            title = "Tap Intensity",
                            subtitle = "Vibration amplitude for tap events",
                            valueLabel = "${tapIntensity}/255",
                            value = tapIntensity.toFloat(),
                            onValueChange = {
                                scope.launch { AppPreferences.set(AppPreferences.HAPTICS_TAP_INTENSITY, it.toInt()) }
                            },
                            valueRange = 10f..255f,
                        )
                        slider(
                            icon = SpectraIcons.Tune,
                            title = "Scroll Intensity",
                            subtitle = "Vibration amplitude while scrolling",
                            valueLabel = "${scrollIntensity}/255",
                            value = scrollIntensity.toFloat(),
                            onValueChange = {
                                scope.launch { AppPreferences.set(AppPreferences.HAPTICS_SCROLL_INTENSITY, it.toInt()) }
                            },
                            valueRange = 10f..255f,
                        )
                    }
                }
            }

            item(key = "pattern") {
                PetalSettingsSection(title = "Pattern") {
                    PetalRowGroup {
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    patterns.forEachIndexed { i, p ->
                                        PetalFilterChip(
                                            selected = selectedPattern == i,
                                            onClick = {
                                                selectedPattern = i
                                                scope.launch { AppPreferences.set(AppPreferences.HAPTICS_PATTERN, p) }
                                            },
                                            label = { Text(p, style = PetalText.chip) },
                                        )
                                    }
                                }
                            }
                        }
                        action(
                            icon = SpectraIcons.Vibration,
                            title = "Test Haptic",
                            subtitle = "Preview ${patterns.getOrElse(selectedPattern) { "Click" }} pattern",
                            actionLabel = "Test",
                            onClick = {
                                val vibrator = (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    vibrator.vibrate(
                                        when (patterns.getOrNull(selectedPattern)) {
                                            "Tick" -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                                            "Heavy Click" -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                                            "Double Click" -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                                            else -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                                        },
                                    )
                                }
                            },
                        )
                    }
                }
            }

            item(key = "ever_haptics") {
                app.spectra.tweaker.ui.m3e.PetalGroupRow(
                    icon = SpectraIcons.Vibration,
                    title = "Download Ever Haptics",
                    subtitle = "Get the full system-wide haptics engine (github.com/hari161008/Ever-Haptics)",
                    position = app.spectra.tweaker.ui.m3e.PetalGroupPosition.SINGLE,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://github.com/hari161008/Ever-Haptics"),
                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                )
            }
        }
    }
}
