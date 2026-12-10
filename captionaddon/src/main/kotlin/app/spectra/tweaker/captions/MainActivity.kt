// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.captions

import android.Manifest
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlignHorizontalCenter
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatLineSpacing
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignCenter
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.WidthNormal
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.spectra.tweaker.captions.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.captions.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.captions.m3e.PetalBadgeVariant
import app.spectra.tweaker.captions.m3e.PetalGroupActionRow
import app.spectra.tweaker.captions.m3e.PetalGroupContainerCard
import app.spectra.tweaker.captions.m3e.PetalGroupPosition
import app.spectra.tweaker.captions.m3e.PetalGroupProgressRow
import app.spectra.tweaker.captions.m3e.PetalGroupSliderRow
import app.spectra.tweaker.captions.m3e.PetalGroupToggleRow
import app.spectra.tweaker.captions.m3e.PetalInfoCard
import app.spectra.tweaker.captions.m3e.PetalSectionLabel
import app.spectra.tweaker.captions.m3e.PetalStatusHeroCard
import app.spectra.tweaker.captions.m3e.PetalText
import app.spectra.tweaker.captions.m3e.SpectraExpressiveTheme
import app.spectra.tweaker.captions.m3e.SpectraScaffold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpectraExpressiveTheme {
                CaptionAddonSetupScreen()
            }
        }
    }
}

private fun pos(index: Int, count: Int): PetalGroupPosition = when {
    count <= 1 -> PetalGroupPosition.SINGLE
    index == 0 -> PetalGroupPosition.TOP
    index == count - 1 -> PetalGroupPosition.BOTTOM
    else -> PetalGroupPosition.MIDDLE
}

@Composable
private fun CaptionAddonSetupScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val running by LiveCaptionService.isRunning.collectAsState()
    val prefs = remember { CaptionPrefs.prefs(context) }

    fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasAudio by remember { mutableStateOf(granted(Manifest.permission.RECORD_AUDIO)) }
    var hasNotifications by remember { mutableStateOf(!needsNotif || granted(Manifest.permission.POST_NOTIFICATIONS)) }
    var modelReady by remember { mutableStateOf(CaptionModelStore.isReady(context)) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    // Overlay settings (read back from prefs so drags done on the live overlay show up here too).
    var anchor by remember { mutableStateOf(CaptionPrefs.anchor(prefs)) }
    var offsetY by remember { mutableIntStateOf(CaptionPrefs.offsetY(prefs)) }
    var textSp by remember { mutableFloatStateOf(CaptionPrefs.textSp(prefs)) }
    var widthPct by remember { mutableIntStateOf(CaptionPrefs.widthPct(prefs)) }
    var opacity by remember { mutableFloatStateOf(CaptionPrefs.opacity(prefs)) }
    var maxLines by remember { mutableIntStateOf(CaptionPrefs.maxLines(prefs)) }
    var locked by remember { mutableStateOf(CaptionPrefs.locked(prefs)) }
    var showClose by remember { mutableStateOf(CaptionPrefs.showClose(prefs)) }
    var snap by remember { mutableStateOf(CaptionPrefs.snap(prefs)) }

    fun reloadPrefs() {
        anchor = CaptionPrefs.anchor(prefs)
        offsetY = CaptionPrefs.offsetY(prefs)
        textSp = CaptionPrefs.textSp(prefs)
        widthPct = CaptionPrefs.widthPct(prefs)
        opacity = CaptionPrefs.opacity(prefs)
        maxLines = CaptionPrefs.maxLines(prefs)
        locked = CaptionPrefs.locked(prefs)
        showClose = CaptionPrefs.showClose(prefs)
        snap = CaptionPrefs.snap(prefs)
    }

    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasAudio = it }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasNotifications = it }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = Settings.canDrawOverlays(context)
                hasAudio = granted(Manifest.permission.RECORD_AUDIO)
                hasNotifications = !needsNotif || granted(Manifest.permission.POST_NOTIFICATIONS)
                modelReady = CaptionModelStore.isReady(context)
                reloadPrefs()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SpectraScaffold(
        title = "Spectra Captions",
        subtitle = "Offline live captions",
        pageKey = "captions_home",
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "hero") {
                val ready = modelReady && hasOverlay && hasAudio
                PetalStatusHeroCard(
                    title = "Live Caption",
                    subtitle = "100% on-device speech recognition for media and games",
                    statusText = if (running) "Active" else if (ready) "Ready" else "Setup",
                    icon = Icons.Rounded.ClosedCaption,
                    statusActive = running,
                    actionLabel = if (ready) (if (running) "Stop captions" else "Start captions") else null,
                    onActionClick = { LiveCaptionService.toggle(context) },
                )
            }

            item(key = "live_preview") {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Caption Box Preview", style = PetalText.rowTitle)
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth(widthPct / 100f)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Color(20, 20, 24).copy(alpha = opacity))
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Live captions appear here as media plays on your device.",
                                    color = Color.White,
                                    fontSize = textSp.sp,
                                    lineHeight = (textSp * 1.3f).sp,
                                    maxLines = maxLines,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (showClose) {
                                    Text("✕", color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp)
                                }
                            }
                        }
                    }
                }
            }

            // ---------- Permissions ----------
            item(key = "perms") {
                val count = if (needsNotif) 3 else 2
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PetalSectionLabel("Permissions")
                    Spacer(Modifier.height(4.dp))
                    PetalGroupActionRow(
                        icon = Icons.Rounded.Layers,
                        title = "Display over other apps",
                        subtitle = if (hasOverlay) "Granted" else "Needed to show the floating caption box",
                        actionLabel = if (hasOverlay) null else "Grant",
                        variant = if (hasOverlay) PetalBadgeVariant.PRIMARY else PetalBadgeVariant.ERROR,
                        position = pos(0, count),
                        onClick = {
                            if (!hasOverlay) {
                                context.startActivity(
                                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                    )
                    PetalGroupActionRow(
                        icon = Icons.Rounded.Mic,
                        title = "Microphone access",
                        subtitle = if (hasAudio) "Granted" else "Android requires it to capture phone audio",
                        actionLabel = if (hasAudio) null else "Grant",
                        variant = if (hasAudio) PetalBadgeVariant.PRIMARY else PetalBadgeVariant.ERROR,
                        position = pos(1, count),
                        onClick = { if (!hasAudio) audioLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    )
                    if (needsNotif) {
                        PetalGroupActionRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications",
                            subtitle = if (hasNotifications) "Granted" else "Shows the stop control while captioning",
                            actionLabel = if (hasNotifications) null else "Grant",
                            variant = if (hasNotifications) PetalBadgeVariant.PRIMARY else PetalBadgeVariant.ERROR,
                            position = pos(2, count),
                            onClick = { if (!hasNotifications) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        )
                    }
                }
            }

            // ---------- Position remapping ----------
            item(key = "position") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PetalSectionLabel("Caption position")
                    Spacer(Modifier.height(4.dp))
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Text("Place on screen", style = PetalText.rowTitle)
                        Text(
                            if (anchor == CaptionAnchor.CUSTOM) "Custom spot (set by dragging). Pick a preset to reset it."
                            else "Or drag the caption box anywhere while it is showing.",
                            style = PetalText.rowSubtitle,
                        )
                        Spacer(Modifier.height(12.dp))
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem(CaptionAnchor.TOP.name, "Top", Icons.Rounded.VerticalAlignTop),
                                ExpressiveSegmentItem(CaptionAnchor.CENTER.name, "Middle", Icons.Rounded.VerticalAlignCenter),
                                ExpressiveSegmentItem(CaptionAnchor.BOTTOM.name, "Bottom", Icons.Rounded.VerticalAlignBottom),
                            ),
                            selectedId = anchor.name,
                            onItemSelected = { id ->
                                val a = CaptionAnchor.valueOf(id)
                                CaptionPrefs.applyPreset(prefs, a)
                                anchor = a
                                offsetY = CaptionPrefs.offsetY(prefs)
                            },
                        )
                    }
                    if (anchor == CaptionAnchor.TOP || anchor == CaptionAnchor.BOTTOM) {
                        PetalGroupSliderRow(
                            icon = Icons.Rounded.Height,
                            title = "Distance from edge",
                            valueLabel = "$offsetY dp",
                            value = offsetY.toFloat(),
                            valueRange = 0f..400f,
                            onValueChange = { offsetY = it.roundToInt() },
                            onValueChangeFinished = { prefs.edit().putInt(CaptionPrefs.KEY_OFFSET_Y, offsetY).apply() },
                            position = PetalGroupPosition.MIDDLE,
                        )
                    } else if (anchor == CaptionAnchor.CENTER) {
                        PetalGroupSliderRow(
                            icon = Icons.Rounded.Height,
                            title = "Shift up / down",
                            valueLabel = "$offsetY dp",
                            value = offsetY.toFloat(),
                            valueRange = -300f..300f,
                            onValueChange = { offsetY = it.roundToInt() },
                            onValueChangeFinished = { prefs.edit().putInt(CaptionPrefs.KEY_OFFSET_Y, offsetY).apply() },
                            position = PetalGroupPosition.MIDDLE,
                        )
                    }
                    PetalGroupToggleRow(
                        icon = Icons.Rounded.Lock,
                        title = "Lock position",
                        subtitle = "Stop the box from moving when touched",
                        checked = locked,
                        onCheckedChange = { locked = it; prefs.edit().putBoolean(CaptionPrefs.KEY_LOCKED, it).apply() },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupToggleRow(
                        icon = Icons.Rounded.AlignHorizontalCenter,
                        title = "Snap to centre",
                        subtitle = "Pull the box to the middle when dropped near it",
                        checked = snap,
                        onCheckedChange = { snap = it; prefs.edit().putBoolean(CaptionPrefs.KEY_SNAP, it).apply() },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupActionRow(
                        icon = Icons.Rounded.OpenWith,
                        title = "Reset position",
                        subtitle = "Back to the bottom of the screen",
                        actionLabel = "Reset",
                        position = PetalGroupPosition.BOTTOM,
                        onClick = {
                            CaptionPrefs.applyPreset(prefs, CaptionAnchor.BOTTOM)
                            anchor = CaptionAnchor.BOTTOM
                            offsetY = CaptionPrefs.offsetY(prefs)
                        },
                    )
                }
            }

            // ---------- Appearance ----------
            item(key = "look") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PetalSectionLabel("Appearance")
                    Spacer(Modifier.height(4.dp))
                    PetalGroupSliderRow(
                        icon = Icons.Rounded.TextFields,
                        title = "Text size",
                        valueLabel = "${textSp.roundToInt()} sp",
                        value = textSp,
                        valueRange = 12f..32f,
                        steps = 19,
                        onValueChange = { textSp = it },
                        onValueChangeFinished = { prefs.edit().putFloat(CaptionPrefs.KEY_TEXT_SP, textSp).apply() },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupSliderRow(
                        icon = Icons.Rounded.WidthNormal,
                        title = "Box width",
                        valueLabel = "$widthPct%",
                        value = widthPct.toFloat(),
                        valueRange = 40f..100f,
                        onValueChange = { widthPct = it.roundToInt() },
                        onValueChangeFinished = { prefs.edit().putInt(CaptionPrefs.KEY_WIDTH, widthPct).apply() },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupSliderRow(
                        icon = Icons.Rounded.Opacity,
                        title = "Background opacity",
                        valueLabel = "${(opacity * 100).roundToInt()}%",
                        value = opacity,
                        valueRange = 0.2f..1f,
                        onValueChange = { opacity = it },
                        onValueChangeFinished = { prefs.edit().putFloat(CaptionPrefs.KEY_OPACITY, opacity).apply() },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupSliderRow(
                        icon = Icons.Rounded.FormatLineSpacing,
                        title = "Lines shown",
                        valueLabel = "$maxLines",
                        value = maxLines.toFloat(),
                        valueRange = 1f..6f,
                        steps = 4,
                        onValueChange = { maxLines = it.roundToInt() },
                        onValueChangeFinished = { prefs.edit().putInt(CaptionPrefs.KEY_MAX_LINES, maxLines).apply() },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupToggleRow(
                        icon = Icons.Rounded.Close,
                        title = "Close button",
                        subtitle = "Show ✕ on the caption box",
                        checked = showClose,
                        onCheckedChange = { showClose = it; prefs.edit().putBoolean(CaptionPrefs.KEY_SHOW_CLOSE, it).apply() },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupActionRow(
                        icon = Icons.Rounded.RestartAlt,
                        title = "Reset all caption settings",
                        actionLabel = "Reset",
                        danger = true,
                        position = PetalGroupPosition.BOTTOM,
                        onClick = {
                            CaptionPrefs.resetLayout(prefs)
                            reloadPrefs()
                        },
                    )
                }
            }

            // ---------- Speech model ----------
            item(key = "model") {
                val current = progress
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                    PetalSectionLabel("Speech model")
                    Spacer(Modifier.height(4.dp))
                    when {
                        current != null -> PetalGroupProgressRow(
                            icon = Icons.Rounded.Download,
                            title = "English speech model (Vosk)",
                            subtitle = "Downloading…",
                            progress = current,
                            valueLabel = "${(current * 100).toInt()}%",
                        )
                        modelReady -> PetalGroupActionRow(
                            icon = Icons.Rounded.Delete,
                            title = "English speech model (Vosk)",
                            subtitle = "Installed (~40 MB). Works fully offline.",
                            actionLabel = if (running) null else "Delete",
                            danger = true,
                            enabled = !running,
                            onClick = {
                                CaptionModelStore.delete(context)
                                modelReady = false
                            },
                        )
                        else -> PetalGroupActionRow(
                            icon = Icons.Rounded.Download,
                            title = "English speech model (Vosk)",
                            subtitle = "About 40 MB, one-time download from alphacephei.com",
                            actionLabel = "Download",
                            onClick = {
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
                            },
                        )
                    }
                    error?.let {
                        PetalInfoCard(
                            icon = Icons.Rounded.Download,
                            title = "Download failed",
                            subtitle = it,
                            isError = true,
                        )
                    }
                }
            }
        }
    }
}
