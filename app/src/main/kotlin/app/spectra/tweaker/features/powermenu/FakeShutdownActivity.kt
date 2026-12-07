// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import app.spectra.tweaker.features.intruder.IntruderAdminReceiver
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.delay

/**
 * The fake power-off screen. Shows "Powering off…" for a moment, then goes black and dim, silences
 * the phone and (when device admin is active) locks it. Waking the phone shows this black screen
 * again instead of the lock screen, so it looks switched off while the guards keep running.
 *
 * Exit: tap five times, then authenticate with biometrics or the screen lock.
 */
class FakeShutdownActivity : FragmentActivity() {

    companion object {
        private const val TAPS_TO_EXIT = 5
        private const val TAP_WINDOW_MS = 4_000L
        private var current: FakeShutdownActivity? = null

        fun finishActive() {
            current?.finishAndRemoveTask()
        }
    }

    private var poweredOff by mutableStateOf(false)
    private var lastTapAt = 0L
    private var taps by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        val resumed = FakeShutdownOverlay.active
        FakeShutdownOverlay.active = true
        poweredOff = resumed && savedInstanceState == null && alreadyOff

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        setContent {
            SpectraExpressiveTheme {
                LaunchedEffect(Unit) {
                    if (!poweredOff) {
                        delay(2500L)
                        goBlack()
                    } else {
                        applyBlack()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .pointerInput(Unit) { detectTapGestures(onTap = { onTapped() }) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (!poweredOff) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(Modifier.size(40.dp), color = Color.White, strokeWidth = 3.dp)
                            Spacer(Modifier.height(16.dp))
                            Text("Powering off…", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                    }
                }
            }
        }
    }

    private val alreadyOff get() = getSharedPreferences("spectra_fake_shutdown", MODE_PRIVATE).getBoolean("black", false)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        hideSystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun goBlack() {
        poweredOff = true
        getSharedPreferences("spectra_fake_shutdown", MODE_PRIVATE).edit().putBoolean("black", true).apply()
        FakeShutdownOverlay.muteAudio(applicationContext)
        vibrate()
        applyBlack()
        lockDevice()
    }

    private fun applyBlack() {
        window.attributes = window.attributes.also { it.screenBrightness = 0f }
        // Let the screen time out naturally so the phone really looks off.
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun vibrate() {
        runCatching {
            val v = getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createOneShot(600L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    /** With device admin, lock now so the next wake-up lands on this black screen, as on a real power-off. */
    private fun lockDevice() {
        runCatching {
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            if (dpm.isAdminActive(ComponentName(this, IntruderAdminReceiver::class.java))) dpm.lockNow()
        }
    }

    private fun onTapped() {
        val now = System.currentTimeMillis()
        taps = if (now - lastTapAt > TAP_WINDOW_MS) 1 else taps + 1
        lastTapAt = now
        if (taps >= TAPS_TO_EXIT) {
            taps = 0
            requestExit()
        }
    }

    private fun requestExit() {
        val auth = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        // Without any screen lock there is nothing to ask for; don't trap the owner.
        if (BiometricManager.from(this).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) {
            exitFake()
            return
        }
        if (FakeShutdownOverlay.authInFlight) return
        FakeShutdownOverlay.authInFlight = true
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    FakeShutdownOverlay.authInFlight = false
                    exitFake()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    FakeShutdownOverlay.authInFlight = false
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Exit Fake Shutdown")
            .setAllowedAuthenticators(auth)
            .build()
        runCatching { prompt.authenticate(info) }.onFailure { FakeShutdownOverlay.authInFlight = false }
    }

    private fun exitFake() {
        getSharedPreferences("spectra_fake_shutdown", MODE_PRIVATE).edit().putBoolean("black", false).apply()
        FakeShutdownOverlay.dismiss(applicationContext)
    }

    override fun onDestroy() {
        if (current === this) current = null
        // Destroyed by something other than an authenticated exit (e.g. low-memory kill) leaves
        // `active` true on purpose: the accessibility service then brings the screen back.
        super.onDestroy()
    }
}
