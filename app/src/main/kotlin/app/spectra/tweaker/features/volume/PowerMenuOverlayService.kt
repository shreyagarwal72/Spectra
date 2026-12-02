// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .pointerInput(Unit) {
                    detectTapGestures { dismiss() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = opacity.coerceAtLeast(0.92f)),
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { /* consume */ } },
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        PowerActionTile(
                            label = "Emergency",
                            icon = Icons.Rounded.Emergency,
                            containerColor = Color(0xFFE85D4A),
                            iconTint = Color.White,
                            onClick = {
                                val dial = Intent("com.android.phone.EmergencyDialer.DIAL")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { startActivity(dial) }
                                dismiss()
                            },
                        )
                        PowerActionTile(
                            label = "Lockdown",
                            icon = Icons.Rounded.Lock,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                runCatching { Runtime.getRuntime().exec(arrayOf("su", "-c", "input keyevent 26")) }
                                dismiss()
                            },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        PowerActionTile(
                            label = "Power off",
                            icon = Icons.Rounded.PowerSettingsNew,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                runCatching { Runtime.getRuntime().exec(arrayOf("su", "-c", "svc power shutdown")) }
                                dismiss()
                            },
                        )
                        PowerActionTile(
                            label = "Restart",
                            icon = Icons.Rounded.Refresh,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                runCatching { Runtime.getRuntime().exec(arrayOf("su", "-c", "svc power reboot")) }
                                dismiss()
                            },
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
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
}
