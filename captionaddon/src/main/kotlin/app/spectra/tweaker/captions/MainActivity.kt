// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.captions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            val scheme = if (dark) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
            MaterialTheme(colorScheme = scheme) {
                CaptionAddonSetupScreen()
            }
        }
    }
}

@Composable
private fun CaptionAddonSetupScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val running by LiveCaptionService.isRunning.collectAsState()
    val prefs = remember { context.getSharedPreferences("caption_prefs", Context.MODE_PRIVATE) }

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasAudio by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var hasNotifications by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var modelReady by remember { mutableStateOf(CaptionModelStore.isReady(context)) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var textSizeIdx by remember { mutableIntStateOf(prefs.getInt("text_size", 1)) }

    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasAudio = granted
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifications = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = Settings.canDrawOverlays(context)
                hasAudio = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                hasNotifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                modelReady = CaptionModelStore.isReady(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val scheme = MaterialTheme.colorScheme

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = scheme.surfaceContainerLowest,
        topBar = {
            LargeTopAppBar(
                title = { Text("Spectra Captions", fontWeight = FontWeight.SemiBold) },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = scheme.surfaceContainerLowest,
                    scrolledContainerColor = scheme.surfaceContainer,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "hero") {
                val ready = modelReady && hasOverlay && hasAudio
                PetalStatusHeroCard(
                    title = "Live Caption",
                    subtitle = "100% on-device offline speech recognition",
                    statusText = if (running) "Active" else if (ready) "Ready" else "Setup",
                    icon = Icons.Rounded.ClosedCaption,
                    statusActive = running,
                    actionLabel = if (ready) (if (running) "Stop Captions" else "Start Captions") else null,
                    onActionClick = { LiveCaptionService.toggle(context) },
                )
            }

            item(key = "sec_perms") {
                PetalSectionLabel("Permissions")
            }

            item(key = "perm_overlay") {
                PetalGroupRow(
                    icon = Icons.Rounded.Layers,
                    title = "Display Over Other Apps",
                    subtitle = if (hasOverlay) "Granted" else "Required to show the floating caption box",
                    position = PetalGroupPosition.TOP,
                    iconContainer = if (hasOverlay) scheme.primaryContainer else scheme.errorContainer,
                    iconTint = if (hasOverlay) scheme.onPrimaryContainer else scheme.onErrorContainer,
                    trailing = {
                        if (hasOverlay) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = scheme.primary)
                        } else {
                            PetalTonalButton(onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }) { Text("Grant") }
                        }
                    },
                )
            }

            item(key = "perm_audio") {
                PetalGroupRow(
                    icon = Icons.Rounded.Mic,
                    title = "Microphone Access",
                    subtitle = if (hasAudio) "Granted" else "Required by Android for AudioPlaybackCapture",
                    position = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) PetalGroupPosition.MIDDLE else PetalGroupPosition.BOTTOM,
                    iconContainer = if (hasAudio) scheme.primaryContainer else scheme.errorContainer,
                    iconTint = if (hasAudio) scheme.onPrimaryContainer else scheme.onErrorContainer,
                    trailing = {
                        if (hasAudio) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = scheme.primary)
                        } else {
                            PetalTonalButton(onClick = { audioLauncher.launch(Manifest.permission.RECORD_AUDIO) }) {
                                Text("Grant")
                            }
                        }
                    },
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item(key = "perm_notif") {
                    PetalGroupRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = if (hasNotifications) "Granted" else "Shows active captioning controls",
                        position = PetalGroupPosition.BOTTOM,
                        iconContainer = if (hasNotifications) scheme.primaryContainer else scheme.errorContainer,
                        iconTint = if (hasNotifications) scheme.onPrimaryContainer else scheme.onErrorContainer,
                        trailing = {
                            if (hasNotifications) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = scheme.primary)
                            } else {
                                PetalTonalButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                    Text("Grant")
                                }
                            }
                        },
                    )
                }
            }

            item(key = "sec_appearance") {
                PetalSectionLabel("Caption Text Size")
            }

            item(key = "text_size") {
                PetalGroupContainerCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PetalGroupIconBadge(icon = Icons.Rounded.TextFields)
                        Spacer(Modifier.width(12.dp))
                        Text("Overlay Font Size", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                    ExpressiveSegmentedRow(
                        items = listOf("Small", "Medium", "Large"),
                        selectedIndex = textSizeIdx,
                        onSelect = { index ->
                            textSizeIdx = index
                            prefs.edit().putInt("text_size", index).apply()
                        },
                    )
                }
            }

            item(key = "sec_model") {
                PetalSectionLabel("Speech Model")
            }

            item(key = "model") {
                val current = progress
                PetalGroupContainerCard(modifier = Modifier.padding(bottom = 24.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PetalGroupIconBadge(
                            icon = if (modelReady) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                            containerColor = if (modelReady) scheme.primaryContainer else scheme.secondaryContainer,
                            contentColor = if (modelReady) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
                        )
                        Spacer(Modifier.width(12.dp))
                        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                            Text("English Speech Model (Vosk)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    current != null -> "Downloading ${(current * 100).toInt()}%…"
                                    error != null -> "Download failed: $error"
                                    modelReady -> "Installed (~40 MB). Works completely offline."
                                    else -> "About 40 MB one-time download from alphacephei.com."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (error != null) scheme.error else scheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (current != null) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(progress = { current }, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(12.dp))
                    if (modelReady && !running && current == null) {
                        PetalTonalButton(onClick = {
                            CaptionModelStore.delete(context)
                            modelReady = false
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Delete Model")
                        }
                    } else if (!modelReady && current == null) {
                        PetalButton(onClick = {
                            error = null
                            progress = 0f
                            scope.launch {
                                try {
                                    CaptionModelStore.download(context.applicationContext) { progress = it }
                                    modelReady = true
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    error = e.message ?: "Unknown error"
                                } finally {
                                    progress = null
                                }
                            }
                        }) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Download Model")
                        }
                    }
                }
            }
        }
    }
}
