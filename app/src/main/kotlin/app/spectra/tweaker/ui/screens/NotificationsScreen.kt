// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.BuildConfig
import app.spectra.tweaker.permissions.PermissionManager
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalGroupStatRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.statusColors
import app.spectra.tweaker.ui.navigation.Screen

@Composable
fun NotificationsScreen(navController: NavController) {
    val context = LocalContext.current
    val statusColors = MaterialTheme.colorScheme.statusColors

    val shizukuReady = ShizukuManager.isReady()
    val hasOverlay = PermissionManager.hasOverlayPermission(context)
    val accessibilityOn = PermissionManager.isAccessibilityEnabled(context)

    SpectraScaffold(
        title = "Updates",
        subtitle = "What's new in v${BuildConfig.VERSION_NAME}",
        pageKey = "notifications",
        onBack = null,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "whats_new_hero") {
                PetalInfoCard(
                    icon = Icons.Rounded.NewReleases,
                    title = "Spectra v${BuildConfig.VERSION_NAME} is active",
                    subtitle = "M3E Fake Call overhaul, 3-button Power Menu, Quick Shizuku Tools, and 4-tab floating navigation.",
                )
            }

            item(key = "featured") {
                PetalSettingsSection(title = "What's New — Try It") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Call,
                                label = "M3E Fake Call",
                                subtitle = "Full-screen Telecom call UI, ringtone & quick replies",
                                value = "Try it",
                                valueColor = MaterialTheme.colorScheme.primary,
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.FakeCall.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.VolumeUp,
                                label = "Volume & Power Panel",
                                subtitle = "Android 17 sizing, active stream icon & 3-button power menu",
                                value = "Try it",
                                valueColor = MaterialTheme.colorScheme.primary,
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.VolumeStyles.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Tune,
                                label = "Quick Shizuku Tools",
                                subtitle = "Deep Doze, 0.5x animations, captive portal & show touches",
                                value = "Try it",
                                valueColor = MaterialTheme.colorScheme.primary,
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.Shizuku.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Apps,
                                label = "App Profiles",
                                subtitle = "Per-app DPI, brightness, volume & orientation",
                                value = "Try it",
                                valueColor = MaterialTheme.colorScheme.primary,
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.AppProfiles.route) },
                            )
                        }
                    }
                }
            }

            item(key = "service_alerts") {
                PetalSettingsSection(title = "System & Service Alerts") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = if (shizukuReady) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                label = "Shizuku Service",
                                subtitle = if (shizukuReady) "Running & authorized" else "Tap to set up Shizuku",
                                value = if (shizukuReady) "Ready" else "Setup",
                                valueColor = if (shizukuReady) statusColors.success else MaterialTheme.colorScheme.error,
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.Shizuku.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = if (hasOverlay && accessibilityOn) Icons.Rounded.Security else Icons.Rounded.Build,
                                label = "Overlay & Accessibility",
                                subtitle = if (hasOverlay && accessibilityOn) "All permissions granted" else "Required for Volume Panel & gestures",
                                value = if (hasOverlay && accessibilityOn) "OK" else "Fix",
                                valueColor = if (hasOverlay && accessibilityOn) statusColors.success else MaterialTheme.colorScheme.error,
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.PermissionSetup.route) },
                            )
                        }
                    }
                }
            }

            item(key = "community") {
                PetalSettingsSection(title = "Community & Support") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Forum,
                                label = "GitHub Discussions",
                                subtitle = "Share feedback, ideas & questions",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/shreyagarwal72/Spectra/discussions")),
                                    )
                                },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Coffee,
                                label = "Buy Me a Coffee",
                                subtitle = "Support Spectra development",
                                value = "Support",
                                position = pos,
                                variant = variant,
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://buymeacoffee.com/hereyourchampion")),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
