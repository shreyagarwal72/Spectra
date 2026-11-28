// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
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
import com.coolappstore.spectra.features.cache.CacheCleanerHelper
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalGroupIconBadge
import com.coolappstore.spectra.ui.m3e.PetalGroupListRow
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalLoadingIndicator
import com.coolappstore.spectra.ui.m3e.PetalTonalButton
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraContainedLoadingIndicator
import com.coolappstore.spectra.ui.m3e.SpectraPullToRefreshBox
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.SpectraSearchField
import com.coolappstore.spectra.ui.m3e.petalBadgeVariantFor
import com.coolappstore.spectra.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun CacheCleanerScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var shizukuAvailable by remember { mutableStateOf(false) }
    var cleaning by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf(listOf<ApplicationInfo>()) }
    var selectedApps by remember { mutableStateOf(setOf<String>()) }
    var loadingApps by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                shizukuAvailable = CacheCleanerHelper.isShizukuReady()
                if (shizukuAvailable && apps.isEmpty()) {
                    loadingApps = true
                    scope.launch(Dispatchers.IO) {
                        apps = context.packageManager.getInstalledApplications(0)
                            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
                            .sortedBy { context.packageManager.getApplicationLabel(it).toString() }
                        loadingApps = false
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
        title = "Cache Cleaner",
        subtitle = "Clear app caches via Shizuku",
        pageKey = "cache_cleaner",
        onBack = { navController.popBackStack() },
        headerBottomContent = if (shizukuAvailable && apps.isNotEmpty()) {
            {
                SpectraSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search apps…",
                )
            }
        } else null,
    ) { padding ->
        SpectraPullToRefreshBox(
            isRefreshing = loadingApps,
            onRefresh = {
                shizukuAvailable = CacheCleanerHelper.isShizukuReady()
                if (shizukuAvailable) {
                    loadingApps = true
                    scope.launch(Dispatchers.IO) {
                        apps = context.packageManager.getInstalledApplications(0)
                            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
                            .sortedBy { context.packageManager.getApplicationLabel(it).toString() }
                        loadingApps = false
                    }
                }
            },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = if (shizukuAvailable) "Shizuku Active" else "Shizuku Required",
                    subtitle = if (shizukuAvailable) "Ready to clear app caches" else "Run: adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh",
                    statusText = if (shizukuAvailable) "Ready" else "Shizuku Needed",
                    icon = Icons.Rounded.CleaningServices,
                    statusActive = shizukuAvailable,
                )
            }

            item(key = "actions") {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PetalButton(
                        onClick = {
                            cleaning = true
                            result = ""
                            val targets = if (selectedApps.isNotEmpty()) selectedApps.toList() else null
                            scope.launch {
                                try {
                                    val cleared = if (targets != null) {
                                        CacheCleanerHelper.clearCacheForPackages(context, targets)
                                    } else {
                                        CacheCleanerHelper.clearAllCache(context)
                                    }
                                    result = if (cleared > 0) "Cleared caches for $cleared apps" else "No caches cleared"
                                    selectedApps = emptySet()
                                    Toast.makeText(
                                        context,
                                        if (cleared > 0) "Cleared $cleared app caches" else "Failed — Shizuku needed",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } catch (e: Exception) {
                                    result = "Error: ${e.message}"
                                } finally {
                                    cleaning = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !cleaning && shizukuAvailable,
                    ) {
                        if (cleaning) {
                            PetalLoadingIndicator(Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Icon(Icons.Rounded.CleaningServices, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                cleaning -> "Clearing…"
                                selectedApps.isNotEmpty() -> "Clear (${selectedApps.size})"
                                else -> "Clear All"
                            },
                            style = PetalText.button,
                        )
                    }
                    PetalTonalButton(
                        onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=moe.shizuku.privileged.api"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Get Shizuku", style = PetalText.button)
                    }
                }
            }

            if (result.isNotEmpty()) {
                item(key = "result") {
                    val isOk = result.startsWith("Cleared")
                    PetalInfoCard(
                        icon = if (isOk) Icons.Rounded.CleaningServices else Icons.Rounded.Warning,
                        title = if (isOk) "Cache Cleared" else "Clean Status",
                        subtitle = result,
                        isError = !isOk,
                    )
                }
            }

            if (shizukuAvailable && apps.isNotEmpty()) {
                item(key = "select_all") {
                    PetalSettingsSection(title = "Selection") {
                        PetalRowGroup {
                            checkbox(
                                icon = Icons.Rounded.SelectAll,
                                title = "Select All (${displayedApps.size} apps)",
                                subtitle = "${selectedApps.size} selected",
                                checked = selectedApps.size == displayedApps.size && displayedApps.isNotEmpty(),
                                onCheckedChange = {
                                    selectedApps = if (it) displayedApps.map { a -> a.packageName }.toSet() else emptySet()
                                },
                            )
                        }
                    }
                }

                item(key = "apps") {
                    PetalSettingsSection(title = "Apps (${displayedApps.size})") {
                        if (loadingApps) {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                SpectraContainedLoadingIndicator()
                            }
                        } else {
                            displayedApps.forEachIndexed { idx, app ->
                                val name = context.packageManager.getApplicationLabel(app).toString()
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
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = {
                                                selectedApps = if (it) selectedApps + app.packageName else selectedApps - app.packageName
                                            },
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            } else if (shizukuAvailable && loadingApps) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        SpectraContainedLoadingIndicator()
                    }
                }
            }
            }
        }
    }
}
