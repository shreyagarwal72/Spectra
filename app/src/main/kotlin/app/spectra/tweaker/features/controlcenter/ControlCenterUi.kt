// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter
import androidx.compose.material3.Text as RawText
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.core.graphics.drawable.toBitmap
import app.spectra.tweaker.features.taskmanager.ActiveAppInfo
import app.spectra.tweaker.features.volume.PixelMediaOutputSheet
import app.spectra.tweaker.ui.m3e.PetalSlider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

// ---- root ----------------------------------------------------------------------------------

@Composable
internal fun ControlCenterRoot(controller: ControlCenterController) {
    val cfg = controller.config.value ?: return
    val traced = remember(controller) { booleanArrayOf(false) }
    val doTrace = !traced[0]
    if (doTrace) {
        traced[0] = true
        android.os.Trace.beginSection("CcFirstComposition")
    }
    val dark = when (cfg.theme) {
        CcPrefs.THEME_DARK -> true
        CcPrefs.THEME_LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    SpectraExpressiveTheme(
        darkTheme = dark,
        dynamicColor = cfg.dynamicColor,
        customPrimaryHex = if (cfg.dynamicColor) "" else cfg.customHex,
    ) {
        CcSurface(controller, cfg, dark)
    }
    if (doTrace) android.os.Trace.endSection()
}

private fun statusBarHeightDp(context: Context): Dp {
    val res = context.resources
    val id = res.getIdentifier("status_bar_height", "dimen", "android")
    val density = res.displayMetrics.density
    val px = if (id > 0) res.getDimensionPixelSize(id) else (24 * density).toInt()
    return (px / density).dp
}

@Composable
private fun CcSurface(controller: ControlCenterController, cfg: CcConfig, dark: Boolean) {
    val context = LocalContext.current
    val localConfig = LocalConfiguration.current
    val isLandscape = localConfig.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE ||
        localConfig.screenWidthDp >= 600
    val screenHeight = localConfig.screenHeightDp.dp
    val statusBar = remember(localConfig) { statusBarHeightDp(context) }
    val scroll = rememberScrollState()
    val snapshot = controller.state.snapshot.value
    val media = controller.mediaTracker.media.value
    val open = controller.openState.value
    val editing = controller.editing.value
    val uiScope = rememberCoroutineScope()
    var showOutputSheet by remember { mutableStateOf(false) }
    var brightnessMirrorActive by remember { mutableStateOf(false) }
    val mirrorAlpha by animateFloatAsState(
        targetValue = if (brightnessMirrorActive) 0.08f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "ccBrightnessMirror",
    )

    // The window's blur grows with the pull.
    LaunchedEffect(controller) {
        snapshotFlow { controller.progress.floatValue }.collect { controller.applyBlur(it) }
    }

    // Match Pixel NotificationPanelViewController.resetViews(): reset scroll and transient sheets
    // on close so every reopen starts at the top.
    LaunchedEffect(open) {
        if (!open) {
            scroll.scrollTo(0)
            showOutputSheet = false
            brightnessMirrorActive = false
        }
    }
    LaunchedEffect(controller.panel.intValue) {
        scroll.scrollTo(0)
    }

    val scrimBase = if (dark) Color.Black else Color.White
    val dim = if (controller.hasBlur) cfg.dim else maxOf(cfg.dim, 0.6f)

    Box(Modifier.fillMaxSize()) {
        // Fallback when the window cannot blur: a blurred screenshot fading in with the pull.
        val shot = controller.backdrop.value
        if (shot != null) {
            val image = remember(shot) { shot.asImageBitmap() }
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .graphicsLayer {
                        alpha = (controller.progress.floatValue / DIM_RAMP_END).coerceIn(0f, 1f)
                        scaleX = 1.1f
                        scaleY = 1.1f
                    }
                    .blur((cfg.blurDp / 3f).dp, BlurredEdgeTreatment.Rectangle),
            )
        }

        // Dim, and tap anywhere outside the panel to close.
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    // Dim and scrim are done after the first ~30% of the pull, like the Pixel shade.
                    val ramp = (controller.progress.floatValue / DIM_RAMP_END).coerceIn(0f, 1f)
                    val a = (dim * ramp).coerceIn(0f, 0.92f)
                    drawRect(scrimBase.copy(alpha = a))
                }
                .pointerInput(open) {
                    if (open) detectTapGestures { controller.requestClose() }
                }
        )

        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = if (isLandscape) 960.dp else 600.dp)
                .ccSwipeToClose(!editing, scroll, controller),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { controller.onPanelMeasured(it.height) }
                    .graphicsLayer {
                        val p = controller.progress.floatValue
                        // Slides only: the bottom edge follows the finger 1:1, nothing is stretched or faded.
                        translationY = -(1f - p) * size.height
                    }
                    .heightIn(max = screenHeight)
                    .verticalScroll(scroll)
                    .padding(
                        start = if (isLandscape) 24.dp else 16.dp,
                        end = if (isLandscape) 24.dp else 16.dp,
                        top = statusBar + 8.dp,
                        bottom = 12.dp,
                    )
                    .animateContentSize(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedVisibility(
                    visible = !editing && !isLandscape,
                    enter = fadeIn(tween(200, delayMillis = 40)) + expandVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
                    exit = fadeOut(tween(140)) + shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)),
                ) {
                    Box(Modifier.ccContentFade(controller, 0.05f, 0.5f, 8.dp).graphicsLayer { alpha = mirrorAlpha }) {
                        CcHeader(snapshot, controller)
                    }
                }
                AnimatedContent(
                    targetState = controller.panel.intValue,
                    transitionSpec = {
                        val toControls = targetState == ControlCenterController.PANEL_CONTROLS
                        val enter = fadeIn(tween(240, delayMillis = 40, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) +
                            scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)) +
                            slideInHorizontally(tween(260, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) {
                                if (toControls) it / 8 else -it / 8
                            }
                        val exit = fadeOut(tween(150, easing = CubicBezierEasing(0.4f, 0f, 1f, 1f))) +
                            scaleOut(targetScale = 0.96f, animationSpec = tween(150)) +
                            slideOutHorizontally(tween(160)) {
                                if (toControls) -it / 10 else it / 10
                            }
                        enter.togetherWith(exit)
                    },
                    label = "ccPanelMorph",
                ) { activePanel ->
                    val isFullCombined = cfg.zoneSide == CcPrefs.ZONE_FULL
                    if (isLandscape && !editing) {
                        // Pixel Split Shade: left column for header/sliders/tiles/footer, right column for media/notifications.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(Modifier.ccContentFade(controller, 0.05f, 0.5f, 8.dp).graphicsLayer { alpha = mirrorAlpha }) {
                                    CcHeader(snapshot, controller)
                                }
                                if (activePanel == ControlCenterController.PANEL_NOTIFICATIONS && !isFullCombined) {
                                    CcQsPeek(
                                        controller, cfg, snapshot,
                                        modifier = Modifier.ccPullToExpand(controller) {
                                            uiScope.launch {
                                                val target = if (controller.qsExpansion.floatValue > 0.28f) 1f else 0f
                                                animate(
                                                    initialValue = controller.qsExpansion.floatValue,
                                                    targetValue = target,
                                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                                ) { v, _ -> controller.qsExpansion.floatValue = v }
                                                controller.qsExpansion.floatValue = target
                                                if (target >= 1f) controller.panel.intValue = ControlCenterController.PANEL_CONTROLS
                                            }
                                        },
                                    )
                                } else {
                                    Box(Modifier.ccContentFade(controller, 0.1f, 0.55f, 12.dp)) {
                                        CcSliders(
                                            controller = controller,
                                            cfg = cfg,
                                            snapshot = snapshot,
                                            mirrorAlpha = mirrorAlpha,
                                            onBrightnessDragging = { brightnessMirrorActive = it },
                                        )
                                    }
                                    if (isFullCombined) {
                                        Box(Modifier.ccContentFade(controller, 0.15f, 0.65f, 18.dp).graphicsLayer { alpha = mirrorAlpha }) {
                                            CcTileGrid(
                                                controller = controller,
                                                cfg = cfg,
                                                layout = cfg.layout,
                                                isLandscape = true,
                                                onEdit = { controller.editing.value = true },
                                            )
                                        }
                                    } else if (cfg.showMedia && media != null) {
                                        Box(Modifier.ccContentFade(controller, 0.25f, 0.7f, 24.dp).graphicsLayer { alpha = mirrorAlpha }) {
                                            CcMediaCard(
                                                media,
                                                cfg.style,
                                                onOpenApp = { controller.openMediaApp(media.packageName) },
                                                onOutput = { showOutputSheet = true },
                                            )
                                        }
                                    }
                                }
                                Box(Modifier.ccContentFade(controller, 0.3f, 0.75f, 28.dp).graphicsLayer { alpha = mirrorAlpha }) {
                                    CcFooter(controller)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isFullCombined || activePanel == ControlCenterController.PANEL_NOTIFICATIONS) {
                                    if (isFullCombined && cfg.showMedia && media != null) {
                                        Box(Modifier.ccContentFade(controller, 0.25f, 0.7f, 24.dp).graphicsLayer { alpha = mirrorAlpha }) {
                                            CcMediaCard(
                                                media,
                                                cfg.style,
                                                onOpenApp = { controller.openMediaApp(media.packageName) },
                                                onOutput = { showOutputSheet = true },
                                            )
                                        }
                                    }
                                    CcNotificationPanel(controller, cfg)
                                } else {
                                    Box(Modifier.ccContentFade(controller, 0.15f, 0.65f, 18.dp).graphicsLayer { alpha = mirrorAlpha }) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            CcTileGrid(
                                                controller = controller,
                                                cfg = cfg,
                                                layout = cfg.layout,
                                                isLandscape = true,
                                                onEdit = { controller.editing.value = true },
                                            )
                                            if (cfg.style == CC_STYLE_15) CcEditRow(controller, cfg)
                                        }
                                    }
                                }
                            }
                        }
                    } else if (activePanel == ControlCenterController.PANEL_NOTIFICATIONS) {
                        // One shade: a compact quick settings strip on top. Pulling it down morphs the
                        // shade into the full quick settings (the "second pull").
                        val expansion = controller.qsExpansion.floatValue
                        Column(
                            modifier = Modifier.ccPullToExpand(controller, canStart = { scroll.value <= 4 }) {
                                uiScope.launch {
                                    val target = if (controller.qsExpansion.floatValue > 0.28f) 1f else 0f
                                    animate(
                                        initialValue = controller.qsExpansion.floatValue,
                                        targetValue = target,
                                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                    ) { v, _ -> controller.qsExpansion.floatValue = v }
                                    controller.qsExpansion.floatValue = target
                                    if (target >= 1f) controller.panel.intValue = ControlCenterController.PANEL_CONTROLS
                                }
                            },
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CcQsPeek(controller, cfg, snapshot)
                            Column(
                                Modifier.graphicsLayer { alpha = 1f - expansion; translationY = expansion * 48.dp.toPx() },
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (isFullCombined) {
                                    CcSliders(
                                        controller = controller,
                                        cfg = cfg,
                                        snapshot = snapshot,
                                        mirrorAlpha = mirrorAlpha,
                                        forceHideVolume = true,
                                        onBrightnessDragging = { brightnessMirrorActive = it },
                                    )
                                    if (cfg.showMedia && media != null) {
                                        Box(Modifier.graphicsLayer { alpha = mirrorAlpha }) {
                                            CcMediaCard(
                                                media,
                                                cfg.style,
                                                onOpenApp = { controller.openMediaApp(media.packageName) },
                                                onOutput = { showOutputSheet = true },
                                            )
                                        }
                                    }
                                }
                                Box(Modifier.graphicsLayer { alpha = mirrorAlpha }) {
                                    CcNotificationPanel(controller, cfg)
                                }
                                Box(Modifier.graphicsLayer { alpha = mirrorAlpha }) {
                                    CcFooter(controller)
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AnimatedVisibility(
                                visible = !editing,
                                enter = fadeIn(tween(220, delayMillis = 30)) + expandVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
                                exit = fadeOut(tween(140)) + shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)),
                            ) {
                                Box(Modifier.ccContentFade(controller, 0.1f, 0.55f, 12.dp)) {
                                    CcSliders(
                                        controller = controller,
                                        cfg = cfg,
                                        snapshot = snapshot,
                                        mirrorAlpha = mirrorAlpha,
                                        onBrightnessDragging = { brightnessMirrorActive = it },
                                    )
                                }
                            }

                            AnimatedContent(
                                targetState = editing,
                                transitionSpec = {
                                    val enter = fadeIn(tween(240, delayMillis = 50, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) +
                                        scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) +
                                        slideInVertically(tween(260, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) { it / 16 }
                                    val exit = fadeOut(tween(150)) +
                                        scaleOut(targetScale = 0.96f, animationSpec = tween(150))
                                    enter.togetherWith(exit)
                                },
                                label = "ccEditModeMorph",
                            ) { isEditing ->
                                if (isEditing) {
                                    CcEditor(controller, cfg, cfg.layout) { controller.editing.value = false }
                                } else {
                                    Box(Modifier.ccContentFade(controller, 0.15f, 0.65f, 18.dp).graphicsLayer { alpha = mirrorAlpha }) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            CcTileGrid(controller, cfg, cfg.layout, onEdit = { controller.editing.value = true })
                                            if (cfg.style == CC_STYLE_15) CcEditRow(controller, cfg)
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = !editing && cfg.showMedia && media != null,
                                enter = fadeIn(tween(220, delayMillis = 40)) + expandVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
                                exit = fadeOut(tween(140)) + shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)),
                            ) {
                                if (media != null) {
                                    Box(Modifier.ccContentFade(controller, 0.25f, 0.7f, 24.dp).graphicsLayer { alpha = mirrorAlpha }) {
                                        CcMediaCard(
                                            media,
                                            cfg.style,
                                            onOpenApp = { controller.openMediaApp(media.packageName) },
                                            onOutput = { showOutputSheet = true },
                                        )
                                    }
                                }
                            }
                            AnimatedVisibility(
                                visible = !editing,
                                enter = fadeIn(tween(220, delayMillis = 50)) + expandVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
                                exit = fadeOut(tween(140)) + shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)),
                            ) {
                                Box(Modifier.ccContentFade(controller, 0.3f, 0.75f, 28.dp).graphicsLayer { alpha = mirrorAlpha }) {
                                    CcFooter(controller)
                                }
                            }
                        }
                    }
                }
                CcGrabber(controller)
            }
        }

        CcTileDetailsSheet(controller)

        CcActiveAppsSheet(
            visible = controller.showActiveAppsSheet.value,
            apps = controller.activeApps.value,
            onDismiss = { controller.showActiveAppsSheet.value = false },
            onStop = { controller.stopActiveApp(it) },
            onAppInfo = { controller.openAppInfo(it) },
        )

        PixelMediaOutputSheet(
            visible = showOutputSheet,
            onDismiss = { showOutputSheet = false },
            onOpenBluetoothSettings = { controller.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
        )

        CcNotifShortDialog(
            controller = controller,
            notif = controller.selectedNotif.value,
            onDismiss = { controller.selectedNotif.value = null },
        )
    }
}

/** Share of the pull after which the dim and scrim are fully in. */
private const val DIM_RAMP_END = 0.3f

/**
 * Pixel-style staggered shade reveal: modulates alpha and gently unfolds vertical offset
 * between [start] and [end] of the pull without changing measured layout height.
 */
private fun Modifier.ccContentFade(
    controller: ControlCenterController,
    start: Float,
    end: Float,
    unfoldOffsetDp: Dp = 0.dp,
): Modifier =
    graphicsLayer {
        compositingStrategy = CompositingStrategy.ModulateAlpha
        val t = ((controller.progress.floatValue - start) / (end - start)).coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        alpha = eased
        if (unfoldOffsetDp > 0.dp) {
            translationY = -(1f - eased) * unfoldOffsetDp.toPx()
        }
    }

/** Tile squish: 0.55 of the height at the start of the pull up to full at about 80% of it. */
private fun ccSquish(p: Float): Float {
    val t = (p / 0.8f).coerceIn(0f, 1f)
    return 0.55f + 0.45f * (1f - (1f - t) * (1f - t))
}

/**
 * Render-thread-only row squish: clips the bottom of the row without relayout so the panel's
 * measured height stays fixed and 1:1 finger tracking never shifts.
 */
private fun Modifier.ccRenderSquish(controller: ControlCenterController): Modifier =
    drawWithContent {
        val sq = ccSquish(controller.progress.floatValue)
        if (sq >= 0.999f) {
            drawContent()
        } else {
            clipRect(bottom = size.height * sq) {
                this@drawWithContent.drawContent()
            }
        }
    }

/**
 * Drag anywhere on the panel, also while it is still animating open or closed. A finger that
 * lands on a moving panel stops it (and takes over its velocity); dragging then follows the
 * finger, up to close or, on a caught panel, down to reopen. It watches in the Initial pass so
 * it can claim the drag before the tiles do, but only starts for a mostly vertical move, so
 * sliders (horizontal) and taps are untouched.
 */
private fun Modifier.ccSwipeToClose(
    enabled: Boolean,
    scroll: androidx.compose.foundation.ScrollState,
    controller: ControlCenterController,
): Modifier {
    if (!enabled) return this
    return pointerInput(controller, scroll) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            controller.catchPanel()
            val caught = controller.isCaught
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            val downTime = down.uptimeMillis
            var lastTime = downTime
            var totalX = 0f
            var totalY = 0f
            var dragging = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                    if (dragging) {
                        controller.settle(
                            velocityY = tracker.calculateVelocity().y,
                            distancePx = abs(totalY),
                            durationMs = (lastTime - downTime).coerceAtLeast(1L),
                        )
                    }
                    break
                }
                lastTime = change.uptimeMillis
                tracker.addPosition(change.uptimeMillis, change.position)
                val delta = change.positionChange()
                totalX += delta.x
                totalY += delta.y
                val inEdgeHandle = down.position.y >= size.height - 84.dp.toPx() || down.position.y <= 96.dp.toPx()
                val atScrollBottom = scroll.maxValue == 0 || scroll.value >= scroll.maxValue - 8 || inEdgeHandle
                if (!dragging && abs(totalY) > slop * 0.75f && abs(totalY) > abs(totalX) && (caught || (totalY < 0f && atScrollBottom))) {
                    dragging = true
                }
                if (dragging) {
                    change.consume()
                    controller.dragBy(delta.y / controller.panelHeightPx.coerceAtLeast(1))
                }
            }
            // Lifted (or cancelled) without dragging: carry on to where the panel was heading.
            if (!dragging) controller.releaseCatch()
        }
    }
}

/** Vertical downward drag on the shade; [onRelease] settles the morph into full QS. */
private fun Modifier.ccPullToExpand(
    controller: ControlCenterController,
    canStart: () -> Boolean = { true },
    onRelease: () -> Unit,
): Modifier =
    pointerInput(controller) {
        val full = 200.dp.toPx()
        val slop = viewConfiguration.touchSlop * 0.75f
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var totalX = 0f
            var totalY = 0f
            var pulling = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                    if (pulling) onRelease()
                    break
                }
                val delta = change.positionChange()
                totalX += delta.x
                totalY += delta.y
                if (!pulling && totalY > slop && totalY > abs(totalX) && canStart()) {
                    pulling = true
                }
                if (pulling) {
                    change.consume()
                    controller.qsExpansion.floatValue = (controller.qsExpansion.floatValue + delta.y / full).coerceIn(0f, 1f)
                }
            }
        }
    }

/** The compact quick settings shown above the notifications: 2x2 wide tiles in Full mode, or 4 compact tiles in Split mode. */
@Composable
private fun CcQsPeek(
    controller: ControlCenterController,
    cfg: CcConfig,
    snapshot: CcSnapshot,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val state = controller.state
    val isFullCombined = cfg.zoneSide == CcPrefs.ZONE_FULL
    val tiles = remember(cfg.layout, snapshot, isFullCombined) {
        cfg.layout.filter { state.isSupported(it.id) }.take(4).map { it.copy(wide = isFullCombined, large = false) }
    }
    val expansion = controller.qsExpansion.floatValue
    Column(
        modifier.graphicsLayer { translationY = expansion * 24.dp.toPx() },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isFullCombined) {
            tiles.chunked(2).forEach { rowTiles ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowTiles.forEach { item ->
                        val spec = CcTiles.get(item.id) ?: return@forEach
                        Box(Modifier.weight(1f)) { CcTileSlot(controller, cfg, spec, item, view) }
                    }
                    if (rowTiles.size < 2) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.forEach { item ->
                    val spec = CcTiles.get(item.id) ?: return@forEach
                    Box(Modifier.weight(1f)) { CcTileSlot(controller, cfg, spec, item, view) }
                }
                if (tiles.size < 4) Spacer(Modifier.weight((4 - tiles.size).toFloat()))
            }
        }
    }
}

/** Long-press or dual-target body tap details for a tile, shown inside the shade. */
@Composable
private fun CcTileDetailsSheet(controller: ControlCenterController) {
    val id = controller.detailsTile.value ?: return
    val spec = CcTiles.get(id) ?: return
    val state = controller.state
    val snapshot = state.snapshot.value
    val scheme = MaterialTheme.colorScheme
    val on = state.isOn(id)
    val intent = remember(id) { CcActions.detailsIntent(id) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .pointerInput(id) { detectTapGestures { controller.detailsTile.value = null } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(16.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(scheme.surfaceContainerHigh)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (on) scheme.primary else scheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    CcTileIcon(
                        spec = spec,
                        on = on,
                        tint = if (on) scheme.onPrimary else scheme.onSecondaryContainer,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(spec.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    val sub = state.subtitle(id)
                    if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface.copy(alpha = 0.7f))
                }
            }
            if (id == CcTiles.FLASHLIGHT) {
                val context = LocalContext.current
                val view = LocalView.current
                val variants = remember(on, snapshot.torchLevel) {
                    CcActions.torchVariants(context).map { v ->
                        v.copy(isOn = on && v.cameraId == CcActions.torchVariants(context).firstOrNull()?.cameraId || v.isOn)
                    }
                }
                val multiLevelVariants = variants.filter { it.maxLevel > 1 }
                if (multiLevelVariants.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        multiLevelVariants.forEach { variant ->
                            var frac by remember(variant.cameraId, on, variant.currentLevel) {
                                mutableFloatStateOf(
                                    if (on) variant.currentLevel.toFloat() / variant.maxLevel.toFloat() else 0f,
                                )
                            }
                            var lastLevel by remember(variant.cameraId, on, variant.currentLevel) {
                                mutableIntStateOf(if (on) variant.currentLevel else 0)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (multiLevelVariants.size > 1) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            variant.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = scheme.onSurfaceVariant,
                                        )
                                        Text(
                                            if (lastLevel <= 0) "Off" else "Level $lastLevel / ${variant.maxLevel}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = scheme.primary,
                                        )
                                    }
                                }
                                // Pixel M3 Expressive Flashlight Slider (40dp track, 52dp x 4dp protruding thumb, 6dp gap, step dots)
                                val animFrac by animateFloatAsState(
                                    targetValue = frac,
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                                    label = "ccTorchFrac_${variant.cameraId}",
                                )
                                val torchIconAlpha by animateFloatAsState(
                                    targetValue = if (animFrac <= 0.03f) 0f else 1f,
                                    animationSpec = if (animFrac <= 0.03f) tween(50) else tween(100, delayMillis = 33),
                                    label = "ccTorchIconAlpha_${variant.cameraId}",
                                )
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(scheme.surfaceContainerHighest.copy(alpha = 0.65f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .pointerInput(variant.cameraId, variant.maxLevel) {
                                                    detectHorizontalDragGestures { change, _ ->
                                                        change.consume()
                                                        val f = if (size.width > 0) (change.position.x / size.width).coerceIn(0f, 1f) else 0f
                                                        frac = f
                                                        val lvl = (f * variant.maxLevel).roundToInt()
                                                        if (lvl != lastLevel) {
                                                            lastLevel = lvl
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            CcActions.setFlashlightStrength(context, lvl, variant.cameraId)
                                                            controller.state.setOptimistic(CcTiles.FLASHLIGHT, lvl > 0)
                                                        }
                                                    }
                                                }
                                                .pointerInput(variant.cameraId, variant.maxLevel) {
                                                    detectTapGestures { offset ->
                                                        val f = if (size.width > 0) (offset.x / size.width).coerceIn(0f, 1f) else 0f
                                                        frac = f
                                                        val lvl = (f * variant.maxLevel).roundToInt()
                                                        lastLevel = lvl
                                                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                                        CcActions.setFlashlightStrength(context, lvl, variant.cameraId)
                                                        controller.state.setOptimistic(CcTiles.FLASHLIGHT, lvl > 0)
                                                    }
                                                },
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            val cornerOuter = 20.dp
                                            val cornerInner = 12.dp
                                            val thumbWidth = 4.dp
                                            val thumbGap = 6.dp
                                            Canvas(Modifier.fillMaxSize()) {
                                                val trackH = 40.dp.toPx()
                                                val top = (size.height - trackH) / 2f
                                                val thumbW = thumbWidth.toPx()
                                                val gapPx = thumbGap.toPx()
                                                val thumbH = 52.dp.toPx()
                                                val maxThumbX = (size.width - thumbW).coerceAtLeast(0f)
                                                val thumbX = (animFrac * maxThumbX).coerceIn(0f, maxThumbX)

                                                // Active left track
                                                val activeRight = (thumbX - gapPx).coerceAtLeast(0f)
                                                if (activeRight > 2f) {
                                                    val path = Path().apply {
                                                        addRoundRect(
                                                            RoundRect(
                                                                left = 0f,
                                                                top = top,
                                                                right = activeRight,
                                                                bottom = top + trackH,
                                                                topLeftCornerRadius = CornerRadius(cornerOuter.toPx()),
                                                                bottomLeftCornerRadius = CornerRadius(cornerOuter.toPx()),
                                                                topRightCornerRadius = CornerRadius(cornerInner.toPx()),
                                                                bottomRightCornerRadius = CornerRadius(cornerInner.toPx()),
                                                            ),
                                                        )
                                                    }
                                                    drawPath(path, color = scheme.primary)
                                                }

                                                // Inactive right track
                                                val inactiveLeft = (thumbX + thumbW + gapPx).coerceAtMost(size.width)
                                                if (size.width - inactiveLeft > 2f) {
                                                    val path = Path().apply {
                                                        addRoundRect(
                                                            RoundRect(
                                                                left = inactiveLeft,
                                                                top = top,
                                                                right = size.width,
                                                                bottom = top + trackH,
                                                                topLeftCornerRadius = CornerRadius(cornerInner.toPx()),
                                                                bottomLeftCornerRadius = CornerRadius(cornerInner.toPx()),
                                                                topRightCornerRadius = CornerRadius(cornerOuter.toPx()),
                                                                bottomRightCornerRadius = CornerRadius(cornerOuter.toPx()),
                                                            ),
                                                        )
                                                    }
                                                    drawPath(path, color = scheme.secondaryContainer)
                                                }

                                                // Discrete step stop dots on inactive track
                                                for (step in 1..variant.maxLevel) {
                                                    val sx = (step.toFloat() / variant.maxLevel.toFloat()) * maxThumbX
                                                    if (sx > inactiveLeft + 8.dp.toPx() && sx < size.width - 8.dp.toPx()) {
                                                        drawCircle(
                                                            color = scheme.onSecondaryContainer.copy(alpha = 0.45f),
                                                            radius = 2.dp.toPx(),
                                                            center = Offset(sx, size.height / 2f),
                                                        )
                                                    }
                                                }

                                                // Protruding 52dp x 4dp vertical pill thumb
                                                drawRoundRect(
                                                    color = scheme.primary,
                                                    topLeft = Offset(thumbX, (size.height - thumbH) / 2f),
                                                    size = Size(thumbW, thumbH),
                                                    cornerRadius = CornerRadius(thumbW / 2f),
                                                )
                                            }
                                            Icon(
                                                imageVector = SpectraIcons.FlashlightOn,
                                                contentDescription = null,
                                                tint = scheme.onPrimary,
                                                modifier = Modifier
                                                    .padding(start = 10.dp)
                                                    .size(24.dp)
                                                    .graphicsLayer { alpha = torchIconAlpha },
                                            )
                                        }
                                        Box(
                                            Modifier
                                                .widthIn(min = 52.dp)
                                                .height(40.dp)
                                                .clip(CircleShape)
                                                .background(if (lastLevel > 0) scheme.primaryContainer else scheme.surfaceContainerHigh),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (lastLevel <= 0) "Off" else "${CcActions.torchPercentage(lastLevel, variant.maxLevel)}%",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (lastLevel > 0) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                FilledTonalButton(onClick = { controller.onTileClick(spec) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (on) "Turn off" else "Turn on")
                }
            } else if (id == CcTiles.INTERNET) {
                val dataSpec = CcTiles.get(CcTiles.DATA)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(onClick = { controller.onTileClick(spec) }, modifier = Modifier.weight(1f)) {
                        Text(if (snapshot.wifiOn) "Wi-Fi: On" else "Wi-Fi: Off")
                    }
                    if (dataSpec != null) {
                        FilledTonalButton(onClick = { controller.onTileClick(dataSpec) }, modifier = Modifier.weight(1f)) {
                            Text(if (snapshot.dataOn) "Data: On" else "Data: Off")
                        }
                    }
                }
                if (intent != null) {
                    TextButton(
                        onClick = { controller.detailsTile.value = null; controller.launch(intent) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Internet settings") }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(onClick = { controller.onTileClick(spec) }, modifier = Modifier.weight(1f)) {
                        Text(if (on) "Turn off" else "Turn on")
                    }
                    if (intent != null) {
                        TextButton(
                            onClick = { controller.detailsTile.value = null; controller.launch(intent) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Open settings") }
                    }
                }
            }
        }
    }
}

// ---- header --------------------------------------------------------------------------------

@Composable
private fun rememberMinuteClock(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L + 30L)
        }
    }
    return now
}

@Composable
private fun CcHeader(snapshot: CcSnapshot, controller: ControlCenterController) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val now = rememberMinuteClock()
    val time = remember(now) { DateFormat.getTimeFormat(context).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now)) }
    val isNotif = controller.panel.intValue == ControlCenterController.PANEL_NOTIFICATIONS
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(time, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            Text(date, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface.copy(alpha = 0.75f))
        }
        Row(
            Modifier
                .clip(CircleShape)
                .background(if (isNotif) scheme.secondaryContainer else scheme.surfaceContainerHigh.copy(alpha = 0.7f))
                .pointerInput(isNotif) {
                    detectTapGestures {
                        controller.qsExpansion.floatValue = if (isNotif) 1f else 0f
                        controller.panel.intValue = if (isNotif) {
                            ControlCenterController.PANEL_CONTROLS
                        } else {
                            ControlCenterController.PANEL_NOTIFICATIONS
                        }
                    }
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                if (isNotif) SpectraIcons.Tune else SpectraIcons.Notifications,
                contentDescription = trText(if (isNotif) "Control Center" else "Notifications"),
                tint = scheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                if (isNotif) "Controls" else "Notifications",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurface,
            )
        }
        Row(
            Modifier
                .clip(CircleShape)
                .background(if (isNotif) scheme.secondaryContainer else scheme.surfaceContainerHigh.copy(alpha = 0.7f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (snapshot.charging) {
                Icon(SpectraIcons.Bolt, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
            }
            Text("${snapshot.batteryPercent}%", style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
            val estimate = ccChargeEstimate(snapshot.chargeTimeMs)
            if (estimate != null) {
                Text(
                    "· $estimate",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface.copy(alpha = 0.75f),
                    maxLines = 1,
                )
            }
        }
    }
}

/** "Full in 1h 20m" from BatteryManager's estimate, or null when unknown. */
internal fun ccChargeEstimate(ms: Long): String? {
    if (ms <= 0L) return null
    val totalMin = (ms / 60_000L).coerceAtLeast(1L)
    val h = totalMin / 60L
    val m = totalMin % 60L
    return when {
        h == 0L -> "Full in ${m}m"
        m == 0L -> "Full in ${h}h"
        else -> "Full in ${h}h ${m}m"
    }
}

// ---- sliders -------------------------------------------------------------------------------

@Composable
private fun CcSliders(
    controller: ControlCenterController,
    cfg: CcConfig,
    snapshot: CcSnapshot,
    mirrorAlpha: Float = 1f,
    forceHideVolume: Boolean = false,
    onBrightnessDragging: (Boolean) -> Unit = {},
) {
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    var brightness by remember { mutableFloatStateOf(snapshot.brightness) }
    var draggingBrightness by remember { mutableStateOf(false) }
    LaunchedEffect(snapshot.brightness) { if (!draggingBrightness) brightness = snapshot.brightness }

    var volume by remember { mutableFloatStateOf(snapshot.volume) }
    var draggingVolume by remember { mutableStateOf(false) }
    LaunchedEffect(snapshot.volume) { if (!draggingVolume) volume = snapshot.volume }

    val is17 = cfg.style == CC_STYLE_17
    val brightnessContainerColor by animateColorAsState(
        targetValue = if (draggingBrightness) {
            scheme.surfaceContainerHighest.copy(alpha = 0.86f)
        } else {
            scheme.surfaceContainerHigh.copy(alpha = 0.55f)
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "ccBrightnessContainer",
    )
    val sliderRow: @Composable (Color, @Composable () -> Unit) -> Unit = { bg, content ->
        if (is17) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(bg)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                content()
            }
        } else {
            content()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        sliderRow(brightnessContainerColor) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CcSlider(
                    value = brightness,
                    icon = SpectraIcons.BrightnessMedium,
                    style = cfg.style,
                    haptics = cfg.haptics,
                    modifier = Modifier.weight(1f),
                    onChange = { brightness = it; controller.onBrightnessChange(it) },
                    onDragging = {
                        draggingBrightness = it
                        controller.onBrightnessDragging(it)
                        onBrightnessDragging(it)
                    },
                    onFinished = {
                        onBrightnessDragging(false)
                        controller.onBrightnessFinished(brightness)
                    },
                )
                if (is17) {
                    val auto = snapshot.autoBrightness
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (auto) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.72f))
                            .pointerInput(auto) {
                                detectTapGestures {
                                    if (cfg.haptics) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    controller.onAutoBrightness(!auto)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            SpectraIcons.BrightnessAuto,
                            contentDescription = trText("Adaptive brightness"),
                            tint = if (auto) scheme.onPrimary else scheme.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
        if (cfg.showVolume && !forceHideVolume) {
            Box(Modifier.graphicsLayer { alpha = mirrorAlpha }) {
                sliderRow(scheme.surfaceContainerHigh.copy(alpha = 0.55f)) {
                    CcSlider(
                        value = volume,
                        icon = SpectraIcons.VolumeUp,
                        style = cfg.style,
                        haptics = cfg.haptics,
                        modifier = Modifier.fillMaxWidth(),
                        onChange = { volume = it; controller.onVolumeChange(it) },
                        onDragging = { draggingVolume = it },
                        onFinished = { controller.state.requestRefresh(100L) },
                    )
                }
            }
        }
    }
}

/**
 * Android 17: Pixel BrightnessSlider specs — 40dp track with 52dp x 4dp protruding vertical thumb,
 * 6dp thumb-track gap, 12dp inner track corner radius, 28dp icon with 100ms/50ms fade specs.
 * Android 15: light full-width pill with the icon at the right end inside the pill, a filled
 * portion in the accent colour and no handle.
 */
@Composable
private fun CcSlider(
    value: Float,
    icon: ImageVector,
    style: String,
    haptics: Boolean,
    modifier: Modifier,
    onChange: (Float) -> Unit,
    onDragging: (Boolean) -> Unit,
    onFinished: () -> Unit,
) {
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val is17 = style == CC_STYLE_17
    val containerHeight = if (is17) 52.dp else 48.dp
    val trackHeight = if (is17) 40.dp else 48.dp
    val track = if (is17) scheme.secondaryContainer else scheme.surfaceContainerHighest
    val fill = scheme.primary
    var lastStep by remember { mutableFloatStateOf(-1f) }
    var active by remember { mutableStateOf(false) }
    val fillPath = remember { Path() }
    val trackPath = remember { Path() }
    val handleWidth by animateDpAsState(
        if (active) 3.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "ccSliderHandle",
    )
    val showIcon = !is17 || value > 0.08f
    val iconAlpha by animateFloatAsState(
        targetValue = if (is17 && value <= 0.03f) 0f else 1f,
        animationSpec = if (is17 && value <= 0.03f) tween(50) else tween(100, delayMillis = 33),
        label = "ccSliderIconAlpha",
    )

    fun emit(fraction: Float) {
        val v = fraction.coerceIn(0f, 1f)
        val step = (v * 20f).toInt().toFloat()
        if (haptics && step != lastStep) {
            lastStep = step
            // Stronger detent at the ends, light tick in between.
            val edge = step == 0f || step == 20f
            view.performHapticFeedback(
                if (edge) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK
            )
        }
        onChange(v)
    }

    Box(
        modifier
            .height(containerHeight)
            .then(if (is17) Modifier else Modifier.clip(RoundedCornerShape(containerHeight / 2)).background(track))
            .drawBehind {
                val v = value.coerceIn(0f, 1f)
                val h = size.height
                if (is17) {
                    val trackH = trackHeight.toPx()
                    val trackTop = (h - trackH) / 2f
                    val gap = 6.dp.toPx()
                    val handleW = handleWidth.toPx()
                    val outerRadius = CornerRadius(trackH / 2f)
                    val innerRadius = CornerRadius(12.dp.toPx())
                    val travel = (size.width - handleW - gap * 2f).coerceAtLeast(0f)
                    val maxX = (size.width - handleW - gap).coerceAtLeast(gap)
                    val handleX = (travel * v + gap).coerceIn(gap, maxX)
                    // Filled track (40dp tall, vertically centered inside 52dp thumb height)
                    val fillW = (handleX - gap).coerceAtLeast(0f)
                    if (fillW > 0f) {
                        fillPath.rewind()
                        fillPath.addRoundRect(
                            RoundRect(
                                rect = Rect(0f, trackTop, fillW, trackTop + trackH),
                                topLeft = outerRadius,
                                bottomLeft = outerRadius,
                                topRight = innerRadius,
                                bottomRight = innerRadius,
                            ),
                        )
                        drawPath(fillPath, fill)
                    }
                    // Protruding vertical thumb (52dp tall)
                    drawRoundRect(fill, topLeft = Offset(handleX, 0f), size = Size(handleW, h), cornerRadius = CornerRadius(handleW / 2f))
                    // Remaining track + round end stop-indicator circle
                    val restX = handleX + handleW + gap
                    val restW = size.width - restX
                    if (restW > 0f) {
                        trackPath.rewind()
                        trackPath.addRoundRect(
                            RoundRect(
                                rect = Rect(restX, trackTop, restX + restW, trackTop + trackH),
                                topLeft = innerRadius,
                                bottomLeft = innerRadius,
                                topRight = outerRadius,
                                bottomRight = outerRadius,
                            ),
                        )
                        drawPath(trackPath, track)
                        val dotRadius = 3.dp.toPx()
                        val dotCenterX = size.width - 10.dp.toPx()
                        if (dotCenterX - dotRadius > restX + 2.dp.toPx()) {
                            drawCircle(
                                color = fill,
                                radius = dotRadius,
                                center = Offset(dotCenterX, h / 2f),
                            )
                        }
                    }
                } else {
                    val fillW = (size.width * v).coerceAtLeast(if (v > 0f) h else 0f).coerceAtMost(size.width)
                    if (fillW > 0f) {
                        drawRoundRect(fill, size = Size(fillW, h), cornerRadius = CornerRadius(h / 2f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    emit(offset.x / size.width)
                    onFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { active = true; onDragging(true) },
                    onDragEnd = { active = false; onDragging(false); onFinished() },
                    onDragCancel = { active = false; onDragging(false); onFinished() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        emit(change.position.x / size.width)
                    },
                )
            },
        contentAlignment = if (is17) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (is17) {
                if (showIcon) scheme.onPrimary else scheme.onSurfaceVariant
            } else {
                if (value > 0.90f) scheme.onPrimary else scheme.onSurfaceVariant
            },
            modifier = Modifier
                .then(if (is17) Modifier.padding(start = 6.dp) else Modifier.padding(end = 18.dp))
                .size(if (is17) 28.dp else 24.dp)
                .graphicsLayer { alpha = iconAlpha },
        )
    }
}

// ---- tiles ---------------------------------------------------------------------------------

private val CcBounceStartEasing = CubicBezierEasing(0.05f, 0f, 0f, 1f)
private val CcBounceEndEasing = CubicBezierEasing(1f, 0f, 0.95f, 1f)

/**
 * Pixel-style per-tile bounce state:
 * - [widthBounceDp]: 0dp..8dp horizontal expansion on press (compresses horizontal neighbors).
 * - [contentScale]: 334ms keyframe bounce (167ms peak) on icon and label when toggled/tapped.
 */
private class CcBounceState {
    val widthBounceDp = Animatable(0f)
    val contentScale = Animatable(1f)

    suspend fun setPressed(pressed: Boolean) {
        if (pressed) {
            // 8dp out in 167 ms, back in 167 ms (the 334 ms bounce), no spring wobble.
            widthBounceDp.animateTo(8f, tween(167, easing = CcBounceStartEasing))
        } else {
            widthBounceDp.animateTo(0f, tween(167, easing = CcBounceStartEasing))
        }
    }

    suspend fun triggerContentBounce() {
        contentScale.animateTo(
            targetValue = 1f,
            animationSpec = keyframes {
                durationMillis = 334
                1.14f at 167 using CcBounceStartEasing
                1f at 334 using CcBounceEndEasing
            },
        )
    }
}

@Composable
private fun CcBounceableRow(
    spans: List<Int>,
    totalColumns: Int,
    bouncesDp: List<Float>,
    spacing: Dp = 10.dp,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val gapPx = spacing.roundToPx()
        val maxW = constraints.maxWidth
        val colW = (maxW - gapPx * (totalColumns - 1)).coerceAtLeast(0) / totalColumns.toFloat()

        val widths = IntArray(measurables.size)
        var usedCols = 0
        for (i in measurables.indices) {
            val span = spans[i]
            usedCols += span
            val baseW = colW * span + gapPx * (span - 1)
            val own = bouncesDp[i].dp.toPx()
            val prev = if (i > 0) bouncesDp[i - 1].dp.toPx() else null
            val next = if (i + 1 < measurables.size) bouncesDp[i + 1].dp.toPx() else null
            var delta = 0f
            if (prev != null) delta += own - prev
            if (next != null) delta += own - next
            widths[i] = (baseW + delta).roundToInt().coerceAtLeast(1)
        }

        val placeables = measurables.mapIndexed { i, m ->
            val w = widths[i]
            m.measure(constraints.copy(minWidth = w, maxWidth = w))
        }
        val rowH = placeables.maxOfOrNull { it.height } ?: 0
        layout(maxW, rowH) {
            var x = 0
            placeables.forEach { p ->
                p.placeRelative(x, 0)
                x += p.width + gapPx
            }
        }
    }
}

@Composable
private fun CcTileView(
    spec: CcTileSpec,
    wide: Boolean,
    on: Boolean,
    subtitle: String,
    style: String,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    interactive: Boolean = true,
    enabled: Boolean = true,
    bounceState: CcBounceState? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onDetails: (() -> Unit)? = null,
    iconSpecOverride: CcTileSpec? = null,
    iconOnOverride: Boolean? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val is15 = style == CC_STYLE_15
    val isDualTarget17 = !is15 && wide && spec.hasDetails && onDetails != null
    val height = when {
        large -> if (is15) 170.dp else 154.dp
        is15 -> 80.dp
        else -> 72.dp
    }
    val uiScope = rememberCoroutineScope()

    // Pixel Android 17 colors: unavailable tiles use 18% surface / 38% onSurfaceVariant;
    // dual-target wide tiles keep a translucent surface container and highlight the 56dp icon target.
    val offColor = if (is15) scheme.surfaceContainerHigh else scheme.surfaceContainerHigh.copy(alpha = 0.78f)
    val container by animateColorAsState(
        when {
            !enabled -> scheme.surface.copy(alpha = 0.18f)
            isDualTarget17 -> offColor
            on -> scheme.primary
            else -> offColor
        },
        label = "ccTileBg",
    )
    val content by animateColorAsState(
        when {
            !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
            isDualTarget17 -> scheme.onSurface
            on -> scheme.onPrimary
            else -> scheme.onSurface
        },
        label = "ccTileFg",
    )
    val iconContainerColor by animateColorAsState(
        when {
            !enabled -> scheme.surface.copy(alpha = 0.18f)
            isDualTarget17 && on -> scheme.primary
            isDualTarget17 -> scheme.secondaryContainer
            on -> scheme.onPrimary.copy(alpha = 0.18f)
            else -> scheme.secondaryContainer
        },
        label = "ccTileIconBg",
    )
    val iconTint by animateColorAsState(
        when {
            !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
            isDualTarget17 && on -> scheme.onPrimary
            on -> scheme.onPrimary
            else -> scheme.onSecondaryContainer
        },
        label = "ccTileIconFg",
    )

    // Android 15 uses 28dp rounded rect (qs_corner_radius = 28dp); Android 17 morphs 50dp -> 24dp.
    val radiusTarget = when {
        is15 -> 28.dp
        large -> 32.dp
        on -> 24.dp
        else -> 50.dp
    }
    val radius by animateDpAsState(
        radiusTarget,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "ccTileRadius",
    )
    // Pixel wide-tile icon container also morphs: 50dp circle off -> 16dp rounded square on.
    val iconRadius by animateDpAsState(
        if (!is15 && on) 16.dp else 50.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "ccTileIconRadius",
    )

    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(pressed, bounceState) {
        bounceState?.setPressed(pressed)
    }
    val scale by animateFloatAsState(
        if (pressed && bounceState == null) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "ccTileScale",
    )
    val contentBounce = bounceState?.contentScale?.value ?: 1f

    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnDetails by rememberUpdatedState(onDetails)

    val base = modifier
        .fillMaxWidth()
        .height(height)
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(RoundedCornerShape(radius.coerceAtLeast(0.dp)))
        .background(container)
    val touch = if (interactive) {
        base.pointerInput(spec.id, isDualTarget17, enabled) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    try {
                        tryAwaitRelease()
                    } finally {
                        pressed = false
                    }
                },
                onTap = {
                    if (isDualTarget17) {
                        currentOnDetails?.invoke()
                    } else {
                        uiScope.launch { bounceState?.triggerContentBounce() }
                        currentOnClick()
                    }
                },
                onLongPress = { currentOnLongClick() },
            )
        }
    } else base

    Row(
        touch.padding(
            start = if (wide) (if (is15) 16.dp else 8.dp) else 0.dp,
            end = if (wide) (if (is15) 16.dp else 12.dp) else 0.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (wide) Arrangement.spacedBy(if (is15) 10.dp else 8.dp) else Arrangement.Center,
    ) {
        if (wide && !is15) {
            val iconBoxBase = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(iconRadius.coerceAtLeast(0.dp)))
                .background(iconContainerColor)
            val iconBoxMod = if (interactive && isDualTarget17) {
                iconBoxBase.pointerInput(spec.id, enabled) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            try {
                                tryAwaitRelease()
                            } finally {
                                pressed = false
                            }
                        },
                        onTap = {
                            uiScope.launch { bounceState?.triggerContentBounce() }
                            currentOnClick()
                        },
                        onLongPress = { currentOnLongClick() },
                    )
                }
            } else iconBoxBase
            Box(iconBoxMod, contentAlignment = Alignment.Center) {
                CcTileIcon(
                    spec = iconSpecOverride ?: spec,
                    on = iconOnOverride ?: on,
                    tint = iconTint,
                    contentDescription = trText(spec.label),
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer { scaleX = contentBounce; scaleY = contentBounce },
                )
            }
        } else {
            CcTileIcon(
                spec = iconSpecOverride ?: spec,
                on = iconOnOverride ?: on,
                tint = content,
                contentDescription = trText(spec.label),
                modifier = Modifier
                    .size(if (is15) 24.dp else 32.dp)
                    .graphicsLayer { scaleX = contentBounce; scaleY = contentBounce },
            )
        }
        if (wide) {
            val labelMod = if (interactive) {
                Modifier.graphicsLayer {
                    scaleX = contentBounce
                    scaleY = contentBounce
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
            } else {
                Modifier
            }
            Column(Modifier.weight(1f).then(labelMod)) {
                var titleSize by remember(spec.shortLabel) { mutableStateOf(14.sp) }
                Text(
                    spec.shortLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = titleSize),
                    fontWeight = FontWeight.SemiBold,
                    color = content,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200),
                    onTextLayout = { res ->
                        if (res.hasVisualOverflow && titleSize.value > 11f) {
                            titleSize = (titleSize.value - 1f).coerceAtLeast(11f).sp
                        }
                    },
                )
                if (subtitle.isNotBlank()) {
                    var subSize by remember(subtitle) { mutableStateOf(12.sp) }
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = subSize),
                        color = content.copy(alpha = 0.78f),
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500),
                        onTextLayout = { res ->
                            if (res.hasVisualOverflow && subSize.value > 10f) {
                                subSize = (subSize.value - 1f).coerceAtLeast(10f).sp
                            }
                        },
                    )
                }
            }
            if (isDualTarget17 && interactive) {
                Box(
                    Modifier
                        .width(32.dp)
                        .height(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        SpectraIcons.ChevronRight,
                        contentDescription = trText("${spec.label} details"),
                        tint = content.copy(alpha = 0.75f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else if (is15 && spec.hasDetails && onDetails != null && interactive) {
                Icon(
                    SpectraIcons.ChevronRight,
                    contentDescription = trText("${spec.label} details"),
                    tint = content,
                    modifier = Modifier
                        .size(22.dp)
                        .pointerInput(Unit) { detectTapGestures { onDetails() } },
                )
            }
        }
    }
}

@Composable
private fun CcTileGrid(
    controller: ControlCenterController,
    cfg: CcConfig,
    layout: List<CcLayoutItem>,
    isLandscape: Boolean = false,
    onEdit: () -> Unit,
) {
    val state = controller.state
    val visible = layout.filter { state.isSupported(it.id) }
    // Android 15 keeps the classic single long list; Android 17 pages like the stock shade.
    if (cfg.style == CC_STYLE_15) {
        val rows = remember(visible) { CcTiles.packRows(visible) }
        CcTileRows(controller, cfg, rows, rowOffset = 0)
        return
    }
    val rowsPerPage = if (isLandscape) 2 else CcTiles.ROWS_PER_PAGE
    val pages = remember(visible, rowsPerPage) {
        CcTiles.packRows(visible).chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }
    }
    val pager = rememberPagerState { pages.size }
    val open = controller.openState.value
    LaunchedEffect(open) {
        if (!open && pager.currentPage != 0) {
            pager.scrollToPage(0)
        }
    }
    // A pager is only as tall as the page on screen, so a shorter page (fewer rows) made the
    // whole panel fold up while swiping and jump back on return. Pin the pager to the tallest
    // page: non-15 tiles are 72dp (large rows 154dp) with 10dp between rows, as in CcTileRows.
    val pagerHeight = remember(pages) {
        pages.maxOfOrNull { rows ->
            rows.sumOf { if (CcTiles.isLargeRow(it)) 154 else 72 } + 10 * (rows.size - 1).coerceAtLeast(0)
        }?.dp ?: 0.dp
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(
            state = pager,
            pageSpacing = 16.dp,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth().height(pagerHeight),
        ) { page ->
            CcTileRows(controller, cfg, pages[page], rowOffset = 0)
        }
        // Page dots in the middle, pencil at the end, on a 48dp Pixel FooterBar row.
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (pages.size > 1) {
                CcPageDots(
                    count = pages.size,
                    current = pager.currentPage,
                    offsetFraction = pager.currentPageOffsetFraction,
                )
            }
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .size(40.dp)
                    .clip(CircleShape)
                    .pointerInput(Unit) { detectTapGestures { onEdit() } },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SpectraIcons.Edit,
                    contentDescription = trText("Edit tiles"),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CcPageDots(count: Int, current: Int, offsetFraction: Float = 0f) {
    val scheme = MaterialTheme.colorScheme
    val fractionalPage = (current + offsetFraction).coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 44.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            val distance = abs(fractionalPage - i).coerceIn(0f, 1f)
            val weight = 1f - distance
            val dotWidth = (6f + 14f * weight).dp
            val dotColor by animateColorAsState(
                targetValue = scheme.onSurface.copy(alpha = 0.32f + 0.68f * weight),
                animationSpec = tween(120),
                label = "ccDotColor",
            )
            Box(
                Modifier
                    .height(6.dp)
                    .width(dotWidth)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

@Composable
private fun CcTileRows(
    controller: ControlCenterController,
    cfg: CcConfig,
    rows: List<List<CcLayoutItem>>,
    rowOffset: Int,
) {
    val view = LocalView.current
    val is17 = cfg.style == CC_STYLE_17
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEachIndexed { rowIndex, row ->
            // Staggered entrance: each row starts a little after the one above and fades in
            // over a short window, sliding only a few dp (Pixel's rows barely travel).
            val lag = ((rowIndex + rowOffset) * 0.05f).coerceAtMost(0.3f)
            val rowMod = Modifier
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    val p = controller.progress.floatValue
                    val t = ((p - lag) / 0.5f).coerceIn(0f, 1f)
                    val sq = ccSquish(p)
                    alpha = t * t * (3f - 2f * t)
                    translationY = (1f - t) * 12.dp.toPx() - (1f - sq) * rowIndex * 14.dp.toPx()
                }
                .ccRenderSquish(controller)
            if (CcTiles.isLargeRow(row)) {
                Row(rowMod, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val big = row.first()
                    val bigSpec = CcTiles.get(big.id)
                    if (bigSpec != null) {
                        Box(Modifier.weight(2f)) { CcTileSlot(controller, cfg, bigSpec, big, view) }
                    }
                    // The tiles after the large one fill the 2x2 area on its right.
                    Column(Modifier.weight(2f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CcTiles.packInto(row.drop(1), 2).forEach { sideRow ->
                            val resolved = sideRow.mapNotNull { item -> CcTiles.get(item.id)?.let { item to it } }
                            val bounces = resolved.map { (item, _) ->
                                remember(item.id) { if (is17) CcBounceState() else null }
                            }
                            CcBounceableRow(
                                spans = resolved.map { (item, _) -> if (item.wide) 2 else 1 },
                                totalColumns = 2,
                                bouncesDp = bounces.map { it?.widthBounceDp?.value ?: 0f },
                            ) {
                                resolved.forEachIndexed { idx, (item, spec) ->
                                    CcTileSlot(controller, cfg, spec, item, view, bounces[idx])
                                }
                            }
                        }
                    }
                }
                return@forEachIndexed
            }
            val resolved = row.mapNotNull { item -> CcTiles.get(item.id)?.let { item to it } }
            val bounces = resolved.map { (item, _) ->
                remember(item.id) { if (is17) CcBounceState() else null }
            }
            Box(rowMod) {
                CcBounceableRow(
                    spans = resolved.map { (item, _) -> if (item.wide) 2 else 1 },
                    totalColumns = 4,
                    bouncesDp = bounces.map { it?.widthBounceDp?.value ?: 0f },
                ) {
                    resolved.forEachIndexed { idx, (item, spec) ->
                        CcTileSlot(controller, cfg, spec, item, view, bounces[idx])
                    }
                }
            }
        }
    }
}

@Composable
private fun CcTileSlot(
    controller: ControlCenterController,
    cfg: CcConfig,
    spec: CcTileSpec,
    item: CcLayoutItem,
    view: android.view.View,
    bounceState: CcBounceState? = null,
) {
    val state = controller.state
    val available = state.isAvailable(spec.id)
    val snap = state.snapshot.value
    val internetOnData = spec.id == CcTiles.INTERNET && !snap.wifiOn && snap.dataOn && !snap.airplaneOn
    CcTileView(
        spec = spec,
        wide = item.wide,
        large = item.large,
        on = available && state.isOn(spec.id),
        subtitle = if (item.wide) (if (available) state.subtitle(spec.id) else state.unavailableSubtitle(spec.id)) else "",
        style = cfg.style,
        enabled = available,
        bounceState = bounceState,
        iconSpecOverride = if (internetOnData) CcTiles.get(CcTiles.DATA) else null,
        iconOnOverride = if (internetOnData) true else null,
        onClick = {
            if (!available) return@CcTileView
            if (cfg.haptics) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            controller.onTileClick(spec)
        },
        onLongClick = {
            if (cfg.haptics) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            controller.onTileLongClick(spec.id)
        },
        onDetails = { controller.onTileLongClick(spec.id) },
    )
}

@Composable
private fun CcEditRow(controller: ControlCenterController, cfg: CcConfig) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .pointerInput(Unit) { detectTapGestures { controller.editing.value = true } },
            contentAlignment = Alignment.Center,
        ) {
            Icon(SpectraIcons.Edit, contentDescription = trText("Edit tiles"), tint = scheme.onSurface, modifier = Modifier.size(20.dp))
        }
    }
}

// ---- edit mode -----------------------------------------------------------------------------

@Composable
private fun CcEditor(
    controller: ControlCenterController,
    cfg: CcConfig,
    layout: List<CcLayoutItem>,
    onDone: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val state = controller.state
    val allowLarge = cfg.style != CC_STYLE_15
    var items by remember { mutableStateOf(layout) }
    LaunchedEffect(layout) { items = layout }

    val view = LocalView.current
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedId by remember { mutableStateOf<String?>(null) }

    fun commit(list: List<CcLayoutItem>) {
        items = list
        controller.saveLayout(list)
    }

    /** The tile under the finger while dragging, so it can be highlighted as the drop target. */
    fun hoverTarget(): String? {
        val id = dragId ?: return null
        val start = bounds[id]?.center ?: return null
        val point = start + dragOffset
        return bounds.entries.firstOrNull { it.key != id && it.value.contains(point) }?.key
    }

    fun drop() {
        val id = dragId
        val target = hoverTarget()
        if (id != null && target != null) {
            val list = items.toMutableList()
            val from = list.indexOfFirst { it.id == id }
            val to = list.indexOfFirst { it.id == target }
            if (from >= 0 && to >= 0) {
                list.add(to, list.removeAt(from))
                commit(list)
            }
        }
        dragId = null
        dragOffset = Offset.Zero
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Back arrow, title and a Reset pill, like the stock "Edit tiles" screen.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CcRoundButton(SpectraIcons.AutoMirrored.ArrowBack, "Back", accent = false, onClick = onDone)
            Text(
                "Edit tiles",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(scheme.primaryContainer)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            selectedId = null
                            controller.resetLayout()
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text("Reset", style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer)
            }
        }
        Text(
            "Select tiles to rearrange and resize",
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurface.copy(alpha = 0.75f),
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )

        val visible = items.filter { state.isSupported(it.id) }
        val rows = CcTiles.packInto(visible.map { it.copy(large = false) }, 4)
        val paged = cfg.style != CC_STYLE_15
        val hover = hoverTarget()
        // The current tiles sit in an outlined box, with a minus badge on each.
        Column(
            Modifier
                .fillMaxWidth()
                .border(1.5.dp, scheme.primary.copy(alpha = 0.45f), RoundedCornerShape(30.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rows.forEachIndexed { rowIndex, row ->
                if (paged && rowIndex % CcTiles.ROWS_PER_PAGE == 0 && rows.size > CcTiles.ROWS_PER_PAGE) {
                    Text(
                        "Page ${rowIndex / CcTiles.ROWS_PER_PAGE + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurface.copy(alpha = 0.6f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    var used = 0
                    row.forEach { item ->
                        val spec = CcTiles.get(item.id) ?: return@forEach
                        used += if (item.wide) 2 else 1
                        val dragging = dragId == item.id
                        val outline = when {
                            hover == item.id -> scheme.tertiary
                            selectedId == item.id && !dragging -> scheme.primary
                            else -> Color.Transparent
                        }
                        Box(
                            Modifier
                                .weight(if (item.wide) 2f else 1f)
                                .onGloballyPositioned { bounds[item.id] = it.boundsInRoot() }
                                .zIndex(if (dragging) 1f else 0f)
                                .graphicsLayer {
                                    if (dragging) {
                                        translationX = dragOffset.x
                                        translationY = dragOffset.y
                                        scaleX = 1.06f
                                        scaleY = 1.06f
                                        alpha = 0.92f
                                    }
                                }
                                .pointerInput(item.id) {
                                    detectTapGestures {
                                        // First tap selects, a second tap on the same tile steps its size.
                                        if (selectedId == item.id) {
                                            commit(items.map { if (it.id == item.id) it.nextSize(allowLarge) else it })
                                        } else {
                                            selectedId = item.id
                                        }
                                    }
                                }
                                .pointerInput(item.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            dragId = item.id
                                            selectedId = item.id
                                            dragOffset = Offset.Zero
                                        },
                                        onDrag = { change, amount -> change.consume(); dragOffset += amount },
                                        onDragEnd = { drop() },
                                        onDragCancel = { dragId = null; dragOffset = Offset.Zero },
                                    )
                                },
                        ) {
                            CcTileView(
                                spec = spec,
                                wide = item.wide,
                                on = state.isOn(spec.id),
                                subtitle = if (item.wide) state.subtitle(spec.id) else "",
                                style = cfg.style,
                                interactive = false,
                            )
                            val isSelected = selectedId == item.id && !dragging
                            val ringWidth by animateDpAsState(
                                targetValue = if (isSelected || hover == item.id) 2.dp else 0.dp,
                                animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
                                label = "ccEditRing",
                            )
                            // Selection / drop-target ring (Pixel SelectionDefaults: 2dp primary border).
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .border(
                                        width = ringWidth,
                                        color = outline,
                                        shape = RoundedCornerShape(34.dp),
                                    )
                            )
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.6f, animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)),
                                exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.6f, animationSpec = tween(100)),
                                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp),
                            ) {
                                // Pixel ResizingHandle: 8dp x 16dp primary pill on right edge; drag horizontally to resize 1x1 <-> 2x1.
                                var resizeAccum by remember(item.id, item.wide) { mutableFloatStateOf(0f) }
                                Box(
                                    Modifier
                                        .size(width = 24.dp, height = 40.dp)
                                        .pointerInput(item.id, item.wide) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { resizeAccum = 0f },
                                                onHorizontalDrag = { change, amount ->
                                                    change.consume()
                                                    resizeAccum += amount
                                                    val threshold = 32.dp.toPx()
                                                    if (!item.wide && resizeAccum > threshold) {
                                                        resizeAccum = 0f
                                                        if (cfg.haptics) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                                        commit(items.map { if (it.id == item.id) it.copy(wide = true, large = false) else it })
                                                    } else if (item.wide && resizeAccum < -threshold) {
                                                        resizeAccum = 0f
                                                        if (cfg.haptics) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                                        commit(items.map { if (it.id == item.id) it.copy(wide = false, large = false) else it })
                                                    }
                                                },
                                            )
                                        },
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Box(
                                        Modifier
                                            .size(width = 8.dp, height = 16.dp)
                                            .clip(CircleShape)
                                            .background(scheme.primary)
                                    )
                                }
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !isSelected,
                                enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.6f, animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)),
                                exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.6f, animationSpec = tween(100)),
                                modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp),
                            ) {
                                // Pixel removal badge: 24dp primaryContainer circle at (-4dp, 4dp) offset.
                                Box(
                                    Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(scheme.primaryContainer)
                                        .pointerInput(item.id) {
                                            detectTapGestures {
                                                bounds.remove(item.id)
                                                if (selectedId == item.id) selectedId = null
                                                commit(items.filter { it.id != item.id })
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        SpectraIcons.Remove,
                                        contentDescription = trText("Remove ${spec.label}"),
                                        tint = scheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (used < 4) Spacer(Modifier.weight((4 - used).toFloat()))
                }
            }
        }

        // Size picker for the selected tile.
        val selected = items.firstOrNull { it.id == selectedId }
        if (selected != null) {
            val options = buildList {
                add(Triple("Small", false, false))
                add(Triple("Wide", true, false))
                if (allowLarge) add(Triple("Large", true, true))
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEach { (label, wide, large) ->
                    val active = selected.wide == wide && selected.large == large
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(if (active) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.72f))
                            .pointerInput(label, selected.id) {
                                detectTapGestures {
                                    commit(items.map { if (it.id == selected.id) it.copy(wide = wide, large = large) else it })
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) scheme.onPrimary else scheme.onSurface,
                        )
                    }
                }
            }
        }

        // Tiles that are not in the shade yet, categorized & collapsible like Pixel EditMode.
        val context = LocalContext.current
        val discoveredCustom by produceState(emptyList<CcTiles.DiscoveredCustomTile>()) {
            value = withContext(Dispatchers.IO) { CcTiles.discoverInstalledTiles(context) }
        }
        var tileQuery by remember { mutableStateOf("") }
        val expandedCategories = remember {
            mutableStateMapOf(
                "Connectivity" to true,
                "Utilities" to true,
                "Display" to true,
                "Privacy" to false,
                "Accessibility" to false,
                "From system apps" to false,
                "From apps" to false,
            )
        }
        val query = tileQuery.trim().lowercase()
        val available = CcTiles.all.filter { s ->
            state.isSupported(s.id) && items.none { it.id == s.id } &&
                (query.isEmpty() || s.label.lowercase().contains(query) || s.shortLabel.lowercase().contains(query))
        }
        val oemTiles = discoveredCustom.filter {
            it.isSystemOrOem && items.none { cur -> cur.id == it.id } &&
                (query.isEmpty() || it.spec.label.lowercase().contains(query) || it.appLabel.lowercase().contains(query))
        }
        val thirdPartyTiles = discoveredCustom.filter {
            !it.isSystemOrOem && items.none { cur -> cur.id == it.id } &&
                (query.isEmpty() || it.spec.label.lowercase().contains(query) || it.appLabel.lowercase().contains(query))
        }

        androidx.compose.material3.TextField(
            value = tileQuery,
            onValueChange = { tileQuery = it },
            placeholder = { Text("Search tiles or apps") },
            leadingIcon = { Icon(SpectraIcons.Search, contentDescription = null) },
            trailingIcon = {
                if (tileQuery.isNotEmpty()) {
                    IconButton(onClick = { tileQuery = "" }) {
                        Icon(SpectraIcons.Close, contentDescription = trText("Clear search"))
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = androidx.compose.material3.TextFieldDefaults.colors(
                focusedContainerColor = scheme.surfaceContainerHigh.copy(alpha = 0.85f),
                unfocusedContainerColor = scheme.surfaceContainerHigh.copy(alpha = 0.65f),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        data class EditorSection(
            val title: String,
            val icon: ImageVector,
            val appGroups: List<Pair<String?, List<CcTileSpec>>>,
        ) {
            val totalCount: Int get() = appGroups.sumOf { it.second.size }
        }

        val sections = buildList {
            CcTiles.categories.forEach { cat ->
                val list = available.filter { CcTiles.categoryOf(it.id) == cat }
                if (list.isNotEmpty()) {
                    val catIcon = when (cat) {
                        "Connectivity" -> SpectraIcons.Wifi
                        "Display" -> SpectraIcons.BrightnessMedium
                        "Privacy" -> SpectraIcons.Security
                        "Accessibility" -> SpectraIcons.AccessibilityNew
                        else -> SpectraIcons.Tune
                    }
                    add(EditorSection(cat, catIcon, listOf(null to list)))
                }
            }
            if (oemTiles.isNotEmpty()) {
                val grouped = oemTiles.groupBy { it.appLabel.ifBlank { "System" } }
                    .map { (app, list) -> app to list.map { it.spec } }
                add(EditorSection("From system apps", SpectraIcons.Settings, grouped))
            }
            if (thirdPartyTiles.isNotEmpty()) {
                val grouped = thirdPartyTiles.groupBy { it.appLabel.ifBlank { "Apps" } }
                    .map { (app, list) -> app to list.map { it.spec } }
                add(EditorSection("From apps", SpectraIcons.Apps, grouped))
            }
        }

        sections.forEach { section ->
            val isExpanded = query.isNotEmpty() || (expandedCategories[section.title] == true)
            val chevronRot by animateFloatAsState(
                targetValue = if (isExpanded) 180f else 0f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                label = "ccCatChevron_${section.title}",
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.6f))
                    .animateContentSize(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(section.title) {
                            detectTapGestures {
                                expandedCategories[section.title] = !(expandedCategories[section.title] == true)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(scheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(section.icon, contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        section.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest.copy(alpha = 0.7f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            section.totalCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        SpectraIcons.ExpandMore,
                        contentDescription = trText(if (isExpanded) "Collapse" else "Expand"),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronRot },
                    )
                }
                if (isExpanded) {
                    section.appGroups.forEach { (appName, inGroup) ->
                        if (appName != null) {
                            Text(
                                appName,
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                            )
                        }
                        inGroup.chunked(4).forEach { chunk ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                chunk.forEach { spec ->
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .pointerInput(spec.id) {
                                                detectTapGestures {
                                                    commit(items + CcLayoutItem(spec.id, spec.defaultWide && !allowLarge))
                                                    selectedId = spec.id
                                                }
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(28.dp))
                                                .background(scheme.secondaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CcTileIcon(
                                                spec = spec,
                                                on = true,
                                                tint = scheme.onSecondaryContainer,
                                                contentDescription = null,
                                                modifier = Modifier.size(24.dp),
                                            )
                                            Icon(
                                                SpectraIcons.Add,
                                                contentDescription = trText("Add ${spec.label}"),
                                                tint = scheme.primary,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(top = 8.dp, end = 10.dp)
                                                    .size(14.dp),
                                            )
                                        }
                                        Text(
                                            spec.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                repeat(4 - chunk.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- media ---------------------------------------------------------------------------------

/** Samples an 8x8 grid of pixels to extract a vibrant accent color from album art. */
private fun extractArtAccent(bitmap: Bitmap): Color? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null
    var bestColor: Int? = null
    var bestScore = -1f
    val hsv = FloatArray(3)
    for (gx in 1..7) {
        for (gy in 1..7) {
            val px = bitmap.getPixel((w * gx) / 8, (h * gy) / 8)
            android.graphics.Color.colorToHSV(px, hsv)
            val sat = hsv[1]
            val valBright = hsv[2]
            if (valBright > 0.18f && valBright < 0.95f && sat > 0.2f) {
                val score = sat * (1f - abs(valBright - 0.55f))
                if (score > bestScore) {
                    bestScore = score
                    bestColor = px
                }
            }
        }
    }
    return bestColor?.let { Color(it) }
}

@Composable
private fun CcMediaCard(media: CcMedia, style: String, onOpenApp: () -> Unit, onOutput: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val view = LocalView.current
    val sessionKey = media.controller.sessionToken
    var position by remember(sessionKey) { mutableLongStateOf(media.currentPosition()) }
    var seeking by remember(sessionKey) { mutableStateOf(false) }
    val displayFraction = remember(sessionKey) {
        Animatable(
            if (media.durationMs > 0L) (position.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
        )
    }

    LaunchedEffect(sessionKey, media.playing, media.positionMs, media.updatedAt, media.speed, media.durationMs) {
        val nextPos = media.currentPosition()
        if (!seeking) {
            val prevPos = position
            position = nextPos
            if (media.durationMs > 0L) {
                val targetFrac = (nextPos.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
                if (nextPos <= 250L && prevPos > 250L) {
                    displayFraction.animateTo(
                        targetFrac,
                        tween(durationMillis = 750, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                    )
                } else {
                    displayFraction.snapTo(targetFrac)
                }
            } else {
                displayFraction.snapTo(0f)
            }
        }
        while (media.playing) {
            delay(100L)
            if (!seeking) {
                val cur = media.currentPosition()
                position = cur
                if (media.durationMs > 0L) {
                    displayFraction.snapTo((cur.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f))
                }
            }
        }
    }
    val controls = media.controller.transportControls
    val shape = RoundedCornerShape(if (style == CC_STYLE_15) 24.dp else 32.dp)
    val art = media.art
    val hasArt = art != null && style != CC_STYLE_15
    val artAccent = remember(art) { if (art != null) extractArtAccent(art) else null }
    val fg by animateColorAsState(
        targetValue = if (hasArt) Color.White else scheme.onSurface,
        animationSpec = tween(350),
        label = "ccMediaFg",
    )
    val playPillBg by animateColorAsState(
        targetValue = if (hasArt && artAccent != null) artAccent else scheme.primary,
        animationSpec = tween(350),
        label = "ccMediaPlayBg",
    )
    val playPillFg by animateColorAsState(
        targetValue = if (hasArt && artAccent != null) Color.White else scheme.onPrimary,
        animationSpec = tween(350),
        label = "ccMediaPlayFg",
    )

    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.78f))
            // Horizontal swipe skips track, like swiping between sessions in the stock card.
            .pointerInput(sessionKey) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        val limit = 64.dp.toPx()
                        if (total < -limit) controls.skipToNext() else if (total > limit) controls.skipToPrevious()
                        if (abs(total) > limit) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    },
                    onHorizontalDrag = { change, amount -> total += amount; change.consume() },
                )
            },
    ) {
        if (hasArt) {
            val image = remember(art) { art.asImageBitmap() }
            Image(
                image, null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .blur(24.dp, BlurredEdgeTreatment.Rectangle),
            )
            val tintOverlay = artAccent?.copy(alpha = 0.35f) ?: Color.Black.copy(alpha = 0.45f)
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(tintOverlay, Color.Black.copy(alpha = 0.62f)),
                        ),
                    ),
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.primaryContainer)
                        .pointerInput(media.packageName) { detectTapGestures { onOpenApp() } },
                    contentAlignment = Alignment.Center,
                ) {
                    if (art != null) {
                        val image = remember(art) { art.asImageBitmap() }
                        Image(image, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(SpectraIcons.MusicNote, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
                    }
                }
                AnimatedContent(
                    targetState = media.title to media.artist,
                    transitionSpec = {
                        (fadeIn(tween(220, delayMillis = 80)) + slideInHorizontally(tween(240)) { it / 10 })
                            .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { -it / 10 })
                    },
                    label = "ccMediaMetadata",
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(media.packageName) { detectTapGestures { onOpenApp() } },
                ) { (title, artist) ->
                    Column {
                        RawText(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (artist.isNotBlank()) {
                            RawText(
                                artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = fg.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                // Output switcher chip.
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(fg.copy(alpha = 0.16f))
                        .pointerInput(Unit) { detectTapGestures { onOutput() } },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(SpectraIcons.Cast, contentDescription = trText("Output"), tint = fg, modifier = Modifier.size(18.dp))
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (seeking) {
                    Text(
                        DateUtils.formatElapsedTime(position / 1000L),
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                } else {
                    IconButton(onClick = { controls.skipToPrevious() }) {
                        Icon(SpectraIcons.SkipPrevious, trText("Previous"), tint = fg)
                    }
                }
                if (media.durationMs > 0L) {
                    val activeFrac = if (seeking) {
                        (position.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        displayFraction.value
                    }
                    CcSquigglySeekBar(
                        fraction = activeFrac,
                        playing = media.playing,
                        scrubbing = seeking,
                        seekAvailable = media.seekAvailable,
                        color = fg,
                        modifier = Modifier.weight(1f),
                        onScrub = { frac ->
                            seeking = true
                            position = (frac * media.durationMs).toLong().coerceIn(0L, media.durationMs)
                        },
                        onScrubEnd = { commit ->
                            if (commit) controls.seekTo(position)
                            seeking = false
                        },
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (seeking) {
                    Text(
                        DateUtils.formatElapsedTime(media.durationMs / 1000L),
                        style = MaterialTheme.typography.labelMedium,
                        color = fg.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                } else {
                    IconButton(onClick = { controls.skipToNext() }) {
                        Icon(SpectraIcons.SkipNext, trText("Next"), tint = fg)
                    }
                }
                // Pill play button that morphs wider when playing.
                val pillW by animateDpAsState(if (media.playing) 64.dp else 52.dp, label = "ccPlayW")
                val pillR by animateDpAsState(if (media.playing) 16.dp else 26.dp, label = "ccPlayR")
                Box(
                    Modifier
                        .height(48.dp)
                        .width(pillW)
                        .clip(RoundedCornerShape(pillR))
                        .background(playPillBg)
                        .pointerInput(media) {
                            detectTapGestures { if (media.playing) controls.pause() else controls.play() }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (media.playing) SpectraIcons.Pause else SpectraIcons.PlayArrow,
                        if (media.playing) "Pause" else "Play",
                        tint = playPillFg,
                    )
                }
            }
        }
    }
}

/**
 * Pixel SystemUI-style animated squiggly media seek bar.
 *
 * Mirrors `SquigglyProgress`: cubic-bezier wave for the played segment while [playing] and not
 * [scrubbing], flattening smoothly to a straight track when paused or scrubbing, with a vertical
 * pill thumb shown only when [seekAvailable] is true.
 */
@Composable
private fun CcSquigglySeekBar(
    fraction: Float,
    playing: Boolean,
    scrubbing: Boolean,
    seekAvailable: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onScrub: (Float) -> Unit,
    onScrubEnd: (commit: Boolean) -> Unit,
) {
    val animateWave = playing && !scrubbing
    val heightFraction by animateFloatAsState(
        targetValue = if (animateWave) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (animateWave) 800 else 550,
            delayMillis = if (animateWave) 60 else 0,
            easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f),
        ),
        label = "ccSquigglyHeight",
    )
    var phaseOffsetPx by remember { mutableFloatStateOf(0f) }
    val waveLengthDp = 20.dp
    val wavePath = remember { Path() }

    LaunchedEffect(animateWave) {
        if (!animateWave) return@LaunchedEffect
        var lastNs = withFrameNanos { it }
        while (true) {
            withFrameNanos { nowNs ->
                val dtSec = ((nowNs - lastNs).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
                lastNs = nowNs
                phaseOffsetPx += dtSec
            }
        }
    }

    val gestureMod = if (seekAvailable) {
        Modifier.pointerInput(seekAvailable) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val pad = 6.dp.toPx()
                val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                fun fracAt(x: Float) = ((x - pad) / usable).coerceIn(0f, 1f)
                onScrub(fracAt(down.position.x))
                var committed = true
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull() ?: break
                    if (!change.pressed) {
                        committed = !change.isConsumed
                        if (committed) onScrub(fracAt(change.position.x))
                        change.consume()
                        break
                    }
                    change.consume()
                    onScrub(fracAt(change.position.x))
                }
                onScrubEnd(committed)
            }
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .height(36.dp)
            .then(gestureMod),
    ) {
        val pad = 6.dp.toPx()
        val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
        val centerY = size.height / 2f
        val strokePx = 3.dp.toPx()
        val waveLenPx = waveLengthDp.toPx()
        val amplitudePx = 1.6.dp.toPx() * heightFraction
        val phasePx = (phaseOffsetPx * 26.dp.toPx()) % waveLenPx

        val level = fraction.coerceIn(0f, 1f)
        val activeX = pad + trackW * level
        val transitionEnabled = !seekAvailable
        val waveEndpointFrac = if (transitionEnabled && level <= 0.6f) {
            0.2f + (0.6f - 0.2f) * (level / 0.6f)
        } else {
            level
        }
        val waveEndX = pad + trackW * waveEndpointFrac
        val transitionLen = waveLenPx * 1.5f

        fun ampAt(x: Float, sign: Float): Float {
            if (amplitudePx <= 0.01f) return 0f
            val distFromEnd = waveEndX - x
            val taper = when {
                distFromEnd <= 0f -> 0f
                distFromEnd >= transitionLen -> 1f
                else -> (1f - kotlin.math.cos((distFromEnd / transitionLen) * Math.PI.toFloat())) * 0.5f
            }
            return sign * amplitudePx * taper
        }

        val startX = pad - phasePx - waveLenPx / 2f
        val drawEndX = if (transitionEnabled) pad + trackW else activeX
        val halfWave = waveLenPx / 2f
        wavePath.reset()
        var sign = 1f
        var curX = startX
        var curY = centerY + ampAt(curX, sign)
        wavePath.moveTo(curX, curY)
        while (curX < drawEndX) {
            sign = -sign
            val nextX = curX + halfWave
            val midX = curX + halfWave / 2f
            val nextY = centerY + ampAt(nextX, sign)
            wavePath.cubicTo(midX, curY, midX, nextY, nextX, nextY)
            curX = nextX
            curY = nextY
        }

        val inactiveColor = color.copy(alpha = 0.30f)
        val clipPad = amplitudePx + strokePx
        clipRect(left = pad, top = centerY - clipPad, right = activeX, bottom = centerY + clipPad) {
            drawPath(wavePath, color = color, style = Stroke(width = strokePx, cap = StrokeCap.Round))
        }
        if (transitionEnabled) {
            clipRect(left = activeX, top = centerY - clipPad, right = pad + trackW, bottom = centerY + clipPad) {
                drawPath(wavePath, color = inactiveColor, style = Stroke(width = strokePx, cap = StrokeCap.Round))
            }
        } else {
            drawLine(
                color = inactiveColor,
                start = Offset(activeX, centerY),
                end = Offset(pad + trackW, centerY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        if (seekAvailable) {
            val thumbW = 4.dp.toPx()
            val thumbH = 16.dp.toPx()
            drawRoundRect(
                color = color,
                topLeft = Offset(activeX - thumbW / 2f, centerY - thumbH / 2f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f),
            )
        }
    }
}

// ---- footer --------------------------------------------------------------------------------

@Composable
private fun CcRoundButton(icon: ImageVector, description: String, accent: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "ccRoundBtnScale",
    )
    Box(
        Modifier
            .size(40.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(if (accent) scheme.primaryContainer else scheme.surfaceContainerHigh.copy(alpha = 0.72f))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (accent) scheme.onPrimaryContainer else scheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CcFooter(controller: ControlCenterController) {
    val scheme = MaterialTheme.colorScheme
    val activeCount = controller.activeApps.value.size
    Column(
        modifier = Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AnimatedVisibility(
            visible = activeCount > 0,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 },
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.78f))
                    .pointerInput(Unit) {
                        detectTapGestures {
                            controller.refreshActiveApps()
                            controller.showActiveAppsSheet.value = true
                        }
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(SpectraIcons.Memory, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    if (activeCount == 1) "1 app is active" else "$activeCount apps are active",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(SpectraIcons.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // User chip, like the stock footer.
            Row(
                Modifier
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.72f))
                    .pointerInput(Unit) {
                        detectTapGestures { controller.launch(Intent("android.settings.USER_SETTINGS")) }
                    }
                    .padding(start = 6.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(SpectraIcons.AccountCircle, null, tint = scheme.primary, modifier = Modifier.size(28.dp))
                Text("Owner", style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            CcRoundButton(SpectraIcons.Tune, "Spectra settings", accent = false) {
                controller.openSpectraSettings()
            }
            CcRoundButton(SpectraIcons.Settings, "Android settings", accent = false) {
                controller.launch(Intent(Settings.ACTION_SETTINGS))
            }
            CcRoundButton(SpectraIcons.PowerSettingsNew, "Power menu", accent = true) {
                controller.onTileClick(CcTiles.get(CcTiles.POWER)!!)
            }
        }
    }
}

@Composable
private fun CcActiveAppsSheet(
    visible: Boolean,
    apps: List<ActiveAppInfo>,
    onDismiss: () -> Unit,
    onStop: (String) -> Unit,
    onAppInfo: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        )
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = scheme.surfaceContainerLow,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .pointerInput(Unit) { detectTapGestures { /* consume */ } },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Spacer(
                            Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(scheme.onSurfaceVariant.copy(alpha = 0.4f))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                "Active apps",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${apps.size} running foreground ${if (apps.size == 1) "service" else "services"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(SpectraIcons.Close, contentDescription = trText("Close"))
                        }
                    }

                    if (apps.isEmpty()) {
                        Text(
                            "No active foreground services.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 20.dp),
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                        ) {
                            items(apps, key = { it.packageName }) { app ->
                                val iconBitmap by produceState<Bitmap?>(initialValue = null, key1 = app.packageName) {
                                    value = withContext(Dispatchers.IO) {
                                        runCatching {
                                            context.packageManager.getApplicationIcon(app.packageName).toBitmap(96, 96)
                                        }.getOrNull()
                                    }
                                }
                                val ramText = if (app.memoryKb > 0L) {
                                    String.format(Locale.US, "%.0f MB", app.memoryKb / 1024.0)
                                } else {
                                    "Active"
                                }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = scheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        if (iconBitmap != null) {
                                            Image(
                                                bitmap = iconBitmap!!.asImageBitmap(),
                                                contentDescription = null,
                                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)),
                                            )
                                        } else {
                                            Box(
                                                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(scheme.secondaryContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(SpectraIcons.Memory, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                app.appName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                ramText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = scheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = { onAppInfo(app.packageName) }, modifier = Modifier.size(34.dp)) {
                                            Icon(SpectraIcons.Info, contentDescription = trText("App info"), modifier = Modifier.size(18.dp))
                                        }
                                        FilledTonalButton(
                                            onClick = { onStop(app.packageName) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(),
                                            modifier = Modifier.height(34.dp),
                                        ) {
                                            Text("Stop", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CcGrabber(controller: ControlCenterController? = null) {
    val grabberMod = if (controller != null) {
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(controller) {
                detectTapGestures { controller.requestClose() }
            }
    } else {
        Modifier.fillMaxWidth()
    }
    Box(grabberMod, contentAlignment = Alignment.Center) {
        Spacer(
            Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
        )
    }
}


@Composable
private fun CcTileIcon(
    spec: CcTileSpec,
    on: Boolean,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sizePx = (32f * context.resources.displayMetrics.density).roundToInt()
    val bmp = remember(spec.id, on) { CcTileIconCache.load(context, spec.id, on, sizePx) }
    if (bmp != null) {
        Image(
            painter = remember(bmp) { BitmapPainter(bmp) },
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(tint),
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    } else {
        Icon(
            imageVector = if (on) spec.icon else spec.iconOff,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier,
        )
    }
}
