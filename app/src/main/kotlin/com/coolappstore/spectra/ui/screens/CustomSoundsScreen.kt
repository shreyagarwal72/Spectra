// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.utils.PermissionManager
import kotlinx.coroutines.launch

@Composable
fun CustomSoundsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tapEnabled by AppPreferences.get(AppPreferences.TAP_SOUND_ENABLED, false).collectAsState(false)
    val lockEnabled by AppPreferences.get(AppPreferences.LOCK_SOUND_ENABLED, false).collectAsState(false)
    val unlockEnabled by AppPreferences.get(AppPreferences.UNLOCK_SOUND_ENABLED, false).collectAsState(false)
    val chargeEnabled by AppPreferences.get(AppPreferences.CHARGING_SOUND_ENABLED, false).collectAsState(false)
    val tapUri by AppPreferences.get(AppPreferences.TAP_SOUND_URI, "").collectAsState("")
    val lockUri by AppPreferences.get(AppPreferences.LOCK_SOUND_URI, "").collectAsState("")
    val unlockUri by AppPreferences.get(AppPreferences.UNLOCK_SOUND_URI, "").collectAsState("")
    val chargeUri by AppPreferences.get(AppPreferences.CHARGING_SOUND_URI, "").collectAsState("")
    var pickingFor by remember { mutableStateOf("") }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.toString()?.let { uriStr ->
            scope.launch {
                when (pickingFor) {
                    "tap" -> AppPreferences.set(AppPreferences.TAP_SOUND_URI, uriStr)
                    "lock" -> AppPreferences.set(AppPreferences.LOCK_SOUND_URI, uriStr)
                    "unlock" -> AppPreferences.set(AppPreferences.UNLOCK_SOUND_URI, uriStr)
                    "charge" -> AppPreferences.set(AppPreferences.CHARGING_SOUND_URI, uriStr)
                }
            }
        }
    }

    val accessibilityOk by remember {
        mutableStateOf(PermissionManager.isAccessibilityEnabled(context))
    }
    val activeCount = listOf(tapEnabled && accessibilityOk, lockEnabled, unlockEnabled, chargeEnabled).count { it }

    SpectraScaffold(
        title = "Custom Sounds",
        subtitle = "Tap, lock, unlock & charging audio",
        pageKey = "custom_sounds",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Custom Event Sounds",
                    subtitle = "Assign custom audio files to system events",
                    statusText = "$activeCount of 4 active",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    statusActive = activeCount > 0,
                )
            }

            if (!accessibilityOk) {
                item(key = "a11y_warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Required for Tap Sound",
                        subtitle = "Tap sounds use the Accessibility Service to detect screen touches. Enable it to use this feature.",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            @Composable
            fun soundSection(
                sectionTitle: String,
                icon: ImageVector,
                toggleLabel: String,
                toggleSub: String,
                enabled: Boolean,
                onToggle: (Boolean) -> Unit,
                fileUri: String,
                onBrowse: () -> Unit,
            ) {
                PetalSettingsSection(title = sectionTitle) {
                    PetalRowGroup {
                        toggle(
                            icon = icon,
                            title = toggleLabel,
                            subtitle = toggleSub,
                            checked = enabled,
                            onCheckedChange = onToggle,
                        )
                        action(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Sound File",
                            subtitle = if (fileUri.isEmpty()) "No file selected — tap Browse" else Uri.parse(fileUri).lastPathSegment ?: "File selected",
                            actionLabel = "Browse",
                            onClick = onBrowse,
                        )
                    }
                }
            }

            item(key = "tap") {
                soundSection(
                    sectionTitle = "Tap Sound",
                    icon = Icons.Rounded.TouchApp,
                    toggleLabel = "Custom Tap Sound",
                    toggleSub = "Play sound on every screen tap",
                    enabled = tapEnabled && accessibilityOk,
                    onToggle = { if (accessibilityOk) scope.launch { AppPreferences.set(AppPreferences.TAP_SOUND_ENABLED, it) } },
                    fileUri = tapUri,
                    onBrowse = { pickingFor = "tap"; audioPicker.launch("audio/*") },
                )
            }

            item(key = "lock") {
                soundSection(
                    sectionTitle = "Lock Sound",
                    icon = Icons.Rounded.Lock,
                    toggleLabel = "Screen Lock Sound",
                    toggleSub = "Sound when screen locks",
                    enabled = lockEnabled,
                    onToggle = { scope.launch { AppPreferences.set(AppPreferences.LOCK_SOUND_ENABLED, it) } },
                    fileUri = lockUri,
                    onBrowse = { pickingFor = "lock"; audioPicker.launch("audio/*") },
                )
            }

            item(key = "unlock") {
                soundSection(
                    sectionTitle = "Unlock Sound",
                    icon = Icons.Rounded.LockOpen,
                    toggleLabel = "Unlock Sound",
                    toggleSub = "After PIN/biometric unlock",
                    enabled = unlockEnabled,
                    onToggle = { scope.launch { AppPreferences.set(AppPreferences.UNLOCK_SOUND_ENABLED, it) } },
                    fileUri = unlockUri,
                    onBrowse = { pickingFor = "unlock"; audioPicker.launch("audio/*") },
                )
            }

            item(key = "charge") {
                soundSection(
                    sectionTitle = "Charging Sound",
                    icon = Icons.Rounded.BatteryChargingFull,
                    toggleLabel = "Charging Connect Sound",
                    toggleSub = "Plays when charger is plugged in",
                    enabled = chargeEnabled,
                    onToggle = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_SOUND_ENABLED, it) } },
                    fileUri = chargeUri,
                    onBrowse = { pickingFor = "charge"; audioPicker.launch("audio/*") },
                )
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "How it works",
                    subtitle = "Tap/unlock sounds use the Accessibility Service. Lock/charge sounds use broadcast receivers. Unlock fires only after successful biometric or PIN auth.",
                    isError = false,
                )
            }
        }
    }
}
