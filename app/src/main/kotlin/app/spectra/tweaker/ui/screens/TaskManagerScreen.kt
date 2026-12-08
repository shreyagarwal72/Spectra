// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.features.taskmanager.ActiveAppInfo
import app.spectra.tweaker.features.taskmanager.ActiveAppsHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraContainedLoadingIndicator
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun TaskManagerScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    var apps by remember { mutableStateOf<List<ActiveAppInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var totalMb by remember { mutableLongStateOf(0L) }
    var availMb by remember { mutableLongStateOf(0L) }
    var usedMb by remember { mutableLongStateOf(0L) }
    var includeSystem by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var stoppingPkg by remember { mutableStateOf<String?>(null) }
    var selectedApp by remember { mutableStateOf<ActiveAppInfo?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            val snap = ActiveAppsHelper.getActiveApps(context, includeSystem = includeSystem)
            totalMb = snap.totalMb
            availMb = snap.availMb
            usedMb = snap.usedMb
            apps = snap.apps
            loading = false
        }
    }

    LaunchedEffect(shizukuReady, includeSystem) {
        ShizukuManager.refreshState()
        refresh()
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ShizukuManager.refreshState()
                refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter {
            it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    SpectraScaffold(
        title = "Active Apps",
        subtitle = if (shizukuReady) "${filtered.size} running" else "Shizuku required",
        pageKey = "task_manager",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Refresh",
                onClick = { refresh() },
            )
        },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "ram_card") {
                val frac = if (totalMb > 0L) (usedMb.toFloat() / totalMb.toFloat()).coerceIn(0f, 1f) else 0f
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Memory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                "${usedMb} / ${totalMb} MB",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        )
                        Text(
                            "${availMb} MB available • ${apps.count { it.hasForegroundService }} with foreground services",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!shizukuReady) {
                item(key = "shizuku_needed") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Memory,
                        title = "Shizuku is not ready",
                        subtitle = "Android blocks apps from reading other running processes. Connect Shizuku (or wireless ADB) to list active apps with exact PSS/RSS memory, foreground services, CPU, and force-stop controls.",
                        isError = true,
                        actionLabel = "Set up Shizuku",
                        onAction = {
                            navController.navigate(Screen.Shizuku.route) { launchSingleTop = true }
                        },
                    )
                }
            } else {
                item(key = "controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Search active apps or packages") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = includeSystem,
                                onClick = { includeSystem = !includeSystem },
                                label = { Text("System apps") },
                            )
                        }
                    }
                }

                if (loading && apps.isEmpty()) {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SpectraContainedLoadingIndicator()
                        }
                    }
                } else if (filtered.isEmpty()) {
                    item(key = "empty") {
                        PetalInfoCard(
                            icon = Icons.Rounded.Memory,
                            title = "No matching active apps",
                            subtitle = if (query.isNotBlank()) "Try clearing your search filter." else "Tap refresh to query running processes.",
                        )
                    }
                } else {
                    itemsIndexed(filtered, key = { _, app -> app.packageName }) { index, app ->
                        val pos = petalGroupPositionFor(index, filtered.size)
                        ActiveAppRow(
                            app = app,
                            position = pos,
                            stopping = stoppingPkg == app.packageName,
                            onClick = { selectedApp = app },
                            onStop = {
                                scope.launch {
                                    stoppingPkg = app.packageName
                                    val ok = ActiveAppsHelper.forceStopApp(app.packageName)
                                    stoppingPkg = null
                                    Toast.makeText(
                                        context,
                                        if (ok) "Stopped ${app.appName}" else "Could not stop ${app.appName}",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    if (ok) refresh()
                                }
                            },
                            onAppInfo = {
                                runCatching { context.startActivity(ActiveAppsHelper.appInfoIntent(app.packageName)) }
                            },
                        )
                    }
                }
            }
        }
    }

    selectedApp?.let { app ->
        PetalBottomSheet(
            onDismissRequest = { selectedApp = null },
            title = app.appName,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DetailLine("Package", app.packageName)
                if (app.versionName.isNotBlank()) DetailLine("Version", app.versionName)
                DetailLine("State", if (app.hasForegroundService) "${app.processState} (FG Service)" else app.processState)
                DetailLine("PID / UID", "${if (app.pid > 0) app.pid else "—"} / ${app.uid}")
                DetailLine("PSS / RSS", "${formatKb(app.pssKb)} / ${formatKb(maxOf(app.rssKb, app.vmRssKb))}")
                if (app.cpuPercent > 0f) DetailLine("CPU", String.format(Locale.US, "%.1f%%", app.cpuPercent))
                if (app.uptime.isNotBlank()) DetailLine("Uptime", app.uptime)

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PetalTonalButton(
                        onClick = {
                            selectedApp = null
                            runCatching { context.startActivity(ActiveAppsHelper.appInfoIntent(app.packageName)) }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("App info")
                    }
                    PetalButton(
                        onClick = {
                            val target = app
                            selectedApp = null
                            scope.launch {
                                stoppingPkg = target.packageName
                                val ok = ActiveAppsHelper.forceStopApp(target.packageName)
                                stoppingPkg = null
                                Toast.makeText(
                                    context,
                                    if (ok) "Stopped ${target.appName}" else "Could not stop ${target.appName}",
                                    Toast.LENGTH_SHORT,
                                ).show()
                                if (ok) refresh()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop")
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ActiveAppRow(
    app: ActiveAppInfo,
    position: PetalGroupPosition,
    stopping: Boolean,
    onClick: () -> Unit,
    onStop: () -> Unit,
    onAppInfo: () -> Unit,
) {
    val context = LocalContext.current
    val iconBitmap by produceState<Bitmap?>(initialValue = null, key1 = app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(app.packageName).toBitmap(96, 96)
            }.getOrNull()
        }
    }
    val memText = formatKb(app.memoryKb)
    val rssKb = maxOf(app.rssKb, app.vmRssKb)
    val subParts = buildList {
        add(app.processState)
        if (rssKb > 0L && app.pssKb > 0L) add("RSS ${formatKb(rssKb)}")
        if (app.cpuPercent > 0f) add(String.format(Locale.US, "%.1f%% CPU", app.cpuPercent))
        if (app.uptime.isNotBlank()) add(app.uptime)
    }.joinToString(" • ")

    PetalGroupContainerCard(position = position) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        app.appName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (app.hasForegroundService) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                        ) {
                            Text(
                                "FG",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    subParts,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    memText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onAppInfo, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Info, contentDescription = "App info", modifier = Modifier.size(18.dp))
                    }
                    Button(
                        onClick = onStop,
                        enabled = !stopping,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        modifier = Modifier.height(30.dp),
                    ) {
                        Text(if (stopping) "..." else "Stop", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

private fun formatKb(kb: Long): String {
    if (kb <= 0L) return "0 MB"
    val mb = kb / 1024.0
    return if (mb >= 1024.0) String.format(Locale.US, "%.2f GB", mb / 1024.0)
    else String.format(Locale.US, "%.0f MB", mb)
}
