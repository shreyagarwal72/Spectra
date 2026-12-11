// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoNotDisturb
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch

@Composable
fun FlipToDndScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false).collectAsState(false)
    val nm = context.getSystemService(NotificationManager::class.java)
    val hasDnd = nm?.isNotificationPolicyAccessGranted == true

    SpectraScaffold(
        title = "Flip to DND",
        subtitle = "Face-down Do Not Disturb",
        pageKey = "flip_to_dnd",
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
                    title = "Flip to Silence",
                    subtitle = "Place your phone face-down to activate Do Not Disturb",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = SpectraIcons.DoNotDisturb,
                    statusActive = enabled,
                )
            }

            if (!hasDnd) {
                item(key = "dnd_perm") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Do Not Disturb Access Required",
                        subtitle = "Tap Grant to allow this app to manage DND mode.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                    )
                }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Flip to DND") {
                    PetalRowGroup {
                        toggle(
                            icon = SpectraIcons.DoNotDisturb,
                            title = "Enable Flip to DND",
                            subtitle = "Flip face-down → DND on, flip back → DND off",
                            checked = enabled,
                            onCheckedChange = {
                                if (!hasDnd) return@toggle
                                scope.launch { AppPreferences.set(AppPreferences.FLIP_DND_ENABLED, it) }
                            },
                        )
                    }
                }
            }

            item(key = "how") {
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "How it Works",
                    subtitle = "The accelerometer detects when the Z-axis reads below -7 m/s² (face-down). DND is activated immediately and disabled when you flip the phone back up.",
                    isError = false,
                )
            }
        }
    }
}
