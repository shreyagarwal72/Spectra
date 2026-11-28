// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.os.Build
import android.view.Display
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import com.coolappstore.spectra.features.benchmark.BenchmarkEngine
import com.coolappstore.spectra.features.benchmark.BenchmarkResult
import com.coolappstore.spectra.ui.m3e.ExpressiveButtonGroup
import com.coolappstore.spectra.ui.m3e.ExpressiveSegmentItem
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalGroupPosition
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.launch

@Composable
fun BenchmarkScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf("bench") }
    var isRunning by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("Tap Run to benchmark CPU, RAM & Storage") }
    var result by remember { mutableStateOf<BenchmarkResult?>(null) }

    // Display tester state
    var pixelTestIndex by remember { mutableIntStateOf(-1) }
    val pixelTestColors = listOf(Color.Red, Color.Green, Color.Blue, Color.White, Color.Black, Color.Gray)

    // Touch tester state
    val activeTouches = remember { mutableStateListOf<Offset>() }
    var maxFingers by remember { mutableIntStateOf(0) }
    var touchHz by remember { mutableIntStateOf(0) }
    var lastEventNs by remember { mutableStateOf(0L) }

    if (pixelTestIndex in pixelTestColors.indices) {
        Dialog(
            onDismissRequest = { pixelTestIndex = -1 },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val bg = pixelTestColors[pixelTestIndex]
            val fg = if (bg == Color.Black || bg == Color.Blue) Color.White else Color.Black
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg)
                    .clickable {
                        if (pixelTestIndex + 1 < pixelTestColors.size) pixelTestIndex++
                        else pixelTestIndex = -1
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(
                    "Tap to cycle color (${pixelTestIndex + 1}/${pixelTestColors.size}) · Back to exit",
                    color = fg.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(bottom = 48.dp),
                )
            }
        }
    }

    SpectraScaffold(
        title = "Hardware Benchmark",
        subtitle = "Clean-room CPU, RAM, Storage & Display suite",
        pageKey = "benchmark",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "tabs") {
                ExpressiveButtonGroup(
                    items = listOf(
                        ExpressiveSegmentItem("bench", "Benchmark"),
                        ExpressiveSegmentItem("display", "Display"),
                        ExpressiveSegmentItem("touch", "Touch"),
                    ),
                    selectedId = activeTab,
                    onItemSelected = { activeTab = it },
                )
            }

            when (activeTab) {
                "bench" -> {
                    item(key = "hero") {
                        PetalStatusHeroCard(
                            title = result?.let { "Score: ${it.totalScore}" } ?: "Ready to Benchmark",
                            subtitle = statusText,
                            statusText = if (isRunning) "${(progress * 100).toInt()}%" else if (result != null) "Complete" else "Idle",
                            icon = Icons.Rounded.Speed,
                            statusActive = result != null || isRunning,
                        )
                    }

                    if (isRunning) {
                        item(key = "progress") {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    item(key = "run_btn") {
                        PetalButton(
                            onClick = {
                                if (isRunning) return@PetalButton
                                isRunning = true
                                progress = 0f
                                scope.launch {
                                    result = BenchmarkEngine.runAll(context) { p, msg ->
                                        progress = p
                                        statusText = msg
                                    }
                                    isRunning = false
                                }
                            },
                            enabled = !isRunning,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isRunning) "Running…" else "Run Full Benchmark", style = PetalText.button)
                        }
                    }

                    result?.let { r ->
                        item(key = "results") {
                            PetalSettingsSection(title = "Benchmark Results") {
                                PetalRowGroup {
                                    stat(icon = Icons.Rounded.Speed, label = "CPU Single-Core", value = "${r.cpuSingleScore} pts")
                                    stat(icon = Icons.Rounded.Memory, label = "CPU Multi-Core", value = "${r.cpuMultiScore} pts")
                                    stat(icon = Icons.Rounded.Memory, label = "RAM Bandwidth", value = "${"%.2f".format(r.ramBandwidthGbSec)} GB/s")
                                    stat(icon = Icons.Rounded.Storage, label = "Storage Seq Read", value = "${"%.1f".format(r.storageSeqReadMbSec)} MB/s")
                                    stat(icon = Icons.Rounded.Storage, label = "Storage Seq Write", value = "${"%.1f".format(r.storageSeqWriteMbSec)} MB/s")
                                    stat(icon = Icons.Rounded.Storage, label = "Storage 4KB Random", value = "${r.storageRandomIops} IOPS")
                                    stat(icon = Icons.Rounded.Thermostat, label = "Thermal Delta", value = "${if (r.thermalDeltaC >= 0) "+" else ""}${"%.1f".format(r.thermalDeltaC)} °C")
                                }
                            }
                        }
                    }
                }

                "display" -> {
                    val dm = context.resources.displayMetrics
                    @Suppress("DEPRECATION")
                    val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) context.display else null
                    val hz = display?.refreshRate ?: 60f
                    val hdrCaps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        display?.hdrCapabilities?.supportedHdrTypes?.size ?: 0
                    } else 0

                    item(key = "display_specs") {
                        PetalSettingsSection(title = "Display Diagnostics") {
                            PetalRowGroup {
                                stat(icon = Icons.Rounded.AspectRatio, label = "Resolution", value = "${dm.widthPixels} × ${dm.heightPixels} px")
                                stat(icon = Icons.Rounded.AspectRatio, label = "Density", value = "${dm.densityDpi} dpi")
                                stat(icon = Icons.Rounded.Speed, label = "Refresh Rate", value = "${"%.1f".format(hz)} Hz")
                                stat(icon = Icons.Rounded.ColorLens, label = "HDR Profiles", value = if (hdrCaps > 0) "$hdrCaps supported" else "Standard SDR")
                                action(
                                    icon = Icons.Rounded.ColorLens,
                                    title = "Dead-Pixel & Color Uniformity Test",
                                    subtitle = "Fullscreen RGB / White / Black / Gray cycle",
                                    actionLabel = "Start",
                                    onClick = { pixelTestIndex = 0 },
                                )
                            }
                        }
                    }
                }

                "touch" -> {
                    item(key = "touch_stats") {
                        PetalSettingsSection(title = "Multi-Touch & Sampling Rate") {
                            PetalRowGroup {
                                stat(icon = Icons.Rounded.TouchApp, label = "Active Fingers", value = "${activeTouches.size} (Max $maxFingers)")
                                stat(icon = Icons.Rounded.Speed, label = "Estimated Touch Rate", value = if (touchHz > 0) "$touchHz Hz" else "Touch pad below")
                            }
                        }
                    }

                    item(key = "touch_pad") {
                        val primary = MaterialTheme.colorScheme.primary
                        val onSurface = MaterialTheme.colorScheme.onSurfaceVariant
                        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val now = System.nanoTime()
                                                if (lastEventNs > 0L) {
                                                    val dt = now - lastEventNs
                                                    if (dt in 1_000_000L..200_000_000L) {
                                                        touchHz = (1_000_000_000L / dt).toInt().coerceIn(30, 1000)
                                                    }
                                                }
                                                lastEventNs = now
                                                val downPositions = event.changes.filter { it.pressed }.map { it.position }
                                                activeTouches.clear()
                                                activeTouches.addAll(downPositions)
                                                if (downPositions.size > maxFingers) maxFingers = downPositions.size
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(Modifier.fillMaxSize()) {
                                    activeTouches.forEach { pos ->
                                        drawCircle(color = primary.copy(alpha = 0.25f), radius = 64f, center = pos)
                                        drawCircle(color = primary, radius = 22f, center = pos)
                                    }
                                }
                                if (activeTouches.isEmpty()) {
                                    Text(
                                        "Touch & drag with multiple fingers",
                                        style = PetalText.rowSubtitle,
                                        color = onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "100% Clean-Room & Open Source",
                    subtitle = "Uses pure Kotlin CPU/RAM/Storage microbenchmarks and standard Android display/touch APIs with zero proprietary third-party code.",
                    isError = false,
                )
            }
        }
    }
}
