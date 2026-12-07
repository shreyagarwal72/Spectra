// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.powermenu.PowerDialogDetector
import app.spectra.tweaker.features.powermenu.PowerMenuLauncher
import app.spectra.tweaker.features.powermenu.PowerMenuTrigger
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalSliderRow
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * "Power menu trigger" setting (Off / Assistant / Cover system menu), the setup card with the
 * status of everything the chosen trigger depends on, the power dialog learning tool and the
 * blur / dim settings of the menu.
 */
@Composable
fun PowerMenuTriggerSection() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val trigger by AppPreferences.get(AppPreferences.POWER_MENU_TRIGGER, PowerMenuTrigger.OFF)
        .collectAsState(PowerMenuTrigger.OFF)
    val sigClass by AppPreferences.get(AppPreferences.POWER_MENU_SIG_CLASS, "").collectAsState("")
    val sigPkg by AppPreferences.get(AppPreferences.POWER_MENU_SIG_PKG, "").collectAsState("")
    val forceShot by AppPreferences.get(AppPreferences.POWER_MENU_FORCE_SHOT_BLUR, false).collectAsState(false)
    val blurPref by AppPreferences.get(AppPreferences.POWER_MENU_BLUR_DP, 24f).collectAsState(24f)
    val dimPref by AppPreferences.get(AppPreferences.POWER_MENU_DIM, 0.35f).collectAsState(0.35f)
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    val learning by PowerDialogDetector.learning.collectAsState()
    val windowLog by PowerDialogDetector.log.collectAsState()

    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val hasOverlay = remember(tick) { PermissionManager.hasOverlayPermission(context) }
    val a11yOn = remember(tick) { PermissionManager.isAccessibilityEnabled(context) }
    val isAssistant = remember(tick) { PowerMenuTrigger.isDefaultAssistant(context) }
    var rootOk by remember { mutableStateOf(false) }
    var phoneValue by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(tick, shizukuReady) {
        rootOk = if (shizukuReady) false else withContext(Dispatchers.IO) { PowerMenuTrigger.hasRoot() }
    }
    LaunchedEffect(tick, trigger, shizukuReady, rootOk) {
        phoneValue = if (trigger == PowerMenuTrigger.ASSISTANT) PowerMenuTrigger.currentSettingValue() else null
    }

    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<PowerMenuTrigger.Outcome?>(null) }
    var testMessage by remember { mutableStateOf<String?>(null) }

    PetalSettingsSection(title = "Power menu trigger") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Open the Spectra power menu with", style = MaterialTheme.typography.labelLarge)
                    ExpressiveButtonGroup(
                        items = listOf(
                            ExpressiveSegmentItem(PowerMenuTrigger.OFF, "Off"),
                            ExpressiveSegmentItem(PowerMenuTrigger.ASSISTANT, "Assistant"),
                            ExpressiveSegmentItem(PowerMenuTrigger.COVER, "Cover system menu"),
                        ),
                        selectedId = trigger,
                        onItemSelected = { id ->
                            if (!busy && id != trigger) {
                                busy = true
                                message = null
                                scope.launch {
                                    message = PowerMenuTrigger.select(context, id)
                                    busy = false
                                    tick++
                                }
                            }
                        },
                    )
                    Text(
                        when (trigger) {
                            PowerMenuTrigger.ASSISTANT ->
                                "A long press on the power button opens the digital assistant, which is Spectra, and Spectra shows only its power menu. " +
                                    "Your original power button setting is saved and put back when you switch this off."
                            PowerMenuTrigger.COVER ->
                                "The system power menu still opens, then Spectra replaces it with its own. Nothing in system settings is changed."
                            else ->
                                "Off: the system power menu is used. The Quick Settings tile \"Spectra Power menu\" still opens this menu."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            message?.let {
                PetalInfoCard(
                    icon = if (it.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                    title = if (it.ok) "Done" else "Could not change the trigger",
                    subtitle = it.message,
                    isError = !it.ok,
                )
            }

            if (trigger == PowerMenuTrigger.ASSISTANT && phoneValue != null && phoneValue != "5") {
                PetalInfoCard(
                    icon = Icons.Rounded.Error,
                    title = "The phone is not using the assistant action",
                    subtitle = "power_button_long_press reads $phoneValue instead of 5. Some phones reset or ignore it. Select Assistant again, and if it keeps reverting, use Cover system menu.",
                    isError = true,
                )
            }

            // ---- Setup card: status of everything the trigger needs ----
            PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("Setup", style = MaterialTheme.typography.titleSmall)
                    StatusRow(
                        label = "Display over other apps",
                        status = if (hasOverlay) "Allowed" else "Not allowed (only needed when the accessibility service is off)",
                        ok = hasOverlay,
                        actionLabel = if (hasOverlay) null else "Grant",
                        onAction = { PermissionManager.openOverlaySettings(context) },
                    )
                    StatusRow(
                        label = "Accessibility service",
                        status = if (a11yOn) "On" else "Off (needed for Cover system menu and for showing the menu over the lock screen)",
                        ok = a11yOn,
                        actionLabel = if (a11yOn) null else "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                    StatusRow(
                        label = "Shizuku or root",
                        status = when {
                            shizukuReady -> "Shizuku ready"
                            rootOk -> "Root available"
                            else -> "Not available (needed for Assistant mode, Power off and Restart)"
                        },
                        ok = shizukuReady || rootOk,
                        actionLabel = null,
                        onAction = {},
                    )
                    StatusRow(
                        label = "Default digital assistant",
                        status = if (isAssistant) "Spectra" else "Not Spectra (needed for Assistant mode)",
                        ok = isAssistant,
                        actionLabel = if (isAssistant) null else "Choose",
                        onAction = { openAssistantSettings(context) },
                    )
                    if (trigger == PowerMenuTrigger.ASSISTANT && !isAssistant) {
                        Text(
                            "Choosing Spectra replaces your current assistant (for example Google Assistant or Gemini) as the default.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }

            // ---- Test ----
            PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { testMessage = PowerMenuLauncher.show(context, "test") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Show power menu now")
                    }
                    testMessage?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // ---- Cover mode: learn the real dialog on this phone ----
            if (trigger == PowerMenuTrigger.COVER || sigClass.isNotEmpty() || learning) {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("System power dialog", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (sigClass.isEmpty()) "Not learned yet. Cover system menu only reacts to the exact window learned here, so it never fires on other system windows."
                            else "Learned: $sigPkg / ${sigClass.substringAfterLast('.')}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { PowerDialogDetector.startLearning() },
                                enabled = a11yOn && !learning,
                            ) { Text(if (learning) "Waiting..." else "Learn power dialog") }
                            if (sigClass.isNotEmpty()) {
                                PetalTonalButton(onClick = {
                                    scope.launch {
                                        AppPreferences.set(AppPreferences.POWER_MENU_SIG_PKG, "")
                                        AppPreferences.set(AppPreferences.POWER_MENU_SIG_CLASS, "")
                                        AppPreferences.set(AppPreferences.POWER_MENU_SIG_TEXT, "")
                                    }
                                }) { Text("Forget") }
                            }
                        }
                        if (learning) {
                            Text(
                                "Now long-press the power button on this phone, wait for the power menu to appear, then close it. This window waits 15 seconds.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (windowLog.isNotEmpty()) {
                            val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
                            Text("Recent windows seen (also in logcat, tag SpectraPowerMenu):", style = MaterialTheme.typography.labelSmall)
                            windowLog.take(8).forEach { e ->
                                Text(
                                    "${fmt.format(Date(e.time))}  ${e.pkg} / ${e.cls.substringAfterLast('.')}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // ---- Background: blur strength and dim ----
            PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                Column {
                    var blur by remember(blurPref) { mutableStateOf(blurPref) }
                    var dim by remember(dimPref) { mutableStateOf(dimPref) }
                    PetalSliderRow(
                        title = "Blur strength",
                        valueLabel = "${blur.roundToInt()} dp",
                        value = blur,
                        onValueChange = { blur = it },
                        valueRange = 4f..40f,
                        onValueChangeFinished = { scope.launch { AppPreferences.set(AppPreferences.POWER_MENU_BLUR_DP, blur) } },
                    )
                    PetalSliderRow(
                        title = "Dim",
                        valueLabel = "${(dim * 100).roundToInt()}%",
                        value = dim,
                        onValueChange = { dim = it },
                        valueRange = 0f..0.8f,
                        onValueChangeFinished = { scope.launch { AppPreferences.set(AppPreferences.POWER_MENU_DIM, dim) } },
                    )
                }
            }
            PetalRowGroup {
                row { pos, variant ->
                    PetalSettingsToggleRow(
                        icon = Icons.Rounded.PowerSettingsNew,
                        title = "Always blur from a screenshot",
                        subtitle = "Use if the background looks only dimmed. Skips the system blur and blurs a screenshot instead",
                        checked = forceShot,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.POWER_MENU_FORCE_SHOT_BLUR, it) } },
                        position = pos,
                        variant = variant,
                    )
                }
                action(
                    icon = Icons.Rounded.PowerSettingsNew,
                    title = "Test Fake Shutdown",
                    subtitle = "3-minute auto-ending test (tap 5 times to exit early). Configure in Security → Fake Shutdown",
                    onClick = { app.spectra.tweaker.features.powermenu.FakeShutdownOverlay.show(context, testMode = true) },
                )
            }
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    status: String,
    ok: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
            contentDescription = if (ok) "OK" else "Missing",
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

private fun openAssistantSettings(context: Context) {
    val intents = listOf(
        Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )
    for (i in intents) {
        try {
            context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Exception) {
        }
    }
}
