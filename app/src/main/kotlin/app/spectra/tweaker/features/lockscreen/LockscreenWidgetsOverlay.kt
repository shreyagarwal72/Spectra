// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.lockscreen

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.provider.MediaStore
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.features.controlcenter.CcActions
import app.spectra.tweaker.features.controlcenter.CcMediaTracker
import app.spectra.tweaker.features.controlcenter.CcTiles
import app.spectra.tweaker.features.pixelui.OverlayLifecycleOwner
import app.spectra.tweaker.features.pixelui.PixelQuickNoteOverlay
import app.spectra.tweaker.features.pixelui.PixelStandbyActivity
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LockscreenWidgetsConfig(
    val enabled: Boolean = false,
    val showBattery: Boolean = true,
    val showMedia: Boolean = true,
    val showAlarm: Boolean = true,
    val showNote: Boolean = true,
    val showQuickToggles: Boolean = true,
    val requireUnlockForSensitive: Boolean = false,
    val topOffsetDp: Int = 220,
    val alpha: Float = 0.88f,
)

object LockscreenWidgetsPrefs {
    private const val PREF = "lockscreen_widgets_prefs"

    fun load(context: Context): LockscreenWidgetsConfig {
        val p = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return LockscreenWidgetsConfig(
            enabled = p.getBoolean("enabled", false),
            showBattery = p.getBoolean("show_battery", true),
            showMedia = p.getBoolean("show_media", true),
            showAlarm = p.getBoolean("show_alarm", true),
            showNote = p.getBoolean("show_note", true),
            showQuickToggles = p.getBoolean("show_toggles", true),
            requireUnlockForSensitive = p.getBoolean("require_unlock", false),
            topOffsetDp = p.getInt("top_offset_dp", 220),
            alpha = p.getFloat("alpha", 0.88f),
        )
    }

    fun save(context: Context, cfg: LockscreenWidgetsConfig) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", cfg.enabled)
            .putBoolean("show_battery", cfg.showBattery)
            .putBoolean("show_media", cfg.showMedia)
            .putBoolean("show_alarm", cfg.showAlarm)
            .putBoolean("show_note", cfg.showNote)
            .putBoolean("show_toggles", cfg.showQuickToggles)
            .putBoolean("require_unlock", cfg.requireUnlockForSensitive)
            .putInt("top_offset_dp", cfg.topOffsetDp)
            .putFloat("alpha", cfg.alpha)
            .apply()
    }
}

/**
 * Pixel Lock Screen Widgets & Communal Hub overlay (TYPE_ACCESSIBILITY_OVERLAY when on lockscreen).
 */
object LockscreenWidgetsOverlay {
    private var rootView: FrameLayout? = null
    private var owner: OverlayLifecycleOwner? = null

    fun isEnabled(context: Context): Boolean = LockscreenWidgetsPrefs.load(context).enabled

    fun show(
        context: Context,
        windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    ) {
        val app = context.applicationContext
        val wm = app.getSystemService(WindowManager::class.java) ?: return
        dismiss(app)

        val cfg = LockscreenWidgetsPrefs.load(app)
        val lifecycleOwner = OverlayLifecycleOwner().also { it.start() }
        owner = lifecycleOwner

        val container = FrameLayout(app).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val compose = ComposeView(app).apply {
            setContent {
                SpectraExpressiveTheme(darkTheme = true) {
                    LockscreenWidgetsContent(cfg = cfg, previewMode = false)
                }
            }
        }
        container.addView(compose)

        val density = app.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (cfg.topOffsetDp * density).toInt()
        }

        runCatching {
            wm.addView(container, params)
            rootView = container
        }.onFailure {
            lifecycleOwner.stop()
            owner = null
        }
    }

    fun dismiss(context: Context) {
        val v = rootView ?: return
        rootView = null
        runCatching { context.getSystemService(WindowManager::class.java)?.removeView(v) }
        owner?.stop()
        owner = null
    }
}

@Composable
fun LockscreenWidgetsContent(
    cfg: LockscreenWidgetsConfig,
    previewMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    val mediaTracker = remember { CcMediaTracker(context) }
    DisposableEffect(mediaTracker) {
        mediaTracker.start()
        onDispose { mediaTracker.stop() }
    }
    val media = mediaTracker.media.value

    var torchOn by remember { mutableStateOf(false) }
    var dndOn by remember {
        mutableStateOf(
            runCatching {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
            }.getOrDefault(false),
        )
    }
    var hubOpen by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val cm = context.getSystemService(CameraManager::class.java)
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                torchOn = enabled
            }
        }
        runCatching { cm?.registerTorchCallback(cb, null) }
        onDispose { runCatching { cm?.unregisterTorchCallback(cb) } }
    }

    val batteryIntent = remember { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }
    val batteryLevel = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
    val batteryCharging = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1).let {
        it == BatteryManager.BATTERY_STATUS_CHARGING || it == BatteryManager.BATTERY_STATUS_FULL
    }
    val nextAlarm = remember {
        runCatching {
            context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.let {
                SimpleDateFormat("EEE h:mm a", Locale.getDefault()).format(Date(it.triggerTime))
            }
        }.getOrNull()
    }
    val noteText = remember {
        context.getSharedPreferences("pixel_quick_note", Context.MODE_PRIVATE).getString("note_text", "") ?: ""
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Glanceable Pixel Lockscreen Widget Carousel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (cfg.showBattery) {
                LockWidgetCard(alpha = cfg.alpha) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(scheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (batteryCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                contentDescription = null,
                                tint = scheme.onPrimaryContainer,
                            )
                        }
                        Column {
                            Text("$batteryLevel%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (batteryCharging) "Charging" else "Battery",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (cfg.showMedia && (media != null || previewMode)) {
                LockWidgetCard(alpha = cfg.alpha, modifier = Modifier.widthIn(min = 210.dp, max = 260.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val art = media?.art
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(scheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (art != null) {
                                Image(remember(art) { art.asImageBitmap() }, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Icon(Icons.Rounded.MusicNote, null, tint = scheme.onSecondaryContainer)
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                media?.title ?: "Now Playing",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (media?.playing == true) {
                                    MiniEqualizerBars(scheme.primary)
                                }
                                Text(
                                    media?.artist?.ifBlank { "Tap play" } ?: "Pixel Media",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                val ctrl = media?.controller?.transportControls
                                if (media?.playing == true) ctrl?.pause() else ctrl?.play()
                            },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(if (media?.playing == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                        }
                        IconButton(
                            onClick = { media?.controller?.transportControls?.skipToNext() },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.SkipNext, null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (cfg.showAlarm) {
                LockWidgetCard(alpha = cfg.alpha) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(scheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Alarm, null, tint = scheme.onTertiaryContainer)
                        }
                        Column {
                            Text("Alarm", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            Text(
                                nextAlarm ?: "None set",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (cfg.showNote) {
                LockWidgetCard(
                    alpha = cfg.alpha,
                    modifier = Modifier.widthIn(max = 200.dp).clickable { PixelQuickNoteOverlay.show(context) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(scheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.EditNote, null, tint = scheme.onSecondaryContainer)
                        }
                        Column {
                            Text("Quick Note", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            Text(
                                noteText.ifBlank { "Tap to jot…" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 2. Quick-Toggle Lockscreen Pills + Pixel Hub Drawer Toggle
        if (cfg.showQuickToggles) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LockQuickPill(
                    icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    active = torchOn,
                    alpha = cfg.alpha,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        torchOn = !torchOn
                        scope.launch { CcActions.setToggle(context, CcTiles.FLASHLIGHT, torchOn) }
                    },
                )
                LockQuickPill(
                    icon = Icons.Rounded.DoNotDisturbOn,
                    active = dndOn,
                    alpha = cfg.alpha,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val locked = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
                        if (cfg.requireUnlockForSensitive && locked) return@LockQuickPill
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        dndOn = !dndOn
                        scope.launch { CcActions.setToggle(context, CcTiles.DND, dndOn) }
                    },
                )
                LockQuickPill(
                    icon = Icons.Rounded.CameraAlt,
                    active = false,
                    alpha = cfg.alpha,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val locked = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
                        if (cfg.requireUnlockForSensitive && locked) return@LockQuickPill
                        runCatching {
                            context.startActivity(
                                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
                LockQuickPill(
                    icon = Icons.Rounded.Widgets,
                    active = hubOpen,
                    alpha = cfg.alpha,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        hubOpen = !hubOpen
                    },
                )
            }
        }

        // 3. Pixel Hub / Communal Expandable Drawer
        AnimatedVisibility(
            visible = hubOpen,
            enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = scheme.surfaceContainerHigh.copy(alpha = cfg.alpha),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HubShortcutButton(Icons.Rounded.Bedtime, "StandBy", Modifier.weight(1f)) {
                        context.startActivity(Intent(context, PixelStandbyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    HubShortcutButton(Icons.Rounded.EditNote, "Note", Modifier.weight(1f)) {
                        PixelQuickNoteOverlay.show(context)
                    }
                    HubShortcutButton(Icons.Rounded.GridView, "Controls", Modifier.weight(1f)) {
                        SpectraAccessibilityService.instance?.openControlCenter()
                    }
                }
            }
        }
    }
}

@Composable
private fun LockWidgetCard(
    alpha: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha),
        modifier = modifier,
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            content()
        }
    }
}

@Composable
private fun LockQuickPill(
    icon: ImageVector,
    active: Boolean,
    alpha: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val corner by animateDpAsState(
        targetValue = if (active) 18.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "lock_pill_corner",
    )
    val bg by animateColorAsState(
        targetValue = if (active) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = alpha),
        label = "lock_pill_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) scheme.onPrimary else scheme.onSurface,
        label = "lock_pill_fg",
    )
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun HubShortcutButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSecondaryContainer)
    }
}

@Composable
private fun MiniEqualizerBars(color: androidx.compose.ui.graphics.Color) {
    val transition = rememberInfiniteTransition(label = "lock_eq")
    val p1 by transition.animateFloat(0.3f, 1f, infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse), label = "b1")
    val p2 by transition.animateFloat(1f, 0.35f, infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse), label = "b2")
    val p3 by transition.animateFloat(0.4f, 0.95f, infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse), label = "b3")
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(10.dp),
    ) {
        listOf(p1, p2, p3).forEach { h ->
            Box(
                Modifier
                    .width(2.dp)
                    .height((10f * h).dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
