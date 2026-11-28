// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.coolappstore.spectra.ui.m3e.PetalBadgeVariant
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalBottomSheet
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalTonalButton
import com.coolappstore.spectra.ui.m3e.PetalGroupActionRow
import com.coolappstore.spectra.ui.m3e.PetalGroupIconBadge
import com.coolappstore.spectra.ui.m3e.PetalGroupListRow
import com.coolappstore.spectra.ui.m3e.PetalGroupPosition
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.petalBadgeVariantFor
import com.coolappstore.spectra.ui.m3e.petalGroupPositionFor
import com.coolappstore.spectra.ui.m3e.statusColors
import com.coolappstore.spectra.utils.PermissionManager

data class PermissionStep(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val isSpecial: Boolean,         // true = opens Settings, false = runtime dialog
    val checkGranted: (android.content.Context) -> Boolean,
    val runtimePermissions: List<String> = emptyList(),
    val openSettings: ((android.content.Context) -> Unit)? = null,
    val optional: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionSetupScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val steps = buildPermissionSteps()

    // Re-check all permissions every time screen resumes (user may have come back from Settings)
    var checkedStates by remember { mutableStateOf(steps.map { it.checkGranted(context) }) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                checkedStates = steps.map { it.checkGranted(context) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Runtime permission launcher (for RECORD_AUDIO, POST_NOTIFICATIONS, etc.)
    var currentRuntimePermissions by remember { mutableStateOf<List<String>>(emptyList()) }
    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        checkedStates = steps.map { it.checkGranted(context) }
    }

    val allRequiredGranted = steps.filterNot { it.optional }
        .all { it.checkGranted(context) }

    val grantedCount = checkedStates.count { it }

    SpectraScaffold(
        title = "Permission Setup",
        subtitle = "Required for features to work",
        pageKey = "permission_setup",
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 8.dp,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { grantedCount.toFloat() / steps.size },
                        modifier = Modifier.fillMaxWidth(),
                        strokeCap = StrokeCap.Round,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    Text(
                        "$grantedCount / ${steps.size} permissions granted",
                        style = PetalText.rowSubtitle,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                    PetalButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = allRequiredGranted,
                    ) {
                        if (allRequiredGranted) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            if (allRequiredGranted) "All Set - Continue" else "Grant required permissions above",
                            style = PetalText.button,
                        )
                    }
                    if (!allRequiredGranted) {
                        TextButton(
                            onClick = { navController.popBackStack() },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Skip (some features may not work)", style = PetalText.button) }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "System Permissions",
                    subtitle = if (allRequiredGranted) "All required permissions granted" else "Grant permissions to unlock all tweaks",
                    statusText = "$grantedCount of ${steps.size} granted",
                    icon = Icons.Rounded.Security,
                    statusActive = allRequiredGranted,
                )
            }
            item(key = "steps") {
                PetalSettingsSection(title = "Permissions") {
                    steps.forEachIndexed { index, step ->
                        val granted = checkedStates.getOrElse(index) { false }
                        val pos = petalGroupPositionFor(index, steps.size)
                        val variant = petalBadgeVariantFor(index)
                        val onGrant: () -> Unit = {
                            if (step.isSpecial) {
                                step.openSettings?.invoke(context)
                            } else {
                                currentRuntimePermissions = step.runtimePermissions
                                runtimeLauncher.launch(step.runtimePermissions.toTypedArray())
                            }
                        }
                        if (granted) {
                            val status = MaterialTheme.colorScheme.statusColors
                            PetalGroupListRow(
                                position = pos,
                                selected = true,
                                onClick = {},
                                leading = {
                                    PetalGroupIconBadge(
                                        icon = Icons.Rounded.CheckCircle,
                                        container = status.successContainer,
                                        tint = status.success,
                                    )
                                },
                                content = {
                                    Text(step.title, style = PetalText.rowTitle)
                                    Text(step.description, style = PetalText.rowSubtitle)
                                },
                                trailing = {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = status.successContainer,
                                    ) {
                                        Text(
                                            "Granted",
                                            style = PetalText.badge,
                                            color = status.onSuccessContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                },
                            )
                        } else {
                            val actionLabel = when {
                                !step.isSpecial -> "Grant"
                                step.title.contains("Shizuku", ignoreCase = true) -> "Grant"
                                else -> "Settings"
                            }
                            PetalGroupActionRow(
                                icon = step.icon,
                                title = if (step.optional) "${step.title} (Optional)" else step.title,
                                subtitle = step.description,
                                actionLabel = actionLabel,
                                danger = !step.optional,
                                position = pos,
                                variant = variant,
                                onClick = onGrant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun buildPermissionSteps(): List<PermissionStep> {
    val runtimePerms = mutableListOf<String>().apply {
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
            add(Manifest.permission.READ_MEDIA_IMAGES)
            add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    return listOf(
        PermissionStep(
            title = "Basic Permissions",
            description = "Camera, microphone, notifications, and media access. Required for Shake Torch, Music Light, and Custom Sounds.",
            icon = Icons.Rounded.PermMedia,
            isSpecial = false,
            checkGranted = { ctx ->
                PermissionManager.hasRecordAudio(ctx) &&
                PermissionManager.hasCamera(ctx) &&
                PermissionManager.hasPostNotifications(ctx) &&
                PermissionManager.hasReadMediaImages(ctx)
            },
            runtimePermissions = runtimePerms
        ),
        PermissionStep(
            title = "Accessibility Service",
            description = "Powers Custom Haptics, Custom Sounds, Screenshot Blocker, Volume Styles, and Custom Nav Bar. Tap 'Open Settings' → find 'Spectra Accessibility' and enable it.",
            icon = Icons.Rounded.AccessibilityNew,
            isSpecial = true,
            checkGranted = { ctx -> PermissionManager.isAccessibilityEnabled(ctx) },
            openSettings = { ctx -> PermissionManager.openAccessibilitySettings(ctx) }
        ),
        PermissionStep(
            title = "Display Over Other Apps",
            description = "Required for Custom Nav Bar overlay and Volume Style overlays. Tap 'Open Settings' and enable for this app.",
            icon = Icons.Rounded.Layers,
            isSpecial = true,
            checkGranted = { ctx -> PermissionManager.hasOverlayPermission(ctx) },
            openSettings = { ctx -> PermissionManager.openOverlaySettings(ctx) }
        ),
        PermissionStep(
            title = "Notification Access",
            description = "Required for Music Reactive Light to detect music playback. Tap 'Open Settings' → find 'Spectra' and enable.",
            icon = Icons.Rounded.Notifications,
            isSpecial = true,
            checkGranted = { ctx -> PermissionManager.isNotificationListenerEnabled(ctx) },
            openSettings = { ctx -> PermissionManager.openNotificationListenerSettings(ctx) },
            optional = true
        ),
        PermissionStep(
            title = "Usage Access (Stats)",
            description = "Required for Task Manager to show accurate app memory usage. Tap 'Open Settings' → find this app and allow.",
            icon = Icons.Rounded.BarChart,
            isSpecial = true,
            checkGranted = { ctx -> PermissionManager.hasUsageStatsPermission(ctx) },
            openSettings = { ctx -> PermissionManager.openUsageAccessSettings(ctx) },
            optional = true
        ),
        PermissionStep(
            title = "Schedule Exact Alarms",
            description = "Required for Auto Reboot scheduling to trigger at precise times. Tap 'Open Settings' → enable for this app.",
            icon = Icons.Rounded.Alarm,
            isSpecial = true,
            checkGranted = { ctx -> PermissionManager.hasExactAlarmPermission(ctx) },
            openSettings = { ctx -> PermissionManager.openExactAlarmSettings(ctx) },
            optional = true
        ),
        PermissionStep(
            title = "Shizuku Permission",
            description = "Powers App Freezer, Cache Cleaner, and advanced shell features. Install & start Shizuku, then tap 'Grant Permission'.",
            icon = Icons.Rounded.Terminal,
            isSpecial = true,           // routes to openSettings → Shizuku dialog
            checkGranted = { _ -> PermissionManager.isShizukuGranted() },
            openSettings = { ctx -> PermissionManager.requestShizukuPermission(ctx) },
            optional = true
        )
    )
}

// ── Inline Permission Dialog (used per-feature when toggling) ───────────────

@Composable
fun PermissionRequiredDialog(
    title: String,
    message: String,
    isSpecial: Boolean,
    runtimePermissions: List<String> = emptyList(),
    onOpenSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onGranted: (() -> Unit)? = null
) {
    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) onGranted?.invoke()
        onDismiss()
    }

    PetalBottomSheet(
        onDismissRequest = onDismiss,
        title = title,
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PetalTonalButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            ) {
                Text("Cancel")
            }
            PetalButton(
                onClick = {
                    if (isSpecial) {
                        onOpenSettings?.invoke()
                        onDismiss()
                    } else {
                        runtimeLauncher.launch(runtimePermissions.toTypedArray())
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (isSpecial) "Open Settings" else "Grant")
            }
        }
    }
}
