// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.intruder.FailedUnlockTracker
import app.spectra.tweaker.features.intruder.IntruderAdminReceiver
import app.spectra.tweaker.features.intruder.IntruderService
import app.spectra.tweaker.features.sos.EmergencySosManager
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The fake power-off screen. Shows a configurable power-off animation, then goes black and dim,
 * silences the phone (DND + ringer + streams) and locks it via [SpectraAccessibilityService].
 * Waking the phone shows this black screen again instead of the lock screen, so it looks
 * switched off while the anti-theft guards keep running.
 *
 * Exit: tap five times, then authenticate with the Spectra PIN (with optional duress PIN) or
 * biometrics / screen lock.
 */
class FakeShutdownActivity : FragmentActivity() {

    companion object {
        private const val TAPS_TO_EXIT = 5
        private const val TAP_WINDOW_MS = 4_000L
        private const val WRONG_PIN_THRESHOLD = 3
        private var current: FakeShutdownActivity? = null

        fun finishActive() {
            current?.finishAndRemoveTask()
        }
    }

    private var poweredOff by mutableStateOf(false)
    private var shuttingDown by mutableStateOf(false)
    private var showPinPad by mutableStateOf(false)
    private var pinInput by mutableStateOf("")
    private var pinError by mutableStateOf<String?>(null)
    private var wrongAttempts = 0
    private var lastTapAt = 0L
    private var taps by mutableIntStateOf(0)

    private var style by mutableStateOf("pixel")
    private var allowAlarms by mutableStateOf(true)
    private var chargingUiEnabled by mutableStateOf(true)
    private var isCharging by mutableStateOf(false)
    private var batteryPct by mutableIntStateOf(0)
    private var testMode by mutableStateOf(false)
    private var configuredPin by mutableStateOf("")
    private var duressPin by mutableStateOf("")
    private var biometricExit by mutableStateOf(true)
    private var intruderOnFail by mutableStateOf(true)

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateBattery(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SECURE,
        )
        hideSystemBars()

        val resumed = FakeShutdownOverlay.isActive(this) && FakeShutdownOverlay.isBlack(this)
        testMode = intent?.getBooleanExtra(FakeShutdownOverlay.EXTRA_TEST_MODE, false) == true ||
            FakeShutdownOverlay.isTestMode(this)
        intent?.getStringExtra(FakeShutdownOverlay.EXTRA_STYLE)?.takeIf { it.isNotBlank() }?.let { style = it }
        if (intent?.hasExtra(FakeShutdownOverlay.EXTRA_CHARGING_UI) == true) {
            chargingUiEnabled = intent.getBooleanExtra(FakeShutdownOverlay.EXTRA_CHARGING_UI, true)
        }
        poweredOff = resumed && savedInstanceState == null
        shuttingDown = false

        lifecycleScope.launch {
            if (intent?.getStringExtra(FakeShutdownOverlay.EXTRA_STYLE).isNullOrBlank()) {
                style = AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_STYLE, "hammer").first()
            }
            allowAlarms = AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_ALLOW_ALARMS, true).first()
            if (intent?.hasExtra(FakeShutdownOverlay.EXTRA_CHARGING_UI) != true) {
                chargingUiEnabled = AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_CHARGING_UI, true).first()
            }
            configuredPin = AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_PIN, "").first()
            duressPin = AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_DURESS_PIN, "").first()
            biometricExit = AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_BIOMETRIC_EXIT, true).first()
            intruderOnFail = AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_INTRUDER_ON_FAIL, true).first()
        }

        val batterySticky = registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        updateBattery(batterySticky)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        setContent {
            SpectraExpressiveTheme {
                LaunchedEffect(poweredOff, shuttingDown) {
                    if (poweredOff) {
                        applyBlack()
                    } else if (shuttingDown) {
                        delay(2500L)
                        goBlack()
                    }
                }

                // Auto-hide the PIN pad after 20s of inactivity so a thief can't leave it open.
                LaunchedEffect(showPinPad, pinInput) {
                    if (showPinPad) {
                        delay(20_000L)
                        closePinPad()
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .pointerInput(showPinPad, poweredOff) {
                            if (!showPinPad && poweredOff) detectTapGestures(onTap = { onTapped() })
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        showPinPad -> PinExitOverlay(
                            pin = pinInput,
                            error = pinError,
                            showBiometric = biometricExit && canUseBiometric(),
                            onDigit = { onPinDigit(it) },
                            onBackspace = {
                                if (pinInput.isNotEmpty()) {
                                    pinInput = pinInput.dropLast(1)
                                    pinError = null
                                }
                            },
                            onCancel = { closePinPad() },
                            onBiometric = {
                                closePinPad()
                                launchBiometricPrompt()
                            },
                        )
                        !poweredOff && !shuttingDown -> HammerPowerOffPrompt(
                            testMode = testMode,
                            onConfirmPowerOff = { shuttingDown = true },
                        )
                        !poweredOff && shuttingDown -> PoweringOffAnimation(style = style, testMode = testMode)
                        chargingUiEnabled && isCharging -> ChargingDeadPhoneIndicator(batteryPct)
                    }
                }
            }
        }
    }

    private fun updateBattery(intent: Intent?) {
        if (intent == null) return
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        isCharging = plugged != 0
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        if (level >= 0) batteryPct = (level * 100) / scale
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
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
        FakeShutdownOverlay.markBlack(applicationContext, true)
        FakeShutdownOverlay.muteAudio(applicationContext, allowAlarms = allowAlarms)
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
            val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
            v?.vibrate(VibrationEffect.createOneShot(1200L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    /**
     * Locks immediately using AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN (needs no Device Admin
     * force-lock policy). Falls back to DevicePolicyManager.lockNow() if an admin with force-lock
     * happens to be active.
     */
    private fun lockDevice() {
        val lockedByA11y = SpectraAccessibilityService.instance?.lockScreenNow() == true
        if (lockedByA11y) return
        runCatching {
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            if (dpm.isAdminActive(ComponentName(this, IntruderAdminReceiver::class.java))) {
                dpm.lockNow()
            }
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
        if (configuredPin.isNotBlank()) {
            FakeShutdownOverlay.authInFlight = true
            pinInput = ""
            pinError = null
            showPinPad = true
            return
        }
        if (!biometricExit || !canUseBiometric()) {
            exitFake()
            return
        }
        launchBiometricPrompt()
    }

    private fun closePinPad() {
        showPinPad = false
        pinInput = ""
        pinError = null
        FakeShutdownOverlay.authInFlight = false
    }

    private fun onPinDigit(digit: String) {
        if (pinInput.length >= 12) return
        pinError = null
        pinInput += digit
        val targetLen = configuredPin.length.coerceAtLeast(4)
        if (duressPin.isNotBlank() && pinInput == duressPin && !configuredPin.startsWith(duressPin)) {
            closePinPad()
            EmergencySosManager.triggerSos(
                applicationContext,
                auto = true,
                reason = "Duress PIN entered in Fake Shutdown",
            )
            exitFake()
            return
        }
        if (pinInput == configuredPin) {
            wrongAttempts = 0
            closePinPad()
            exitFake()
            return
        }
        if (pinInput.length >= targetLen && (duressPin.isBlank() || pinInput.length >= duressPin.length)) {
            wrongAttempts++
            pinInput = ""
            pinError = "Incorrect PIN"
            if (intruderOnFail && wrongAttempts >= WRONG_PIN_THRESHOLD) {
                wrongAttempts = 0
                runCatching {
                    IntruderService.onFailedUnlock(applicationContext)
                    FailedUnlockTracker.recordFailure(applicationContext)
                }
            }
        }
    }

    private fun canUseBiometric(): Boolean {
        val auth = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return BiometricManager.from(this).canAuthenticate(auth) == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun launchBiometricPrompt() {
        val auth = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (!canUseBiometric()) {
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
            .setTitle(trText("Exit Fake Shutdown"))
            .setAllowedAuthenticators(auth)
            .build()
        runCatching { prompt.authenticate(info) }.onFailure { FakeShutdownOverlay.authInFlight = false }
    }

    private fun exitFake() {
        FakeShutdownOverlay.dismiss(applicationContext)
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(batteryReceiver) }
        if (current === this) current = null
        // Destroyed by something other than an authenticated exit leaves persisted state active
        // so the accessibility service restores the black screen.
        super.onDestroy()
    }
}

@Composable
private fun HammerPowerOffPrompt(
    testMode: Boolean,
    onConfirmPowerOff: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onConfirmPowerOff),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SpectraIcons.PowerSettingsNew,
                    contentDescription = trText("Power off"),
                    tint = Color.White,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Power off",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tap again to turn off your phone",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 16.sp,
            )
            if (testMode) {
                Spacer(Modifier.height(24.dp))
                Text(
                    "Test mode · auto-exits in 3 min",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.45f),
                )
            }
        }
    }
}

@Composable
private fun PoweringOffAnimation(style: String, testMode: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (style) {
            "minimal" -> {
                Text(
                    "Powering off…",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            "samsung" -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(44.dp),
                    color = Color.White.copy(alpha = 0.9f),
                    trackColor = Color.White.copy(alpha = 0.15f),
                    strokeWidth = 3.dp,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    "Powering off",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
            }
            "battery_died" -> {
                EmptyBatteryIcon(modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(14.dp))
                Text(
                    "0% · Shutting down…",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFE57373),
                )
            }
            else -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(40.dp),
                    color = Color.White,
                    strokeWidth = 3.dp,
                )
                Spacer(Modifier.height(16.dp))
                Text("Powering off…", style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
        }
        if (testMode) {
            Spacer(Modifier.height(24.dp))
            Text(
                "Test mode · auto-exits in 3 min",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.45f),
            )
        }
    }
}

@Composable
private fun EmptyBatteryIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val capW = w * 0.34f
        val capH = h * 0.08f
        drawRoundRect(
            color = Color(0xFFBDBDBD),
            topLeft = Offset((w - capW) / 2f, 0f),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(4f, 4f),
        )
        val bodyTop = capH + 4f
        val bodyW = w * 0.54f
        val bodyLeft = (w - bodyW) / 2f
        val bodyH = h - bodyTop
        drawRoundRect(
            color = Color(0xFFBDBDBD),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(10f, 10f),
            style = Stroke(width = 4f),
        )
        val barH = bodyH * 0.14f
        drawRoundRect(
            color = Color(0xFFE53935),
            topLeft = Offset(bodyLeft + 8f, bodyTop + bodyH - barH - 8f),
            size = Size(bodyW - 16f, barH),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }
}

@Composable
private fun ChargingDeadPhoneIndicator(percent: Int) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = SpectraIcons.BatteryChargingFull,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.28f),
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "$percent%",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White.copy(alpha = 0.32f),
        )
    }
}

@Composable
private fun PinExitOverlay(
    pin: String,
    error: String?,
    showBiometric: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onCancel: () -> Unit,
    onBiometric: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF141416),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Enter PIN to exit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val dots = pin.length.coerceAtLeast(4).coerceAtMost(8)
                repeat(dots) { idx ->
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (idx < pin.length) Color.White else Color.White.copy(alpha = 0.2f)),
                    )
                }
            }
            if (error != null) {
                Text(error, style = MaterialTheme.typography.labelMedium, color = Color(0xFFEF5350))
            }
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { d -> PinKeyButton(label = d, onClick = { onDigit(d) }) }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showBiometric) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { onBiometric() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(SpectraIcons.Fingerprint, contentDescription = trText("Biometric"), tint = Color.White)
                        }
                    } else {
                        Spacer(Modifier.size(64.dp))
                    }
                    PinKeyButton(label = "0", onClick = { onDigit("0") })
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable { onBackspace() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(SpectraIcons.AutoMirrored.Backspace, contentDescription = trText("Backspace"), tint = Color.White)
                    }
                }
            }
            TextButton(onClick = onCancel) {
                Text("Cancel", color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun PinKeyButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge, color = Color.White)
    }
}
