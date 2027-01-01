// SPDX-License-Identifier: GPL-3.0-or-later
// Lock screen widget frame & side drawer overlay adapted from
// zacharee/LockscreenWidgets (MIT License, https://github.com/zacharee/LockscreenWidgets).
package app.spectra.tweaker.features.lockscreen
import androidx.compose.material3.Text as RawText
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Build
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.features.controlcenter.CcActions
import app.spectra.tweaker.features.controlcenter.CcMediaTracker
import app.spectra.tweaker.features.controlcenter.CcTiles
import app.spectra.tweaker.features.pixelui.OverlayLifecycleOwner
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object LockscreenWidgetsOverlay {
    private var rootView: FrameLayout? = null
    private var owner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    fun isEnabled(context: Context): Boolean = LockscreenWidgetsPrefs.load(context).enabled
    fun isShowing(): Boolean = rootView != null

    fun show(
        context: Context,
        windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    ) {
        val wmContext = if (windowType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) context else context.applicationContext
        val app = context.applicationContext
        val wm = wmContext.getSystemService(WindowManager::class.java) ?: return
        dismiss(wmContext)

        val cfg = LockscreenWidgetsPrefs.load(app)
        LockscreenAppWidgetHost.startListening(app)
        val lifecycleOwner = OverlayLifecycleOwner().also { it.start() }
        owner = lifecycleOwner

        val density = app.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                (if (cfg.blurBackground && Build.VERSION.SDK_INT >= 31) WindowManager.LayoutParams.FLAG_BLUR_BEHIND else 0),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = (cfg.posX * density).toInt()
            y = (cfg.topOffsetDp * density).toInt()
            if (cfg.blurBackground && Build.VERSION.SDK_INT >= 31) {
                blurBehindRadius = (cfg.blurAmountDp * density).toInt().coerceIn(0, 120)
            }
        }
        layoutParams = params

        val container = FrameLayout(app).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val compose = ComposeView(app).apply {
            setContent {
                SpectraExpressiveTheme(darkTheme = true) {
                    var liveCfg by remember { mutableStateOf(cfg) }
                    LockscreenWidgetsContent(
                        cfg = liveCfg,
                        previewMode = false,
                        onUpdateConfig = { next ->
                            liveCfg = next
                            LockscreenWidgetsPrefs.save(app, next)
                            LockscreenWidgetsOverlay.layoutParams?.let { lp ->
                                lp.x = (next.posX * density).toInt()
                                lp.y = (next.topOffsetDp * density).toInt()
                                runCatching { wm.updateViewLayout(container, lp) }
                            }
                        },
                    )
                }
            }
        }
        container.addView(compose)

        runCatching {
            wm.addView(container, params)
            rootView = container
        }.onFailure {
            lifecycleOwner.stop()
            owner = null
            layoutParams = null
        }
    }

    fun dismiss(context: Context) {
        val v = rootView ?: return
        rootView = null
        layoutParams = null
        runCatching { context.getSystemService(WindowManager::class.java)?.removeView(v) }
        owner?.stop()
        owner = null
    }
}

/**
 * Side Widget Drawer + Edge Handle Overlay (from zacharee/LockscreenWidgets).
 */
object LockscreenDrawerOverlay {
    private var handleView: FrameLayout? = null
    private var handleOwner: OverlayLifecycleOwner? = null
    private var drawerView: FrameLayout? = null
    private var drawerOwner: OverlayLifecycleOwner? = null

    fun isDrawerOpen(): Boolean = drawerView != null

    fun syncHandle(
        context: Context,
        windowType: Int = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
    ) {
        val cfg = LockscreenWidgetsPrefs.load(context)
        if (!cfg.drawerEnabled) {
            dismissHandle(context)
            return
        }
        showHandle(context, windowType)
    }

    fun showHandle(
        context: Context,
        windowType: Int = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
    ) {
        val app = context.applicationContext
        val wm = app.getSystemService(WindowManager::class.java) ?: return
        dismissHandle(app)

        val cfg = LockscreenWidgetsPrefs.load(app)
        val lifecycleOwner = OverlayLifecycleOwner().also { it.start() }
        handleOwner = lifecycleOwner

        val density = app.resources.displayMetrics.density
        val screenH = app.resources.displayMetrics.heightPixels
        val isLeft = cfg.drawerHandleSide == "left"
        val params = WindowManager.LayoutParams(
            ((cfg.drawerHandleWidthDp + 16) * density).toInt(),
            (cfg.drawerHandleHeightDp * density).toInt(),
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or (if (isLeft) Gravity.START else Gravity.END)
            y = ((screenH * cfg.drawerHandleYPercent) - (cfg.drawerHandleHeightDp * density / 2f)).toInt().coerceAtLeast(0)
        }

        val container = FrameLayout(app).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val compose = ComposeView(app).apply {
            setContent {
                SpectraExpressiveTheme(darkTheme = true) {
                    val scheme = MaterialTheme.colorScheme
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { openDrawer(app, windowType) }
                            }
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    if ((isLeft && dragAmount > 8f) || (!isLeft && dragAmount < -8f)) {
                                        openDrawer(app, windowType)
                                    }
                                }
                            },
                        contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .width(cfg.drawerHandleWidthDp.dp)
                                .height(cfg.drawerHandleHeightDp.dp)
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHighest.copy(alpha = 0.85f))
                                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.4f), CircleShape),
                        )
                    }
                }
            }
        }
        container.addView(compose)

        runCatching {
            wm.addView(container, params)
            handleView = container
        }.onFailure {
            lifecycleOwner.stop()
            handleOwner = null
        }
    }

    fun dismissHandle(context: Context) {
        val v = handleView ?: return
        handleView = null
        runCatching { context.getSystemService(WindowManager::class.java)?.removeView(v) }
        handleOwner?.stop()
        handleOwner = null
    }

    fun openDrawer(
        context: Context,
        windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    ) {
        val app = context.applicationContext
        val wm = app.getSystemService(WindowManager::class.java) ?: return
        closeDrawer(app)

        val cfg = LockscreenWidgetsPrefs.load(app)
        LockscreenAppWidgetHost.startListening(app)
        val lifecycleOwner = OverlayLifecycleOwner().also { it.start() }
        drawerOwner = lifecycleOwner

        val density = app.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                (if (cfg.drawerBlurBackground && Build.VERSION.SDK_INT >= 31) WindowManager.LayoutParams.FLAG_BLUR_BEHIND else 0),
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (cfg.drawerBlurBackground && Build.VERSION.SDK_INT >= 31) {
                blurBehindRadius = (24 * density).toInt()
            }
        }

        val container = FrameLayout(app).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        }
        val compose = ComposeView(app).apply {
            setContent {
                SpectraExpressiveTheme(darkTheme = true) {
                    LockscreenDrawerContent(
                        cfg = cfg,
                        onClose = { closeDrawer(app) },
                    )
                }
            }
        }
        container.addView(compose)

        runCatching {
            wm.addView(container, params)
            drawerView = container
        }.onFailure {
            lifecycleOwner.stop()
            drawerOwner = null
        }
    }

    fun closeDrawer(context: Context) {
        val v = drawerView ?: return
        drawerView = null
        runCatching { context.getSystemService(WindowManager::class.java)?.removeView(v) }
        drawerOwner?.stop()
        drawerOwner = null
    }
}

@Composable
private fun LockscreenDrawerContent(
    cfg: LockscreenWidgetsConfig,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isLeft = cfg.drawerHandleSide == "left"
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .pointerInput(cfg.drawerCloseOnEmptyTap) {
                detectTapGestures { if (cfg.drawerCloseOnEmptyTap) onClose() }
            },
        contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)) {
                if (isLeft) -it else it
            } + fadeIn(),
            exit = slideOutHorizontally { if (isLeft) -it else it } + fadeOut(),
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = if (isLeft) 0.dp else cfg.drawerCornerRadiusDp.dp,
                    bottomStart = if (isLeft) 0.dp else cfg.drawerCornerRadiusDp.dp,
                    topEnd = if (isLeft) cfg.drawerCornerRadiusDp.dp else 0.dp,
                    bottomEnd = if (isLeft) cfg.drawerCornerRadiusDp.dp else 0.dp,
                ),
                color = scheme.surfaceContainerHigh.copy(alpha = 0.94f),
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(min = 280.dp, max = 360.dp)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Widget Drawer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                            Icon(SpectraIcons.Close, contentDescription = trText("Close drawer"))
                        }
                    }

                    if (cfg.drawerItems.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "No drawer widgets added yet.\nAdd widgets in Lock Screen Widgets settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cfg.drawerCols.coerceIn(1, 4)),
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = cfg.drawerItems,
                                key = { it.id },
                                span = { GridItemSpan(it.colSpan.coerceIn(1, cfg.drawerCols)) },
                            ) { item ->
                                HostedWidgetTile(
                                    item = item,
                                    cornerRadiusDp = cfg.widgetCornerRadiusDp,
                                    heightDp = (100 * item.rowSpan).coerceIn(88, 280),
                                    alpha = 1f,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LockscreenWidgetsContent(
    cfg: LockscreenWidgetsConfig,
    previewMode: Boolean,
    modifier: Modifier = Modifier,
    onUpdateConfig: ((LockscreenWidgetsConfig) -> Unit)? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var editMode by remember { mutableStateOf(false) }
    var touchArmed by remember { mutableStateOf(false) }
    LaunchedEffect(touchArmed) {
        if (touchArmed) {
            delay(4000L)
            touchArmed = false
        }
    }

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

    val hasGlanceables = cfg.showBattery || (cfg.showMedia && (media != null || previewMode)) || cfg.showAlarm || cfg.showNote || cfg.showQuickToggles
    val itemsPerPage = (cfg.frameCols * cfg.frameRows).coerceAtLeast(1)
    val widgetPages = remember(cfg.frameItems, itemsPerPage) {
        if (cfg.frameItems.isEmpty()) emptyList() else cfg.frameItems.chunked(itemsPerPage)
    }
    val totalPages = (if (hasGlanceables) 1 else 0) + widgetPages.size
    val initialPage = if (cfg.rememberPosition) cfg.currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0)) else 0
    val pager = rememberPagerState(initialPage = initialPage) { totalPages.coerceAtLeast(1) }

    LaunchedEffect(pager.currentPage) {
        if (!previewMode && cfg.rememberPosition && onUpdateConfig != null && pager.currentPage != cfg.currentPage) {
            onUpdateConfig(cfg.copy(currentPage = pager.currentPage))
        }
    }

    val frameBg = if (cfg.maskedMode) {
        Color.Black.copy(alpha = cfg.maskedDimAmount)
    } else {
        scheme.surfaceContainer.copy(alpha = (cfg.alpha * 0.65f).coerceIn(0.15f, 0.95f))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = if (previewMode) 520.dp else cfg.frameWidthDp.dp)
            .padding(horizontal = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(cfg.cornerRadiusDp.dp))
                .background(frameBg)
                .then(
                    if (editMode) {
                        Modifier.border(2.dp, scheme.primary, RoundedCornerShape(cfg.cornerRadiusDp.dp))
                    } else {
                        Modifier
                    },
                )
                .pointerInput(cfg.lockWidgetFrame, previewMode) {
                    if (!previewMode && !cfg.lockWidgetFrame && onUpdateConfig != null) {
                        detectTapGestures(
                            onLongPress = {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                editMode = !editMode
                            },
                        )
                    }
                }
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (editMode && !previewMode && onUpdateConfig != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.primaryContainer.copy(alpha = 0.9f))
                        .pointerInput(cfg) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val density = context.resources.displayMetrics.density
                                val dxDp = (drag.x / density).roundToInt()
                                val dyDp = (drag.y / density).roundToInt()
                                onUpdateConfig(
                                    cfg.copy(
                                        posX = (cfg.posX + dxDp).coerceIn(-180, 180),
                                        topOffsetDp = (cfg.topOffsetDp + dyDp).coerceIn(24, 600),
                                    ),
                                )
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Drag to move · ${cfg.frameWidthDp}dp",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onPrimaryContainer,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onUpdateConfig(cfg.copy(frameWidthDp = (cfg.frameWidthDp - 20).coerceAtLeast(220))) },
                            modifier = Modifier.size(28.dp),
                        ) { Icon(SpectraIcons.Remove, trText("Narrower"), tint = scheme.onPrimaryContainer, modifier = Modifier.size(16.dp)) }
                        IconButton(
                            onClick = { onUpdateConfig(cfg.copy(frameWidthDp = (cfg.frameWidthDp + 20).coerceAtMost(440))) },
                            modifier = Modifier.size(28.dp),
                        ) { Icon(SpectraIcons.Add, trText("Wider"), tint = scheme.onPrimaryContainer, modifier = Modifier.size(16.dp)) }
                        IconButton(
                            onClick = { onUpdateConfig(cfg.copy(lockWidgetFrame = true)); editMode = false },
                            modifier = Modifier.size(28.dp),
                        ) { Icon(SpectraIcons.Lock, trText("Lock frame"), tint = scheme.onPrimaryContainer, modifier = Modifier.size(16.dp)) }
                        IconButton(
                            onClick = { editMode = false },
                            modifier = Modifier.size(28.dp),
                        ) { Icon(SpectraIcons.Check, trText("Done"), tint = scheme.onPrimaryContainer, modifier = Modifier.size(16.dp)) }
                    }
                }
            }

            HorizontalPager(
                state = pager,
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth(),
            ) { page ->
                val isGlancePage = hasGlanceables && page == 0
                if (isGlancePage) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // 1. Glanceable Pixel Lockscreen Widget Carousel
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (cfg.showBattery) {
                                LockWidgetCard(alpha = cfg.alpha, cornerDp = cfg.widgetCornerRadiusDp) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            Modifier.size(40.dp).clip(CircleShape).background(scheme.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                if (batteryCharging) SpectraIcons.BatteryChargingFull else SpectraIcons.BatteryStd,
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
                                LockWidgetCard(
                                    alpha = cfg.alpha,
                                    cornerDp = cfg.widgetCornerRadiusDp,
                                    modifier = Modifier.widthIn(min = 210.dp, max = 260.dp),
                                ) {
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
                                                Icon(SpectraIcons.MusicNote, null, tint = scheme.onSecondaryContainer)
                                            }
                                        }
                                        Column(Modifier.weight(1f)) {
                                            RawText(
                                                media?.title ?: trText("Now Playing"),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                if (media?.playing == true) MiniEqualizerBars(scheme.primary)
                                                RawText(
                                                    media?.artist?.ifBlank { trText("Tap play") } ?: trText("Pixel Media"),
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
                                            Icon(if (media?.playing == true) SpectraIcons.Pause else SpectraIcons.PlayArrow, null)
                                        }
                                        IconButton(
                                            onClick = { media?.controller?.transportControls?.skipToNext() },
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Icon(SpectraIcons.SkipNext, null, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            if (cfg.showAlarm) {
                                LockWidgetCard(alpha = cfg.alpha, cornerDp = cfg.widgetCornerRadiusDp) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            Modifier.size(40.dp).clip(CircleShape).background(scheme.tertiaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(SpectraIcons.Alarm, null, tint = scheme.onTertiaryContainer)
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
                                    cornerDp = cfg.widgetCornerRadiusDp,
                                    modifier = Modifier.widthIn(max = 200.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            Modifier.size(40.dp).clip(CircleShape).background(scheme.secondaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(SpectraIcons.EditNote, null, tint = scheme.onSecondaryContainer)
                                        }
                                        Column {
                                            Text("Quick Note", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                                            RawText(
                                                noteText.ifBlank { trText("Tap to jot…") },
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
                                    icon = if (torchOn) SpectraIcons.FlashlightOn else SpectraIcons.FlashlightOff,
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
                                    icon = SpectraIcons.DoNotDisturbOn,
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
                                    icon = SpectraIcons.CameraAlt,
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
                                    icon = SpectraIcons.Widgets,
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
                                shape = RoundedCornerShape(cfg.widgetCornerRadiusDp.dp),
                                color = scheme.surfaceContainerHigh.copy(alpha = cfg.alpha),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    HubShortcutButton(SpectraIcons.GridView, "Controls", Modifier.weight(1f)) {
                                        SpectraAccessibilityService.instance?.openControlCenter()
                                    }
                                    if (cfg.drawerEnabled) {
                                        HubShortcutButton(SpectraIcons.Widgets, "Drawer", Modifier.weight(1f)) {
                                            LockscreenDrawerOverlay.openDrawer(context)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val widgetPageIdx = if (hasGlanceables) page - 1 else page
                    val pageItems = widgetPages.getOrNull(widgetPageIdx).orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pageItems.chunked(cfg.frameCols.coerceIn(1, 4)).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowItems.forEach { item ->
                                    Box(Modifier.weight(item.colSpan.toFloat().coerceAtLeast(1f))) {
                                        HostedWidgetTile(
                                            item = item,
                                            cornerRadiusDp = cfg.widgetCornerRadiusDp,
                                            heightDp = (104 * item.rowSpan).coerceIn(92, 260),
                                            alpha = cfg.alpha,
                                            previewMode = previewMode,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Page indicator
            val showDots = when (cfg.pageIndicatorBehavior) {
                PageIndicatorMode.ALWAYS -> true
                PageIndicatorMode.HIDDEN -> false
                else -> totalPages > 1
            }
            if (showDots) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(totalPages.coerceAtLeast(1)) { i ->
                        val active = i == pager.currentPage
                        Box(
                            Modifier
                                .height(6.dp)
                                .width(if (active) 18.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.4f)),
                        )
                    }
                }
            }
        }

        // Touch Protection Shield (prevents accidental pocket taps on lock screen)
        if (cfg.touchProtection && !previewMode && !touchArmed && !editMode) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(cfg.cornerRadiusDp.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { touchArmed = true },
                            onTap = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                touchArmed = true
                            },
                        )
                    },
                contentAlignment = Alignment.TopEnd,
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHighest.copy(alpha = 0.78f),
                    modifier = Modifier.padding(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(SpectraIcons.TouchApp, null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                        Text("Tap to interact", style = MaterialTheme.typography.labelSmall, color = scheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun HostedWidgetTile(
    item: LockscreenWidgetItem,
    cornerRadiusDp: Int,
    heightDp: Int,
    alpha: Float,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = scheme.surfaceContainerHigh.copy(alpha = alpha),
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp),
    ) {
        when (item.kind) {
            WidgetItemKind.APP_WIDGET -> {
                if (previewMode) {
                    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(SpectraIcons.Widgets, null, tint = scheme.primary)
                            Text(item.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    val hostView = remember(item.appWidgetId, heightDp) {
                        LockscreenAppWidgetHost.getOrCreateView(
                            context = context,
                            appWidgetId = item.appWidgetId,
                            providerFlat = item.provider,
                            widthDp = 180 * item.colSpan,
                            heightDp = heightDp,
                        )
                    }
                    if (hostView != null) {
                        AndroidView(
                            factory = { hostView },
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(cornerRadiusDp.dp)),
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Widget unavailable", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
            WidgetItemKind.SHORTCUT -> {
                val iconBmp = remember(item.packageName) {
                    runCatching {
                        context.packageManager.getApplicationIcon(item.packageName).toBitmap(96, 96).asImageBitmap()
                    }.getOrNull()
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            val launch = context.packageManager.getLaunchIntentForPackage(item.packageName)
                                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            if (launch != null) runCatching { context.startActivity(launch) }
                        }
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (iconBmp != null) {
                        Image(iconBmp, null, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                    } else {
                        Icon(SpectraIcons.Apps, null, tint = scheme.primary, modifier = Modifier.size(32.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(item.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            WidgetItemKind.SPECTRA_CARD -> {
                Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                    Text(item.label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun LockWidgetCard(
    alpha: Float,
    cornerDp: Int = 24,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(cornerDp.dp),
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
private fun MiniEqualizerBars(color: Color) {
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
