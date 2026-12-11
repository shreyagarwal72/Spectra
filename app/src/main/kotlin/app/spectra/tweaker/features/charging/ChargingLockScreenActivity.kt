// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.charging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

/**
 * The charging animation on the lock screen. An app overlay window cannot be drawn above the keyguard,
 * but an activity with showWhenLocked can (same approach as the fake call and fake shutdown screens).
 *
 * It never dismisses the keyguard. It closes on tap, back, unplugging, screen off, unlock, or after the
 * configured duration (0 = until one of the others happens).
 */
class ChargingLockScreenActivity : ComponentActivity() {

    private val visible = mutableStateOf(true)
    private var closing = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            closeNow()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
        )
        enableEdgeToEdge()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = dismiss()
        })

        setContent {
            val config by produceState<ChargingOverlayConfig?>(initialValue = null) {
                value = loadChargingOverlayConfig()
            }
            val live by remember { ChargingBatteryReader.flow(applicationContext) }
                .collectAsState(initial = ChargingBatteryReader.snapshot(applicationContext))
            val uiState = rememberUpdatedState(live.copy(charging = true))

            config?.let { cfg ->
                LaunchedEffect(cfg) {
                    if (cfg.durationSec > 0) {
                        delay(cfg.durationSec * 1000L)
                        dismiss()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures(onTap = { dismiss() }) },
                    contentAlignment = if (cfg.style.compact) Alignment.TopCenter else Alignment.Center,
                ) {
                    ChargingOverlayRoot(
                        config = cfg,
                        visible = visible,
                        uiState = uiState,
                        onDismiss = { dismiss() },
                        modifier = if (cfg.style.compact) Modifier.statusBarsPadding().padding(top = 12.dp) else Modifier,
                    )
                }
            }
        }
    }

    /** Plays the exit animation, then closes. */
    private fun dismiss() {
        if (closing) return
        closing = true
        visible.value = false
        window.decorView.postDelayed({ finishAndRemoveTask() }, 300L)
    }

    private fun closeNow() {
        if (closing) return
        closing = true
        finishAndRemoveTask()
    }

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Exception) { }
        if (current === this) current = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var current: ChargingLockScreenActivity? = null

        val isShowing: Boolean get() = current != null

        fun intent(context: Context): Intent =
            Intent(context.applicationContext, ChargingLockScreenActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
