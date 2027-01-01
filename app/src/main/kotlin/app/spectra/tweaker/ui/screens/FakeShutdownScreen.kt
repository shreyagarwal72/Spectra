// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.i18n.trText
import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.powermenu.FakeShutdownOverlay
import app.spectra.tweaker.features.powermenu.PowerDialogDetector
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FakeShutdownScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val enabled by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_ENABLED, false).collectAsState(false)
    val autoTrigger by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_AUTO_TRIGGER, false).collectAsState(false)
    val alwaysActive by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_ALWAYS_ACTIVE, false).collectAsState(false)
    val routePowerMenu by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_ROUTE_POWER_MENU, false).collectAsState(false)
    val style by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_STYLE, "hammer").collectAsState("hammer")
    val allowAlarms by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_ALLOW_ALARMS, true).collectAsState(true)
    val hideCalls by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_HIDE_CALLS, true).collectAsState(true)
    val chargingUi by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_CHARGING_UI, true).collectAsState(true)
    val maxDurationMin by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_MAX_DURATION_MIN, 60).collectAsState(60)
    val pin by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_PIN, "").collectAsState("")
    val duressPin by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_DURESS_PIN, "").collectAsState("")
    val biometricExit by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_BIOMETRIC_EXIT, true).collectAsState(true)
    val intruderOnFail by AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_INTRUDER_ON_FAIL, true).collectAsState(true)

    val sigPkg by AppPreferences.get(AppPreferences.POWER_MENU_SIG_PKG, "").collectAsState("")
    val sigCls by AppPreferences.get(AppPreferences.POWER_MENU_SIG_CLASS, "").collectAsState("")
    val learning by PowerDialogDetector.learning.collectAsState()
    val windowLog by PowerDialogDetector.log.collectAsState()

    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    val a11yOn = remember(refresh) { PermissionManager.isAccessibilityEnabled(context) }
    val dndGranted = remember(refresh) {
        context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true
    }

    var pinDialogMode by remember { mutableStateOf<String?>(null) } // "pin" or "duress"
    var pinDraft by remember { mutableStateOf("") }

    if (pinDialogMode != null) {
        val isDuress = pinDialogMode == "duress"
        AlertDialog(
            onDismissRequest = { pinDialogMode = null },
            title = { Text(if (isDuress) "Set Duress PIN" else "Set Exit PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isDuress) {
                            "Entering this PIN exits Fake Shutdown normally while silently sending an SOS alert."
                        } else {
                            "Require a 4–12 digit PIN after 5 taps to exit Fake Shutdown. Leave empty to disable."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    PetalGroupTextFieldRow(
                        icon = Icons.Rounded.Pin,
                        label = "Digits (4–12)",
                        value = pinDraft,
                        onValueChange = { next -> if (next.length <= 12 && next.all { it.isDigit() }) pinDraft = next },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val other = if (isDuress) pin else duressPin
                        val clash = pinDraft.isNotEmpty() && other.isNotEmpty() &&
                            (pinDraft.startsWith(other) || other.startsWith(pinDraft))
                        if ((pinDraft.isNotEmpty() && pinDraft.length < 4) || clash) {
                            android.widget.Toast.makeText(
                                context,
                                trText(if (clash) "The two PINs must not start the same way" else "Use at least 4 digits"),
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                            return@TextButton
                        }
                        val value = pinDraft
                        val key = if (isDuress) AppPreferences.FAKE_SHUTDOWN_DURESS_PIN else AppPreferences.FAKE_SHUTDOWN_PIN
                        scope.launch { AppPreferences.set(key, value) }
                        pinDialogMode = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val key = if (isDuress) AppPreferences.FAKE_SHUTDOWN_DURESS_PIN else AppPreferences.FAKE_SHUTDOWN_PIN
                        scope.launch { AppPreferences.set(key, "") }
                        pinDialogMode = null
                    }) { Text("Clear") }
                    TextButton(onClick = { pinDialogMode = null }) { Text("Cancel") }
                }
            },
        )
    }

    SpectraScaffold(
        title = "Fake Shutdown",
        subtitle = "Simulate power-off while keeping anti-theft active",
        pageKey = "fake_shutdown",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                val status = when {
                    !enabled -> "Disabled"
                    autoTrigger && a11yOn -> "Armed (auto)"
                    enabled -> "Manual"
                    else -> "Off"
                }
                PetalStatusHeroCard(
                    title = "Fake Shutdown",
                    subtitle = "Intercepts the power menu, silences alerts, locks the screen and keeps tracking running.",
                    statusText = status,
                    icon = Icons.Rounded.PowerSettingsNew,
                    statusActive = enabled && (!autoTrigger || a11yOn),
                )
            }

            item(key = "test") {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PetalTonalButton(
                            onClick = {
                                FakeShutdownOverlay.show(
                                    context = context,
                                    testMode = true,
                                    maxDurationMin = maxDurationMin,
                                    style = style,
                                    chargingUi = chargingUi,
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Text("  Test Fake Shutdown (3 min auto-end)")
                        }
                        Text(
                            "To exit early: tap the black screen 5 times, then enter your PIN or unlock with biometrics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "trigger") {
                PetalSettingsSection(title = "Trigger & Interception") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.PowerSettingsNew,
                            title = "Enable Fake Shutdown",
                            subtitle = "Allow Fake Shutdown from triggers and the Spectra power menu",
                            checked = enabled,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_ENABLED, it) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Security,
                            title = "Auto-trigger on power menu",
                            subtitle = "Close the system power dialog and start Fake Shutdown automatically",
                            checked = autoTrigger,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_AUTO_TRIGGER, it) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Lock,
                            title = "Always active (even when unlocked)",
                            subtitle = "Off = only intercepts when the lock screen is active",
                            checked = alwaysActive,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_ALWAYS_ACTIVE, it) } },
                        )
                        toggle(
                            icon = Icons.Rounded.PowerSettingsNew,
                            title = "Route Spectra Power Off to Fake Shutdown",
                            subtitle = "Tapping Power off in Spectra's own power menu triggers Fake Shutdown instead of reboot -p",
                            checked = routePowerMenu,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_ROUTE_POWER_MENU, it) } },
                        )
                    }
                }
            }

            item(key = "look") {
                PetalSettingsSection(title = "Appearance & Silence") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("Shutdown animation style", style = MaterialTheme.typography.labelLarge)
                                ExpressiveButtonGroup(
                                    items = listOf(
                                        ExpressiveSegmentItem("hammer", "Hammer"),
                                        ExpressiveSegmentItem("pixel", "Pixel"),
                                        ExpressiveSegmentItem("samsung", "One UI"),
                                        ExpressiveSegmentItem("minimal", "Minimal"),
                                        ExpressiveSegmentItem("battery_died", "0%"),
                                    ),
                                    selectedId = style,
                                    onItemSelected = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_STYLE, it) } },
                                )
                            }
                        }
                        PetalRowGroup {
                            toggle(
                                icon = Icons.Rounded.NotificationsOff,
                                title = "Allow alarms during Fake Shutdown",
                                subtitle = "Keep alarm clock sounds active while muting calls, media and notifications",
                                checked = allowAlarms,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_ALLOW_ALARMS, it) } },
                            )
                            toggle(
                                icon = Icons.Rounded.Call,
                                title = "Hide incoming call screen",
                                subtitle = "Pull the black screen back over incoming calls so the phone stays looking off",
                                checked = hideCalls,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_HIDE_CALLS, it) } },
                            )
                            toggle(
                                icon = Icons.Rounded.BatteryChargingFull,
                                title = "Offline charging indicator",
                                subtitle = "Show a dim battery percentage when plugged in while faked off",
                                checked = chargingUi,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_CHARGING_UI, it) } },
                            )
                        }
                    }
                }
            }

            item(key = "exit") {
                PetalSettingsSection(title = "Exit & Safety Net") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PetalRowGroup {
                            toggle(
                                icon = Icons.Rounded.Security,
                                title = "Biometric / screen-lock exit",
                                subtitle = "Prompt for fingerprint or device PIN after 5 taps",
                                checked = biometricExit,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_BIOMETRIC_EXIT, it) } },
                            )
                            action(
                                icon = Icons.Rounded.Pin,
                                title = "Custom Spectra PIN",
                                subtitle = if (pin.isNotBlank()) "Configured (${pin.length} digits)" else "Not set (uses device lock)",
                                actionLabel = if (pin.isNotBlank()) "Change" else "Set",
                                onClick = {
                                    pinDraft = pin
                                    pinDialogMode = "pin"
                                },
                            )
                            action(
                                icon = Icons.Rounded.Warning,
                                title = "Duress PIN (Silent SOS)",
                                subtitle = if (duressPin.isNotBlank()) "Configured · sends SOS on exit" else "Optional secondary PIN that triggers SOS",
                                actionLabel = if (duressPin.isNotBlank()) "Change" else "Set",
                                onClick = {
                                    pinDraft = duressPin
                                    pinDialogMode = "duress"
                                },
                            )
                            toggle(
                                icon = Icons.Rounded.Security,
                                title = "Intruder Selfie on wrong PIN",
                                subtitle = "Capture an intruder event after 3 wrong PIN attempts",
                                checked = intruderOnFail,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_INTRUDER_ON_FAIL, it) } },
                            )
                        }

                        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = null)
                                    Text("Maximum duration", style = MaterialTheme.typography.labelLarge)
                                }
                                ExpressiveButtonGroup(
                                    items = listOf(
                                        ExpressiveSegmentItem("15", "15m"),
                                        ExpressiveSegmentItem("30", "30m"),
                                        ExpressiveSegmentItem("60", "60m"),
                                        ExpressiveSegmentItem("0", "Unlimited"),
                                    ),
                                    selectedId = maxDurationMin.toString(),
                                    onItemSelected = { id ->
                                        id.toIntOrNull()?.let { mins ->
                                            scope.launch { AppPreferences.set(AppPreferences.FAKE_SHUTDOWN_MAX_DURATION_MIN, mins) }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "permissions_diag") {
                PetalSettingsSection(title = "Permissions & Diagnostics") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DiagStatusRow(
                                label = "Spectra Accessibility Service",
                                status = if (a11yOn) "Enabled (locks & intercepts)" else "Required for auto-trigger & instant lock",
                                ok = a11yOn,
                                actionLabel = if (a11yOn) null else "Enable",
                                onAction = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                            )
                            DiagStatusRow(
                                label = "Do Not Disturb access",
                                status = if (dndGranted) "Granted (total silence)" else "Optional · falls back to silent ringer",
                                ok = dndGranted,
                                actionLabel = if (dndGranted) null else "Grant",
                                onAction = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
                            )
                            DiagStatusRow(
                                label = "Power dialog signature",
                                status = if (sigCls.isNotEmpty()) "$sigPkg / ${sigCls.substringAfterLast('.')}" else "Using GlobalActions heuristic",
                                ok = sigCls.isNotEmpty(),
                                actionLabel = if (learning) "Cancel" else "Learn",
                                onAction = {
                                    if (learning) PowerDialogDetector.cancelLearning()
                                    else PowerDialogDetector.startLearning()
                                },
                            )
                            if (sigCls.isNotEmpty()) {
                                TextButton(onClick = {
                                    PowerDialogDetector.signature = PowerDialogDetector.Signature("", "", "")
                                    scope.launch {
                                        AppPreferences.set(AppPreferences.POWER_MENU_SIG_PKG, "")
                                        AppPreferences.set(AppPreferences.POWER_MENU_SIG_CLASS, "")
                                        AppPreferences.set(AppPreferences.POWER_MENU_SIG_TEXT, "")
                                    }
                                }) { Text("Forget learned dialog") }
                            }
                            if (learning) {
                                Text(
                                    "Long-press the power button now, wait for the power menu, then close it (15 s window).",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (windowLog.isNotEmpty()) {
                                val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
                                Text("Recent windows seen:", style = MaterialTheme.typography.labelSmall)
                                windowLog.take(6).forEach { e ->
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
            }

            item(key = "note") {
                PetalInfoCard(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "How Fake Shutdown protects you",
                    subtitle = "Once triggered, Spectra dismisses the real power dialog, plays a short shutdown animation, " +
                        "mutes streams & enables DND, and locks the screen via Accessibility. Any attempt to wake the phone " +
                        "re-shows the black screen and locks again after 1 second.",
                )
            }
        }
    }
}

@Composable
private fun DiagStatusRow(
    label: String,
    status: String,
    ok: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionLabel != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
