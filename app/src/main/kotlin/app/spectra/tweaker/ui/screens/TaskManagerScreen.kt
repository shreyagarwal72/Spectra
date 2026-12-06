// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.appfreezer.AppFreezerHelper
import app.spectra.tweaker.features.debloater.DebloaterHelper
import app.spectra.tweaker.features.mixedaudio.AudioFocusMode
import app.spectra.tweaker.features.mixedaudio.MixedAudioHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupIconBadge
import app.spectra.tweaker.ui.m3e.PetalGroupListRow
import app.spectra.tweaker.ui.m3e.PetalGroupRadioRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalLoadingIndicator
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraContainedLoadingIndicator
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.LocalSpectraHeaderHeight
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalBadgeVariantFor
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.statusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppProcess(
    val name: String,
    val packageName: String,
    val memoryMb: Float,
    val pid: Int = -1
)

@Composable
fun TaskManagerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var processes by remember { mutableStateOf<List<AppProcess>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var totalMb by remember { mutableLongStateOf(0L) }
    var availMb by remember { mutableLongStateOf(0L) }
    val ramHistory = remember { mutableStateListOf<Float>() }
    var intervalSec by remember { mutableIntStateOf(5) }
    LaunchedEffect(Unit) {
        AppPreferences.get(AppPreferences.TASK_UPDATE_INTERVAL, 5).collect { intervalSec = it }
    }
    var showIntervalPicker by remember { mutableStateOf(false) }
    val intervalOptions = listOf(2 to "2s", 5 to "5s", 10 to "10s", 30 to "30s", 60 to "1 min")
    var usingShizuku by remember { mutableStateOf(false) }
    var killingPid by remember { mutableStateOf(-1) }
    var selectedProc by remember { mutableStateOf<AppProcess?>(null) }

    // Try to get process list — prefer Shizuku dumpsys, fallback to ActivityManager
    suspend fun loadProcesses() {
        withContext(Dispatchers.IO) {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val pm = context.packageManager
            val memInfo = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            totalMb = memInfo.totalMem / 1024 / 1024
            availMb = memInfo.availMem / 1024 / 1024
            val usedPct = 1f - availMb.toFloat() / totalMb.toFloat()
            withContext(Dispatchers.Main) {
                ramHistory.add(usedPct.coerceIn(0f, 1f))
                if (ramHistory.size > 30) ramHistory.removeAt(0)
            }

            val shizukuReady = AppFreezerHelper.isShizukuReady()
            val result = mutableListOf<AppProcess>()

            if (shizukuReady) {
                // Shizuku path — use `dumpsys meminfo -a` for full process info
                try {
                    withContext(Dispatchers.Main) { usingShizuku = true }
                    val proc = Runtime.getRuntime().exec(
                        arrayOf("sh", "-c", "dumpsys meminfo --oom | grep -E '^\\s+[0-9]+' | head -60")
                    )
                    val lines = proc.inputStream.bufferedReader().readLines()
                    proc.waitFor()

                    lines.forEach { line ->
                        val parts = line.trim().split(Regex("\\s+"))
                        if (parts.size >= 3) {
                            val memKb = parts[0].toLongOrNull() ?: return@forEach
                            val pid = parts[1].toIntOrNull() ?: -1
                            val rawPkg = parts.lastOrNull() ?: return@forEach
                            val pkg = rawPkg.split(":").first()
                            val appName = try {
                                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                            } catch (_: Exception) { pkg }
                            result.add(AppProcess(appName, pkg, memKb / 1024f, pid))
                        }
                    }
                } catch (_: Exception) {
                    withContext(Dispatchers.Main) { usingShizuku = false }
                }
            }

            // Fallback or supplement with ActivityManager running processes
            if (result.isEmpty()) {
                withContext(Dispatchers.Main) { usingShizuku = false }
                val running = am.runningAppProcesses ?: emptyList()
                running.forEach { proc ->
                    val memMb = am.getProcessMemoryInfo(intArrayOf(proc.pid))
                        .firstOrNull()?.totalPss?.div(1024f) ?: 0f
                    val pkg = proc.processName.split(":").first()
                    val label = try {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    } catch (_: Exception) { proc.processName }
                    result.add(AppProcess(label, pkg, memMb, proc.pid))
                }
            }

            val sorted = result.sortedByDescending { it.memoryMb }
            withContext(Dispatchers.Main) { processes = sorted; loading = false }
        }
    }

    suspend fun killProcess(proc: AppProcess) {
        withContext(Dispatchers.IO) {
            try {
                if (AppFreezerHelper.isShizukuReady() && proc.pid > 0) {
                    Runtime.getRuntime().exec(arrayOf("sh", "-c", "kill -9 ${proc.pid}")).waitFor()
                } else {
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                    am.killBackgroundProcesses(proc.packageName)
                }
                delay(300)
                loadProcesses()
            } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("TaskManagerScreen", "Handled Exception", e) }
        }
    }

    // Auto-refresh loop
    LaunchedEffect(intervalSec) {
        while (true) { loadProcesses(); delay(intervalSec * 1000L) }
    }

    selectedProc?.let { proc ->
        PetalBottomSheet(
            onDismissRequest = { selectedProc = null },
            title = "App Power Guard • ${proc.name}",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${proc.packageName} (${"%.1f".format(proc.memoryMb)} MB)", style = PetalText.rowSubtitle)
                PetalButton(
                    onClick = {
                        scope.launch {
                            killProcess(proc)
                            selectedProc = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Force Stop Process") }
                PetalTonalButton(
                    enabled = ShizukuManager.isReady(),
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { DebloaterHelper.setPackageEnabled(proc.packageName, false) }
                            selectedProc = null
                            loadProcesses()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Freeze / Disable App") }
                PetalTonalButton(
                    enabled = ShizukuManager.isReady(),
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { MixedAudioHelper.setMuted(proc.packageName, true) }
                            selectedProc = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Mute Audio (PLAY_AUDIO deny)") }
                PetalTonalButton(
                    enabled = ShizukuManager.isReady(),
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                MixedAudioHelper.setFocusMode(proc.packageName, AudioFocusMode.IGNORED)
                            }
                            selectedProc = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Allow Multi-Audio (Ignore Focus)") }
            }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val statusColors = MaterialTheme.colorScheme.statusColors

    SpectraScaffold(
        title = "Task Manager",
        subtitle = if (usingShizuku) "Shizuku full access" else "Standard mode",
        pageKey = "task_manager",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(Icons.Rounded.Timer, "Refresh interval", onClick = { showIntervalPicker = true })
            HeaderActionIcon(Icons.Rounded.Refresh, "Refresh", onClick = { scope.launch { loadProcesses() } })
        }, contentBehindNavBar = true) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(top = LocalSpectraHeaderHeight.current)) {

            // Shizuku badge
            if (usingShizuku) {
                PetalInfoCard(
                    title = "Shizuku Active",
                    subtitle = "Showing all running processes",
                    icon = Icons.Rounded.CheckCircle,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            } else {
                PetalInfoCard(
                    title = "ActivityManager Mode",
                    subtitle = "Enable Shizuku for full process list",
                    icon = Icons.Rounded.Info,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            // RAM graph card
            PetalGroupContainerCard(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("RAM Usage", style = PetalText.cardTitle)
                        Text("${totalMb - availMb} / $totalMb MB",
                            style = PetalText.cardBody,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                    }
                    Spacer(Modifier.height(8.dp))
                    val usedFraction = if (totalMb > 0) (totalMb - availMb).toFloat() / totalMb else 0f
                    LinearProgressIndicator(
                        progress = { usedFraction },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                        color = when {
                            usedFraction > 0.85f -> statusColors.danger
                            usedFraction > 0.65f -> statusColors.warning
                            else -> primaryColor
                        },
                        trackColor = primaryColor.copy(alpha = 0.15f)
                    )
                    Spacer(Modifier.height(12.dp))
                    if (ramHistory.size > 1) {
                        Canvas(Modifier.fillMaxWidth().height(72.dp)) {
                            val w = size.width; val h = size.height
                            val pts = ramHistory.size
                            val stepX = w / (pts - 1).coerceAtLeast(1)
                            val fillPath = Path().apply {
                                moveTo(0f, h)
                                ramHistory.forEachIndexed { i, v -> lineTo(i * stepX, h - v * h) }
                                lineTo((pts - 1) * stepX, h); close()
                            }
                            drawPath(fillPath, primaryColor.copy(alpha = 0.15f))
                            val linePath = Path().apply {
                                ramHistory.forEachIndexed { i, v ->
                                    if (i == 0) moveTo(0f, h - v * h) else lineTo(i * stepX, h - v * h)
                                }
                            }
                            drawPath(linePath, primaryColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                            drawCircle(primaryColor, radius = 4.dp.toPx(),
                                center = Offset((ramHistory.size - 1) * stepX, h - ramHistory.last() * h))
                        }
                    }
                    Text("${processes.size} processes  •  auto-refreshes every ${intervalSec}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
                }
            }

            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { SpectraContainedLoadingIndicator() }
            } else {
                LazyColumn(
                    contentPadding = spectraNavBarContentPadding(top = 8.dp, bottom = 8.dp, includeHeader = false),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    items(processes.size, key = { idx -> val p = processes[idx]; "${p.packageName}_${p.pid}" }) { idx ->
                        val proc = processes[idx]
                        val pos = petalGroupPositionFor(idx, processes.size)
                        val (badgeBg, badgeFg) = petalBadgeVariantFor(idx).colors()
                        val maxMem = processes.firstOrNull()?.memoryMb ?: 1f
                        val fraction = proc.memoryMb / maxMem
                        val isKilling = killingPid == proc.pid

                        PetalGroupListRow(
                            position = pos,
                            onClick = { selectedProc = proc },
                            leading = {
                                PetalGroupIconBadge(
                                    icon = Icons.Rounded.Memory,
                                    container = badgeBg,
                                    tint = badgeFg,
                                )
                            },
                            content = {
                                Text(proc.name, style = PetalText.rowTitle, maxLines = 1)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(proc.packageName, style = PetalText.rowSubtitle, maxLines = 1)
                                    if (proc.pid > 0) {
                                        Text(
                                            "PID ${proc.pid}",
                                            style = PetalText.badge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth(0.75f).height(4.dp).clip(CircleShape),
                                    color = when {
                                        fraction > 0.7f -> statusColors.danger
                                        fraction > 0.4f -> statusColors.warning
                                        else -> primaryColor
                                    },
                                    trackColor = primaryColor.copy(alpha = 0.12f),
                                )
                            },
                            trailing = {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        "${"%.1f".format(proc.memoryMb)} MB",
                                        style = PetalText.value,
                                    )
                                    PetalTonalButton(
                                        onClick = {
                                            killingPid = proc.pid
                                            scope.launch {
                                                killProcess(proc)
                                                killingPid = -1
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        enabled = !isKilling,
                                    ) {
                                        if (isKilling) {
                                            PetalLoadingIndicator(Modifier.size(16.dp))
                                        } else {
                                            Text("Kill", style = PetalText.badge)
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showIntervalPicker) {
        PetalBottomSheet(
            onDismissRequest = { showIntervalPicker = false },
            title = "Refresh Interval",
        ) {
            PetalRowGroup {
                intervalOptions.forEach { (sec, label) ->
                    radio(
                        icon = Icons.Rounded.Timer,
                        title = label,
                        selected = intervalSec == sec,
                        onClick = {
                            intervalSec = sec
                            scope.launch { AppPreferences.set(AppPreferences.TASK_UPDATE_INTERVAL, sec) }
                            showIntervalPicker = false
                        },
                    )
                }
            }
        }
    }
}
