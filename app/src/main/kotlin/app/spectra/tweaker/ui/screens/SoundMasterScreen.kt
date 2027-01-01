// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import app.spectra.tweaker.features.soundmaster.AudioOutputConfig
import app.spectra.tweaker.features.soundmaster.AudioOutputKey
import app.spectra.tweaker.features.soundmaster.AudioOutputMap
import app.spectra.tweaker.features.soundmaster.SoundMasterService
import app.spectra.tweaker.features.volume.M3EStreamRow
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSlider
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor

@Composable
fun SoundMasterScreen(navController: NavController) {
    val context = LocalContext.current
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    var hasMicPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var serviceRunning by remember { mutableStateOf(SoundMasterService.running) }
    var configs by remember { mutableStateOf(SoundMasterService.activeConfigs.toList()) }
    var showAddSheet by remember { mutableStateOf(false) }
    var eqTarget by remember { mutableStateOf<AudioOutputKey?>(null) }
    var appFilter by remember { mutableStateOf("") }
    var selectedPkgForAdd by remember { mutableStateOf<String?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasMicPerm = granted }

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            SoundMasterService.projectionData = result.data
            context.startForegroundService(Intent(context, SoundMasterService::class.java))
            serviceRunning = true
            SpectraSounds.toastText(context, "SoundMaster started", Toast.LENGTH_SHORT).show()
        }
    }

    val installedApps = remember {
        val pm = context.packageManager
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
        list.filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { it.packageName to it.loadLabel(pm).toString() }
            .sortedBy { it.second.lowercase() }
    }
    val outputs = remember(serviceRunning) { SoundMasterService.getAvailableOutputs(context) }

    if (showAddSheet) {
        PetalBottomSheet(
            onDismissRequest = {
                showAddSheet = false
                selectedPkgForAdd = null
            },
            title = if (selectedPkgForAdd == null) "Select App" else "Select Output Device",
        ) {
            if (selectedPkgForAdd == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PetalGroupTextFieldRow(
                        icon = SpectraIcons.Search,
                        label = "Search apps",
                        value = appFilter,
                        onValueChange = { appFilter = it },
                    )
                    installedApps
                        .filter {
                            appFilter.isBlank() ||
                                it.second.contains(appFilter, ignoreCase = true) ||
                                it.first.contains(appFilter, ignoreCase = true)
                        }
                        .take(30)
                        .forEach { (pkg, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedPkgForAdd = pkg }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(label, style = PetalText.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                }
            } else {
                val pkg = selectedPkgForAdd!!
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    outputs.forEach { device ->
                        val label = device?.let {
                            "${it.productName} (${AudioOutputMap.getName(it.type)})"
                        } ?: "System Default Output"
                        PetalTonalButton(
                            onClick = {
                                val outId = device?.id ?: -1
                                SoundMasterService.onDynamicAttach(
                                    AudioOutputConfig(pkg, outId, 100f),
                                    device
                                )
                                configs = SoundMasterService.activeConfigs.toList()
                                selectedPkgForAdd = null
                                showAddSheet = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(SpectraIcons.GraphicEq, null)
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            }
        }
    }

    eqTarget?.let { key ->
        var bal by remember(key) { mutableFloatStateOf(SoundMasterService.getBalanceOf(key)) }
        var low by remember(key) { mutableFloatStateOf(SoundMasterService.getBandValueOf(key, 0)) }
        var mid by remember(key) { mutableFloatStateOf(SoundMasterService.getBandValueOf(key, 1)) }
        var high by remember(key) { mutableFloatStateOf(SoundMasterService.getBandValueOf(key, 2)) }

        PetalBottomSheet(
            onDismissRequest = { eqTarget = null },
            title = "Balance & 3-Band EQ",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("L / R Balance: ${bal.toInt()}", style = PetalText.rowTitle)
                PetalSlider(
                    value = bal,
                    onValueChange = {
                        bal = it
                        SoundMasterService.setBalanceOf(key, it)
                    },
                    valueRange = -100f..100f,
                )
                Text("Low (0–250 Hz): ${low.toInt()}%", style = PetalText.rowTitle)
                PetalSlider(
                    value = low,
                    onValueChange = {
                        low = it
                        SoundMasterService.setBandValueOf(key, 0, it)
                    },
                    valueRange = 0f..100f,
                )
                Text("Mid (250–2k Hz): ${mid.toInt()}%", style = PetalText.rowTitle)
                PetalSlider(
                    value = mid,
                    onValueChange = {
                        mid = it
                        SoundMasterService.setBandValueOf(key, 1, it)
                    },
                    valueRange = 0f..100f,
                )
                Text("High (2k–20k Hz): ${high.toInt()}%", style = PetalText.rowTitle)
                PetalSlider(
                    value = high,
                    onValueChange = {
                        high = it
                        SoundMasterService.setBandValueOf(key, 2, it)
                    },
                    valueRange = 0f..100f,
                )
            }
        }
    }

    SpectraScaffold(
        title = "SoundMaster",
        subtitle = "Per-app volume, multi-output & EQ",
        pageKey = "soundmaster",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = if (serviceRunning) "Capturing ${configs.size} Streams" else "SoundMaster Ready",
                    subtitle = "Independent per-app volume (up to 200%), multi-output routing, balance & EQ",
                    statusText = if (serviceRunning) "Running" else if (shizukuReady) "Ready" else "Shizuku Needed",
                    icon = SpectraIcons.Equalizer,
                    statusActive = serviceRunning,
                )
            }

            if (!shizukuReady) {
                item(key = "shizuku_warn") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission to mute native app audio during capture.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            if (!hasMicPerm) {
                item(key = "mic_warn") {
                    PetalInfoCard(
                        icon = SpectraIcons.Mic,
                        title = "Audio Capture Permission",
                        subtitle = "Android requires RECORD_AUDIO permission for AudioPlaybackCapture.",
                        isError = true,
                        actionLabel = "Allow",
                        onAction = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    )
                }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Engine Controls") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (!serviceRunning) {
                                PetalButton(
                                    enabled = shizukuReady && hasMicPerm,
                                    onClick = {
                                        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        projectionLauncher.launch(mpm.createScreenCaptureIntent())
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(SpectraIcons.PlayArrow, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Start Audio Capture")
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PetalButton(
                                        onClick = { showAddSheet = true },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(SpectraIcons.Add, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Add App Output")
                                    }
                                    PetalTonalButton(
                                        onClick = {
                                            context.stopService(Intent(context, SoundMasterService::class.java))
                                            serviceRunning = false
                                            configs = emptyList()
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(SpectraIcons.Stop, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Stop Engine")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(configs, key = { _, it -> "${it.pkg}:${it.outputId}" }) { index, cfg ->
                val key = AudioOutputKey(cfg.pkg, cfg.outputId)
                var volume by remember(key) { mutableFloatStateOf(SoundMasterService.getVolumeOf(key)) }
                val deviceName = outputs.find { (it?.id ?: -1) == cfg.outputId }?.let {
                    "${it.productName} (${AudioOutputMap.getName(it.type)})"
                } ?: "Default Output"

                PetalGroupContainerCard(position = petalGroupPositionFor(index, configs.size)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cfg.pkg, style = PetalText.rowTitle.copy(fontFamily = FontFamily.Monospace), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$deviceName • ${volume.toInt()}%", style = PetalText.rowSubtitle)
                            }
                            Row {
                                IconButton(onClick = { eqTarget = key }) {
                                    Icon(SpectraIcons.Tune, trText("EQ & Balance"))
                                }
                                IconButton(onClick = {
                                    SoundMasterService.onDynamicDetach(key)
                                    configs = SoundMasterService.activeConfigs.toList()
                                }) {
                                    Icon(SpectraIcons.Delete, trText("Remove"))
                                }
                            }
                        }
                        M3EStreamRow(
                            label = "App Volume (${volume.toInt()}%)",
                            icon = SpectraIcons.Equalizer,
                            fraction = (volume / 200f).coerceIn(0f, 1f),
                            hapticsEnabled = true,
                            onChange = { f ->
                                val v = (f * 200f).coerceIn(0f, 200f)
                                volume = v
                                SoundMasterService.setVolumeOf(key, v)
                            },
                            onChangeFinished = {},
                        )
                    }
                }
            }
        }
    }
}
