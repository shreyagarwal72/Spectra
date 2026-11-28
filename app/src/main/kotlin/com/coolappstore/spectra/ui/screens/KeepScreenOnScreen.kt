// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.launch

@Composable
fun KeepScreenOnScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.KEEP_SCREEN_ON_ENABLED, false).collectAsState(false)
    val timeoutMins by AppPreferences.get(AppPreferences.KEEP_SCREEN_ON_TIMEOUT, -1).collectAsState(-1)
    val canWriteSettings = Settings.System.canWrite(context)

    SpectraScaffold(
        title = "Keep Screen On",
        subtitle = "Wake-lock display control",
        pageKey = "keep_screen_on",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Keep Screen Awake",
                    subtitle = "Prevent display from sleeping automatically",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.Lightbulb,
                    statusActive = enabled,
                )
            }

            if (!canWriteSettings) {
                item(key = "perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "WRITE_SETTINGS Permission Required",
                        subtitle = "Needed to control screen timeout",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                    )
                }
            }

            item(key = "control") {
                PetalSettingsSection(title = "Screen Control") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Lightbulb,
                            title = "Keep Screen On",
                            subtitle = "Prevent screen from turning off automatically",
                            checked = enabled,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.KEEP_SCREEN_ON_ENABLED, it) }
                            },
                        )
                    }
                }
            }

            item(key = "timeout") {
                val options = listOf(-1 to "Indefinite", 5 to "5 minutes", 15 to "15 minutes", 30 to "30 minutes", 60 to "60 minutes")
                PetalSettingsSection(title = "Auto-Off Timeout") {
                    PetalRowGroup {
                        options.forEach { (mins, label) ->
                            radio(
                                icon = Icons.Rounded.Timer,
                                title = label,
                                selected = timeoutMins == mins,
                                onClick = {
                                    scope.launch { AppPreferences.set(AppPreferences.KEEP_SCREEN_ON_TIMEOUT, mins) }
                                },
                            )
                        }
                    }
                }
            }

            item(key = "qs") {
                PetalInfoCard(
                    icon = Icons.Rounded.Lightbulb,
                    title = "Quick Settings Tile",
                    subtitle = "Add 'Keep Screen On' to your Quick Settings panel. Swipe down → Edit tiles → drag it in.",
                    isError = false,
                )
            }
        }
    }
}
