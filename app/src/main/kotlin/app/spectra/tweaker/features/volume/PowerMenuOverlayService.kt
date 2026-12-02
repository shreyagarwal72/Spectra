// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume

import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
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
import app.spectra.tweaker.services.SpectraAccessibilityService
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

class PowerMenuOverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        scope.launch { showPowerMenu() }
        return START_NOT_STICKY
    }

    private suspend fun showPowerMenu() {
        if (composeView != null) return
        val useDynamic = AppPreferences.get(AppPreferences.VOLUME_USE_DYNAMIC_COLOR, true).first()
        val customHex = AppPreferences.get(AppPreferences.VOLUME_COLOR, "#D0BCFF").first()
        val opacity = AppPreferences.get(AppPreferences.VOLUME_OPACITY, 0.92f).first()

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@PowerMenuOverlayService)
            setViewTreeSavedStateRegistryOwner(this@PowerMenuOverlayService)
            setContent {
                SpectraExpressiveTheme(
                    dynamicColor = useDynamic,
                    customPrimaryHex = if (useDynamic) "" else customHex,
                ) {
                    Android17PowerMenu(opacity = opacity)
                }
            }
        }
        composeView = view

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            applyBlurBehind(windowManager, (24 * resources.displayMetrics.density).toInt())
        }

        try {
            windowManager?.addView(view, params)
        } catch (e: Exception) {
            e.printStackTrace()
            composeView = null
            stopSelf()
        }
    }

    @Composable
    private fun Android17PowerMenu(opacity: Float) {
        // Spring scale-in when it opens, fade-out when it closes.
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }
        val scale by animateFloatAsState(
            targetValue = if (visible) 1f else 0.85f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "power_scale",
        )
        val fade by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(durationMillis = FADE_MS),
            label = "power_fade",
        )
        val close: () -> Unit = {
            visible = false
            scope.launch {
                delay(FADE_MS.toLong())
                dismiss()
            }
        }
        val actionClose: (PowerAction) -> Unit = { action ->
            performAction(action)
            close()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(fade)
                .background(Color.Black.copy(alpha = 0.35f))
                .pointerInput(Unit) { detectTapGestures { close() } },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(36.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = opacity.coerceIn(0.7f, 0.95f)),
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .scale(scale)
                    .pointerInput(Unit) { detectTapGestures { /* consume */ } },
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        PowerActionTile(
                            label = "Emergency",
                            icon = Icons.Rounded.Emergency,
                            containerColor = Color(0xFFE85D4A),
                            iconTint = Color.White,
                            onClick = { actionClose(PowerAction.EMERGENCY) },
                        )
                        PowerActionTile(
                            label = "Lockdown",
                            icon = Icons.Rounded.Lock,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            onClick = { actionClose(PowerAction.LOCKDOWN) },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        PowerActionTile(
                            label = "Power off",
                            icon = Icons.Rounded.PowerSettingsNew,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            onClick = { actionClose(PowerAction.POWER_OFF) },
                        )
                        PowerActionTile(
                            label = "Restart",
                            icon = Icons.Rounded.Refresh,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            onClick = { actionClose(PowerAction.RESTART) },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun PowerActionTile(
        label: String,
        icon: ImageVector,
        containerColor: Color,
        iconTint: Color,
        onClick: () -> Unit,
    ) {
        val view = LocalView.current
        Column(
            modifier = Modifier.width(84.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(containerColor)
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onClick()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(30.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }

    private enum class PowerAction { EMERGENCY, LOCKDOWN, POWER_OFF, RESTART }

    /**
     * Runs on its own scope so the work survives this service stopping right after the tap.
     * Shizuku first, root only when Shizuku is not available, and a short toast when nothing
     * can do the job (never a silent failure).
     */
    private fun performAction(action: PowerAction) {
        val appContext = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val missing: String? = when (action) {
                PowerAction.EMERGENCY -> openEmergencyDialer(appContext)
                PowerAction.LOCKDOWN -> runLockdown()
                PowerAction.POWER_OFF -> runPrivileged("reboot -p", "Power off needs Shizuku (start it and grant access) or root")
                PowerAction.RESTART -> runPrivileged("svc power reboot", "Restart needs Shizuku (start it and grant access) or root")
            }
            if (missing != null) toast(appContext, missing)
        }
    }

    /** Returns null on success, or the text for the toast. */
    private fun runPrivileged(command: String, missingText: String): String? {
        if (ShizukuManager.isReady()) {
            if (ShizukuProcessHelper.runCommand(command)) return null
        } else if (runRoot(command)) {
            return null
        }
        return missingText
    }

    private fun runLockdown(): String? {
        if (ShizukuManager.isReady() && ShizukuProcessHelper.runCommand("input keyevent 26")) return null
        if (!ShizukuManager.isReady() && runRoot("input keyevent 26")) return null
        val service = SpectraAccessibilityService.instance
        if (service != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
        ) return null
        return "Lockdown needs the Spectra accessibility service, Shizuku or root"
    }

    private fun runRoot(command: String): Boolean = try {
        val process = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
        process.waitFor() == 0
    } catch (_: Exception) {
        false
    }

    private fun openEmergencyDialer(context: android.content.Context): String? {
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

    private fun toast(context: android.content.Context, text: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(context, text, Toast.LENGTH_LONG).show() }
    }

    private fun dismiss() {
        composeView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        composeView = null
        stopSelf()
    }

    override fun onDestroy() {
        composeView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        composeView = null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private companion object {
        const val FADE_MS = 180
    }
}
