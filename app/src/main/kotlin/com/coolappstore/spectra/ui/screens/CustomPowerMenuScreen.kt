// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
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
fun CustomPowerMenuScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val enabled by AppPreferences.get(AppPreferences.POWER_MENU_ENABLED, false).collectAsState(false)
    val savedStyle by AppPreferences.get(AppPreferences.POWER_MENU_STYLE, "container").collectAsState("container")
    val savedPos by AppPreferences.get(AppPreferences.POWER_MENU_POSITION, "center").collectAsState("center")
    val showPeople by AppPreferences.get(AppPreferences.POWER_MENU_SHOW_PEOPLE, false).collectAsState(false)
    val accessibilityActive = remember { PermissionManager.isAccessibilityEnabled(context) }

    val styles = listOf("container" to "Floating card (compact)", "fullscreen" to "Full-screen overlay with dim")
    val positions = listOf("center" to "Screen center", "near_power" to "Near power button (top-right)")

    SpectraScaffold(
        title = "Custom Power Menu",
        subtitle = "Accessibility power dialog",
        pageKey = "custom_power_menu",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Custom Power Menu",
                    subtitle = "Replace the system power dialog with your own layout",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.Bolt,
                    statusActive = enabled,
                )
            }

            if (!accessibilityActive) {
                item(key = "a11y_warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Service Required",
                        subtitle = "Enable the Spectra accessibility service to use the custom power menu.",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            item(key = "power_menu") {
                PetalSettingsSection(title = "Power Menu") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.PowerSettingsNew,
                            title = "Enable Custom Power Menu",
                            subtitle = "Show custom menu when power button is long-pressed",
                            checked = enabled,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.POWER_MENU_ENABLED, it) } },
                        )
                    }
                }
            }

            item(key = "style") {
                PetalSettingsSection(title = "UI Style") {
                    PetalRowGroup {
                        styles.forEach { (key, label) ->
                            radio(
                                icon = Icons.Rounded.Layers,
                                title = label,
                                selected = savedStyle == key,
                                onClick = { scope.launch { AppPreferences.set(AppPreferences.POWER_MENU_STYLE, key) } },
                            )
                        }
                    }
                }
            }

            item(key = "position") {
                PetalSettingsSection(title = "Position") {
                    PetalRowGroup {
                        positions.forEach { (key, label) ->
                            radio(
                                icon = Icons.Rounded.Place,
                                title = label,
                                selected = savedPos == key,
                                onClick = { scope.launch { AppPreferences.set(AppPreferences.POWER_MENU_POSITION, key) } },
                            )
                        }
                    }
                }
            }

            item(key = "contents") {
                PetalSettingsSection(title = "Menu Contents") {
                    PetalRowGroup {
                        stat(icon = Icons.Rounded.PowerSettingsNew, label = "Power Off", value = "Included")
                        stat(icon = Icons.Rounded.RestartAlt, label = "Restart", value = "Included")
                        stat(icon = Icons.Rounded.Lock, label = "Lock Screen", value = "Included")
                        stat(icon = Icons.Rounded.Security, label = "Lockdown Mode", value = "Included")
                        toggle(
                            icon = Icons.Rounded.Contacts,
                            title = "Show People / Contacts",
                            subtitle = "Quick-dial favourite contacts from the power menu",
                            checked = showPeople,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.POWER_MENU_SHOW_PEOPLE, it) } },
                        )
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "How to trigger",
                    subtitle = "When enabled, long-pressing the physical power button shows this menu instead of (or alongside) the system one. Requires Accessibility Service.",
                    isError = false,
                )
            }
        }
    }
}
