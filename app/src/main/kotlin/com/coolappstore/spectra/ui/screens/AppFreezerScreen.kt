// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.navigation.NavController
import com.coolappstore.spectra.features.appfreezer.AppFreezerHelper
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalGroupIconBadge
import com.coolappstore.spectra.ui.m3e.PetalGroupListRow
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalLoadingIndicator
import com.coolappstore.spectra.ui.m3e.PetalOutlinedButton
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.PetalTonalButton
import com.coolappstore.spectra.ui.m3e.SpectraContainedLoadingIndicator
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.SpectraSearchField
import com.coolappstore.spectra.ui.m3e.petalBadgeVariantFor
import com.coolappstore.spectra.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun AppFreezerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shizukuReady by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf(listOf<ApplicationInfo>()) }
    var frozenApps by remember { mutableStateOf(setOf<String>()) }
    var selectedApps by remember { mutableStateOf(setOf<String>()) }
    var loading by remember { mutableStateOf(false) }
    var freezingInProgress by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                shizukuReady = AppFreezerHelper.isShizukuReady()
                if (shizukuReady && apps.isEmpty()) {
                    loading = true
                    scope.launch(Dispatchers.IO) {
                        apps = AppFreezerHelper.getUserApps(context)
                        loading = false
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val displayedApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) apps
        else apps.filter {
            context.packageManager.getApplicationLabel(it).toString()
                .contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    SpectraScaffold(
        title = "App Freezer",
        subtitle = if (apps.isNotEmpty()) "${apps.size} apps · ${frozenApps.size} stopped" else "Force-stop apps via Shizuku",
        pageKey = "app_freezer",
        onBack = { navController.popBackStack() },
        headerBottomContent = if (shizukuReady && !loading) {
            {
                SpectraSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search apps…",
                )
            }
        } else null,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "App Freezer",
                    subtitle = "Force-stop selected apps immediately via Shizuku",
                    statusText = if (shizukuReady) "${frozenApps.size} stopped" else "Shizuku Needed",
                    icon = Icons.Rounded.AcUnit,
                    statusActive = shizukuReady,
                )
            }

            if (!shizukuReady) {
                item(key = "shizuku_warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Shizuku Required",
                        subtitle = "Start Shizuku first: adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh",
                        isError = true,
                        actionLabel = "Get Shizuku",
                        onAction = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=moe.shizuku.privileged.api"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                    )
                }
            } else if (loading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        SpectraContainedLoadingIndicator()
                    }
                }
            } else {
                item(key = "actions_primary") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PetalButton(
                            onClick = {
                                if (selectedApps.isEmpty()) return@PetalButton
                                freezingInProgress = true
                                scope.launch(Dispatchers.IO) {
                                    selectedApps.forEach { pkg -> AppFreezerHelper.freezeApp(pkg) }
                                    frozenApps = frozenApps + selectedApps
                                    selectedApps = emptySet()
                                    freezingInProgress = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = selectedApps.isNotEmpty() && !freezingInProgress,
                        ) {
                            if (freezingInProgress) {
                                PetalLoadingIndicator(Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Icon(Icons.Rounded.AcUnit, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Freeze (${selectedApps.size})", style = PetalText.button)
                        }
                        PetalOutlinedButton(
                            onClick = {
                                if (selectedApps.isEmpty()) return@PetalOutlinedButton
                                scope.launch(Dispatchers.IO) {
                                    selectedApps.forEach { pkg -> AppFreezerHelper.unfreezeApp(pkg) }
                                    frozenApps = frozenApps - selectedApps
                                    selectedApps = emptySet()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = selectedApps.isNotEmpty() && !freezingInProgress,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Unfreeze", style = PetalText.button)
                        }
                    }
                }

                item(key = "actions_secondary") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PetalTonalButton(
                            onClick = {
                                selectedApps = if (selectedApps.size == displayedApps.size) emptySet()
                                else displayedApps.map { it.packageName }.toSet()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.SelectAll, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (selectedApps.size == displayedApps.size && displayedApps.isNotEmpty()) "Deselect All" else "Select All",
                                style = PetalText.button,
                            )
                        }
                        PetalTonalButton(
                            onClick = {
                                freezingInProgress = true
                                scope.launch(Dispatchers.IO) {
                                    apps.forEach { AppFreezerHelper.freezeApp(it.packageName) }
                                    frozenApps = apps.map { it.packageName }.toSet()
                                    selectedApps = emptySet()
                                    freezingInProgress = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !freezingInProgress,
                        ) {
                            Icon(Icons.Rounded.AcUnit, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop All", style = PetalText.button)
                        }
                    }
                }

                item(key = "apps") {
                    PetalSettingsSection(title = "Installed Apps (${displayedApps.size})") {
                        if (displayedApps.isEmpty()) {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("No apps found", style = PetalText.rowSubtitle)
                            }
                        } else {
                            displayedApps.forEachIndexed { idx, app ->
                                val name = context.packageManager.getApplicationLabel(app).toString()
                                val isFrozen = frozenApps.contains(app.packageName)
                                val isChecked = selectedApps.contains(app.packageName)
                                val (badgeBg, badgeFg) = petalBadgeVariantFor(idx).colors()
                                PetalGroupListRow(
                                    position = petalGroupPositionFor(idx, displayedApps.size),
                                    selected = isChecked,
                                    onClick = {
                                        selectedApps = if (isChecked) selectedApps - app.packageName else selectedApps + app.packageName
                                    },
                                    leading = {
                                        PetalGroupIconBadge(
                                            icon = Icons.Rounded.Apps,
                                            container = badgeBg,
                                            tint = badgeFg,
                                        )
                                    },
                                    content = {
                                        Text(name, style = PetalText.rowTitle, maxLines = 1)
                                        Text(app.packageName, style = PetalText.rowSubtitle, maxLines = 1)
                                    },
                                    trailing = {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (isFrozen) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                ) {
                                                    Text(
                                                        "Stopped",
                                                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        style = PetalText.badge,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                            }
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = {
                                                    selectedApps = if (it) selectedApps + app.packageName else selectedApps - app.packageName
                                                },
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
