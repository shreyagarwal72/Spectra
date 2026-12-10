// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import app.spectra.tweaker.utils.Sfx
import app.spectra.tweaker.utils.SpectraSounds
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the menu card can do. Power off and Restart ask for confirmation first. */
enum class PowerAction { EMERGENCY, POWER_OFF, RESTART, LOCK }

/** Look of the menu, read from settings by whoever shows it. */
class PowerMenuStyle(
    val blurDp: Float,
    val dim: Float,
    val useDynamicColor: Boolean,
    val customHex: String,
)

/**
 * The power menu window. It is host-agnostic: the accessibility service shows it as a
 * TYPE_ACCESSIBILITY_OVERLAY (also works above the lock screen), the overlay service as a
 * TYPE_APPLICATION_OVERLAY.
 *
 * Closing: Back key, tap outside the card, or Cancel/action buttons.
 *
 * @param openSystemMenu opens the original system power menu without it being intercepted again;
 * returns null on success or a message to show when it could not be done.
 */
class PowerMenuController(
    private val context: Context,
    private val windowType: Int,
    private val openSystemMenu: () -> String?,
    private val onClosed: () -> Unit,
) : LifecycleOwner, SavedStateRegistryOwner {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var root: KeyRoot? = null
    private var backdropBitmap: Bitmap? = null
    private val closeTick = mutableIntStateOf(0)

    val isShowing: Boolean get() = root != null

    /** Asks the menu to fade out and remove itself (safe to call at any time). */
    fun requestClose() {
        if (root != null) closeTick.intValue = closeTick.intValue + 1
    }

    /** Returns false if the window could not be added (message already shown). */
    fun show(backdrop: PowerMenuBackdrop.Result, style: PowerMenuStyle): Boolean {
        if (root != null) return true
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        backdropBitmap = backdrop.bitmap
        val container = KeyRoot(context).apply {
            setViewTreeLifecycleOwner(this@PowerMenuController)
            setViewTreeSavedStateRegistryOwner(this@PowerMenuController)
            onBack = { requestClose() }
            isFocusableInTouchMode = true
        }
        val compose = ComposeView(context).apply {
            setContent {
                SpectraExpressiveTheme(
                    dynamicColor = style.useDynamicColor,
                    customPrimaryHex = if (style.useDynamicColor) "" else style.customHex,
                ) {
                    PowerMenuContent(backdrop, style)
                }
            }
        }
        container.addView(compose, FrameLayout.LayoutParams(-1, -1))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            // Focusable on purpose so the Back key reaches the menu.
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            if (backdrop.kind == PowerMenuBackdrop.Kind.NATIVE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                blurBehindRadius = (style.blurDp * context.resources.displayMetrics.density).toInt()
            }
        }

        return try {
            windowManager.addView(container, params)
            root = container
            container.post { container.requestFocus() }
            true
        } catch (e: Exception) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            scope.cancel()
            backdropBitmap?.recycle(); backdropBitmap = null
            toast(context, "Could not show the power menu: ${e.message ?: "window was refused"}")
            false
        }
    }

    fun dismiss() {
        val r = root ?: return
        root = null
        try { windowManager.removeView(r) } catch (_: Exception) {}
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        scope.cancel()
        backdropBitmap?.recycle(); backdropBitmap = null
        onClosed()
    }

    private class KeyRoot(context: Context) : FrameLayout(context) {
        var onBack: (() -> Unit)? = null
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBack?.invoke()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    // ---- UI ------------------------------------------------------------------------------------

    @Composable
    private fun PowerMenuContent(backdrop: PowerMenuBackdrop.Result, style: PowerMenuStyle) {
        var visible by remember { mutableStateOf(false) }
        var confirm by remember { mutableStateOf<PowerAction?>(null) }
        LaunchedEffect(Unit) { visible = true }
        val scale by animateFloatAsState(
            targetValue = if (visible) 1f else 0.85f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "power_scale",
        )
        val translateY by animateDpAsState(
            targetValue = if (visible) 0.dp else 9.dp,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "power_translate",
        )
        val fade by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(durationMillis = FADE_MS),
            label = "power_fade",
        )
        val close: () -> Unit = {
            if (visible) {
                visible = false
                scope.launch {
                    delay(FADE_MS.toLong())
                    dismiss()
                }
            }
        }
        LaunchedEffect(closeTick.intValue) {
            if (closeTick.intValue > 0) {
                // Back on the confirmation step goes back to the menu; Back on the menu closes it.
                if (confirm != null) confirm = null else close()
            }
        }

        val solidDim = backdrop.kind == PowerMenuBackdrop.Kind.SOLID
        val dimAlpha = if (solidDim) maxOf(style.dim, 0.88f) else style.dim
        val surfaceScheme = MaterialTheme.colorScheme

        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(fade)
                .pointerInput(Unit) { detectTapGestures { close() } },
            contentAlignment = Alignment.Center,
        ) {
            val bmp = backdrop.bitmap
            if (backdrop.kind == PowerMenuBackdrop.Kind.SHOT && bmp != null) {
                val image = remember(bmp) { bmp.asImageBitmap() }
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { scaleX = 1.08f; scaleY = 1.08f }
                        .blur(style.blurDp.dp, BlurredEdgeTreatment.Unbounded),
                )
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 0.95f))))

            Surface(
                shape = RoundedCornerShape(40.dp),
                color = surfaceScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                tonalElevation = 8.dp,
                shadowElevation = 16.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    surfaceScheme.outlineVariant.copy(alpha = 0.28f),
                ),
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationY = translateY.toPx()
                    }
                    .animateContentSize(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
                    .pointerInput(Unit) { detectTapGestures { /* consume taps on the card */ } },
            ) {
                AnimatedContent(
                    targetState = confirm,
                    transitionSpec = {
                        (fadeIn(tween(200, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) +
                            scaleIn(initialScale = 0.93f, animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)))
                            .togetherWith(
                                fadeOut(tween(130)) + scaleOut(targetScale = 0.93f),
                            )
                    },
                    label = "power_confirm_transition",
                ) { pending ->
                    if (pending == null) {
                        MainCard(
                            visible = visible,
                            onAction = { action ->
                                if (action == PowerAction.EMERGENCY || action == PowerAction.LOCK) {
                                    runAction(action)
                                    close()
                                } else confirm = action
                            },
                            onSystemMenu = {
                                close()
                                // Not on [scope]: it is cancelled when this menu is dismissed.
                                val app = context.applicationContext
                                val open = openSystemMenu
                                Handler(Looper.getMainLooper()).postDelayed({
                                    open()?.let { toast(app, it) }
                                }, FADE_MS.toLong() + 80)
                            },
                        )
                    } else {
                        ConfirmCard(
                            action = pending,
                            onCancel = { confirm = null },
                            onConfirm = {
                                runAction(pending)
                                close()
                            },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun MainCard(visible: Boolean, onAction: (PowerAction) -> Unit, onSystemMenu: () -> Unit) {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier.padding(horizontal = 26.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                PowerActionTile(
                    label = "Power off",
                    icon = Icons.Rounded.PowerSettingsNew,
                    containerColor = scheme.surfaceContainerHighest,
                    iconTint = scheme.onSurface,
                    visible = visible,
                    staggerDelayMs = 0,
                    onClick = { onAction(PowerAction.POWER_OFF) },
                )
                PowerActionTile(
                    label = "Restart",
                    icon = Icons.Rounded.Refresh,
                    containerColor = scheme.surfaceContainerHighest,
                    iconTint = scheme.onSurface,
                    visible = visible,
                    staggerDelayMs = 35,
                    onClick = { onAction(PowerAction.RESTART) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                PowerActionTile(
                    label = "Emergency",
                    icon = Icons.Rounded.Emergency,
                    containerColor = scheme.errorContainer,
                    iconTint = scheme.onErrorContainer,
                    visible = visible,
                    staggerDelayMs = 70,
                    onClick = { onAction(PowerAction.EMERGENCY) },
                )
                PowerActionTile(
                    label = "Lock",
                    icon = Icons.Rounded.Lock,
                    containerColor = scheme.surfaceContainerHighest,
                    iconTint = scheme.onSurface,
                    visible = visible,
                    staggerDelayMs = 105,
                    onClick = { onAction(PowerAction.LOCK) },
                )
            }
            Surface(
                shape = CircleShape,
                color = scheme.secondaryContainer.copy(alpha = 0.72f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onSystemMenu),
            ) {
                Text(
                    "System power menu",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }

    @Composable
    private fun ConfirmCard(action: PowerAction, onCancel: () -> Unit, onConfirm: () -> Unit) {
        val title = if (action == PowerAction.POWER_OFF) "Power off?" else "Restart?"
        val body = if (action == PowerAction.POWER_OFF) "Your phone will shut down." else "Your phone will restart now."
        val confirmLabel = if (action == PowerAction.POWER_OFF) "Power off" else "Restart"
        val confirmIcon = if (action == PowerAction.POWER_OFF) Icons.Rounded.PowerSettingsNew else Icons.Rounded.Refresh
        val badgeBg = if (action == PowerAction.POWER_OFF) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
        val badgeFg = if (action == PowerAction.POWER_OFF) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
        Column(
            modifier = Modifier.padding(28.dp).width(264.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(confirmIcon, contentDescription = null, tint = badgeFg, modifier = Modifier.size(28.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PetalTonalButton(onClick = onCancel, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
                Button(onClick = onConfirm, modifier = Modifier.weight(1f).height(48.dp)) { Text(confirmLabel, maxLines = 1) }
            }
        }
    }

    @Composable
    private fun PowerActionTile(
        label: String,
        icon: ImageVector,
        containerColor: Color,
        iconTint: Color,
        visible: Boolean,
        staggerDelayMs: Int,
        onClick: () -> Unit,
    ) {
        val view = LocalView.current
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val enterScale by animateFloatAsState(
            targetValue = if (visible) 1f else 0.84f,
            animationSpec = tween(durationMillis = 220, delayMillis = staggerDelayMs, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
            label = "power_enter_scale",
        )
        val enterAlpha by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(durationMillis = 180, delayMillis = staggerDelayMs),
            label = "power_enter_alpha",
        )
        val tileScale by animateFloatAsState(
            targetValue = if (pressed) 0.91f else 1f,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
            label = "power_tile_scale",
        )
        val tileCorner by animateDpAsState(
            targetValue = if (pressed) 22.dp else 44.dp,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
            label = "power_tile_corner",
        )
        Column(
            modifier = Modifier
                .width(96.dp)
                .graphicsLayer {
                    val s = enterScale
                    scaleX = s
                    scaleY = s
                    alpha = enterAlpha
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .graphicsLayer { scaleX = tileScale; scaleY = tileScale }
                    .clip(RoundedCornerShape(tileCorner))
                    .background(containerColor)
                    .clickable(interactionSource = interaction, indication = null) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        SpectraSounds.play(Sfx.CLICK)
                        onClick()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(32.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.basicMarquee(iterations = 1),
            )
        }
    }

    private fun runAction(action: PowerAction) = PowerActions.run(context.applicationContext, action)

    companion object {
        private const val FADE_MS = 180

        fun toast(context: Context, text: String) {
            val app = context.applicationContext
            Handler(Looper.getMainLooper()).post { SpectraSounds.toastText(app, text, Toast.LENGTH_LONG).show() }
        }
    }
}

/**
 * Power off, restart and emergency. Runs on its own scope so the work survives the menu closing.
 * Shizuku first, root when Shizuku is not ready, and a toast saying what is missing when neither
 * can do it (never a silent failure).
 */
object PowerActions {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun run(context: Context, action: PowerAction) {
        scope.launch {
            val problem: String? = when (action) {
                PowerAction.EMERGENCY -> openEmergencyDialer(context)
                PowerAction.LOCK -> privileged(
                    listOf("input keyevent 223"),
                    "Lock needs Shizuku (start it and grant access) or root",
                )
                PowerAction.POWER_OFF -> {
                    val routeToFake = runCatching {
                        AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_ENABLED, false).first() &&
                            AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_ROUTE_POWER_MENU, false).first()
                    }.getOrDefault(false)
                    if (routeToFake) {
                        val style = runCatching { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_STYLE, "pixel").first() }.getOrDefault("pixel")
                        val maxMin = runCatching { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_MAX_DURATION_MIN, 60).first() }.getOrDefault(60)
                        val charging = runCatching { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_CHARGING_UI, true).first() }.getOrDefault(true)
                        Handler(Looper.getMainLooper()).post {
                            FakeShutdownOverlay.show(
                                context = context,
                                testMode = false,
                                maxDurationMin = maxMin,
                                style = style,
                                chargingUi = charging,
                            )
                        }
                        null
                    } else {
                        privileged(
                            listOf("reboot -p", "svc power shutdown"),
                            "Power off needs Shizuku (start it and grant access) or root",
                        )
                    }
                }
                PowerAction.RESTART -> privileged(
                    listOf("svc power reboot", "reboot"),
                    "Restart needs Shizuku (start it and grant access) or root",
                )
            }
            if (problem != null) PowerMenuController.toast(context, problem)
        }
    }

    /** Null on success, otherwise the text for the toast. Tries each command until one works. */
    private fun privileged(commands: List<String>, missingText: String): String? {
        val shizuku = ShizukuManager.isReady()
        if (!shizuku && !PowerMenuTrigger.hasRoot()) return missingText
        var last = ""
        for (cmd in commands) {
            if (shizuku) {
                val (code, _, err) = ShizukuProcessHelper.runCommandDetailed(cmd)
                if (code == 0) return null
                last = err
            } else {
                try {
                    val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
                    if (p.waitFor() == 0) return null
                    last = p.errorStream.bufferedReader().readText().trim()
                } catch (e: Exception) {
                    last = e.message ?: ""
                }
            }
        }
        return "The phone did not accept the command${if (last.isNotBlank()) ": $last" else ""}"
    }

    private fun openEmergencyDialer(context: Context): String? {
        val emergency = Intent("com.android.phone.EmergencyDialer.DIAL").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(emergency)
            return null
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
        return try {
            context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            null
        } catch (_: Exception) {
            "No dialer app found to open the emergency dialer"
        }
    }
}
