// SPDX-License-Identifier: GPL-3.0-or-later
@file:Suppress("DEPRECATION")

package app.spectra.tweaker.services

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.media.MediaPlayer
import android.media.SoundPool
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.*
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.backtap.BackTapDetector
import app.spectra.tweaker.features.pixelui.PixelCutoutRimOverlay
import app.spectra.tweaker.features.pixelui.PixelExtrasPrefs
import app.spectra.tweaker.features.pixelui.PixelPrivacyChip
import app.spectra.tweaker.features.pixelui.PixelRotationOverlay
import app.spectra.tweaker.features.pixelui.PixelStandbyActivity
import app.spectra.tweaker.features.powermenu.FakeShutdownOverlay
import app.spectra.tweaker.features.powermenu.PowerDialogDetector
import app.spectra.tweaker.features.powermenu.PowerMenuBackdrop
import app.spectra.tweaker.features.powermenu.PowerMenuController
import app.spectra.tweaker.features.powermenu.PowerMenuLauncher
import app.spectra.tweaker.features.powermenu.PowerMenuTrigger
import app.spectra.tweaker.features.volume.VolumeOverlayService
import kotlinx.coroutines.*

class SpectraAccessibilityService : AccessibilityService() {

    private val vibrator: Vibrator by lazy {
        try {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } catch (_: Exception) {
            // Fallback — should not happen on API 31+ but guard defensively
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
    }
    private val cameraManager   by lazy { getSystemService(CAMERA_SERVICE) as CameraManager }
    private val audioManager    by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }
    private val telephonyManager by lazy { getSystemService(TELEPHONY_SERVICE) as TelephonyManager }
    private val windowManager   by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }

    private var soundPool: SoundPool? = null
    private var tapSoundId: Int = 0
    private var tapSoundLoaded = false

    private val scope     = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val mainScope = CoroutineScope(
        Dispatchers.Main + SupervisorJob() + kotlinx.coroutines.CoroutineExceptionHandler { _, _ -> }
    )

    // Prefs cache
    private var hapticsEnabled         = false
    private var hapticsScrollEnabled   = false
    private var hapticsTapIntensity    = 150
    private var hapticsScrollIntensity = 80
    private var hapticsPattern         = "Click"
    private var tapSoundEnabled        = false
    private var tapSoundUri            = ""
    private var keepScreenOn           = false
    private var doubleTapBackEnabled   = false
    private var doubleTapBackAction    = "torch"
    private var tripleTapBackAction    = "none"
    private var doubleTapBackApp       = ""
    private var backTapDetector: BackTapDetector? = null
    private var lockSoundEnabled       = false
    private var unlockSoundEnabled     = false
    private var lockSoundUri           = ""
    private var unlockSoundUri         = ""
    private var torchOn                = false

    // Vibration patterns — OFF by default until user enables them
    private var callVibEnabled   = false
    private var callVibPattern   = "Classic Ring"
    private var alarmVibEnabled  = false
    private var alarmVibPattern  = "Urgent"
    private var notifVibEnabled  = false
    private var notifVibPattern  = "Gentle Pulse"

    // Double-tap back
    private var lastBackTime     = 0L
    private val DOUBLE_TAP_MS    = 400L
    private var backDelayJob: Job? = null

    // Double power press (screen ON)
    private var doublePowerEnabled = false
    private var doublePowerAction  = "flashlight"
    private var doublePowerApp     = ""
    private var lastPowerTime      = 0L
    private val DOUBLE_POWER_MS    = 600L

    // M3E volume panel opened by hardware volume keys (screen ON)
    @Volatile private var volumePanelEnabled = false
    private var volumeRepeatJob: kotlinx.coroutines.Job? = null

    // Spectra power menu (Cover system menu / Assistant / tile all end up in showPowerMenu)
    @Volatile private var powerMenuTrigger = PowerMenuTrigger.OFF
    private var powerMenu: PowerMenuController? = null
    private var powerMenuBusy = false
    private var powerMenuClosedAt = 0L
    private var powerMenuForceShotBlur = false

    // Fake Shutdown
    @Volatile private var fakeShutdownEnabled = false
    @Volatile private var fakeShutdownAutoTrigger = false
    @Volatile private var fakeShutdownAlwaysActive = false
    @Volatile private var fakeShutdownStyle = "pixel"
    @Volatile private var fakeShutdownMaxDurationMin = 60
    @Volatile private var fakeShutdownChargingUi = true
    @Volatile private var fakeShutdownHideCalls = true
    private var fakeShutdownLockJob: Job? = null
    private var fakeShutdownTriggerJob: Job? = null
    private val keyguardManager by lazy { getSystemService(KeyguardManager::class.java) }

    // Spectra Control Center
    @Volatile private var ccEnabled = false
    @Volatile private var ccCoverQs = true
    @Volatile private var ccCoverKeyword = ""
    @Volatile private var ccAllowLocked = false
    private var ccEdgeZoneOn = true
    private var ccZoneSide = app.spectra.tweaker.features.controlcenter.CcPrefs.ZONE_SPLIT
    private var ccZoneWidth = 0.5f
    private var ccZoneHeight = 1f
    private var ccPassThrough = false
    private var ccHideSystemShade = false
    private var ccController: app.spectra.tweaker.features.controlcenter.ControlCenterController? = null
    private var ccZone: app.spectra.tweaker.features.controlcenter.ControlCenterEdgeZone? = null
    private var ccClosedAt = 0L
    // Extra "collapse the system shade" attempts, used only if it is still reported after the cover.
    private var ccQsDismissRetries = 0
    private var ccOpenedAt = 0L
    private var ccLastPullPanel = app.spectra.tweaker.features.controlcenter.ControlCenterController.PANEL_CONTROLS
    private var ccLastPullAt = 0L
    private var currentForegroundPkg: String? = null
    private var ccOpenedForegroundPkg: String? = null

    // Screen-off long press actions
    private var screenOffActionsEnabled  = false
    private var screenOffPowerLongAction = "flashlight"
    private var screenOffPowerLongApp    = ""
    private var screenOffVolUpLongAction = "none"
    private var screenOffVolUpLongApp    = ""
    private var screenOffVolDownLongAction = "none"
    private var screenOffVolDownLongApp  = ""
    private var isScreenOn               = true
    private var powerKeyDownTime         = 0L
    private var volUpKeyDownTime         = 0L
    private var volDownKeyDownTime       = 0L
    private val LONG_PRESS_MS            = 800L
    private val VOLUME_REPEAT_MS         = 80L
    private val MAX_VOLUME_REPEATS       = 160

    // Screen receiver
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    volumeRepeatJob?.cancel()
                    fakeShutdownLockJob?.cancel()
                    ccController?.dismissNow()
                    app.spectra.tweaker.features.lockscreen.LockscreenWidgetsOverlay.dismiss(ctx)
                    isScreenOn = false
                    syncControlCenterZone()
                    if (lockSoundEnabled) playLockSound(lockSoundUri)
                }
                Intent.ACTION_USER_PRESENT -> {
                    isScreenOn = true
                    syncControlCenterZone()
                    app.spectra.tweaker.features.lockscreen.LockscreenWidgetsOverlay.dismiss(ctx)
                    if (unlockSoundEnabled) playLockSound(unlockSoundUri)
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    val cfg = PixelExtrasPrefs.load(ctx)
                    if (cfg.standbyOnCharge && keyguardManager?.isKeyguardLocked == true) {
                        runCatching {
                            startActivity(
                                Intent(ctx, PixelStandbyActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    syncControlCenterZone()
                    if (FakeShutdownOverlay.isActive(ctx) && !FakeShutdownOverlay.authInFlight) {
                        FakeShutdownOverlay.bringToFront(ctx)
                        fakeShutdownLockJob?.cancel()
                        fakeShutdownLockJob = mainScope.launch {
                            delay(1_000L)
                            if (isScreenOn && FakeShutdownOverlay.isActive(ctx) && !FakeShutdownOverlay.authInFlight) {
                                lockScreenNow()
                            }
                        }
                    } else if (
                        app.spectra.tweaker.features.lockscreen.LockscreenWidgetsOverlay.isEnabled(ctx) &&
                        keyguardManager?.isKeyguardLocked == true
                    ) {
                        app.spectra.tweaker.features.lockscreen.LockscreenWidgetsOverlay.show(
                            ctx,
                            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        )
                    }
                }
            }
        }
    }

    // Telephony callback for call vibration
    // Vibration patterns for calls were saved but never triggered.
    // We register a TelephonyCallback (API 31+) / PhoneStateListener to detect
    // CALL_STATE_RINGING and fire the user-selected vibration waveform.
    private var telephonyCallback: Any? = null  // TelephonyCallback on API 31+

    @Suppress("DEPRECATION")
    private fun registerCallVibration() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        if (state == TelephonyManager.CALL_STATE_RINGING) {
                            if (FakeShutdownOverlay.isActive(this@SpectraAccessibilityService) && fakeShutdownHideCalls) {
                                mainScope.launch {
                                    delay(150L)
                                    FakeShutdownOverlay.bringToFront(this@SpectraAccessibilityService)
                                    delay(350L)
                                    FakeShutdownOverlay.bringToFront(this@SpectraAccessibilityService)
                                }
                                return
                            }
                            if (callVibEnabled) applyVibrationPattern(callVibPattern)
                        } else if (state == TelephonyManager.CALL_STATE_IDLE) {
                            vibrator.cancel()
                        }
                    }
                }
                telephonyCallback = cb
                telephonyManager.registerTelephonyCallback(mainExecutor, cb)
            } else {
                val listener = object : PhoneStateListener() {
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        if (state == TelephonyManager.CALL_STATE_RINGING && callVibEnabled) {
                            applyVibrationPattern(callVibPattern)
                        } else if (state == TelephonyManager.CALL_STATE_IDLE) {
                            vibrator.cancel()
                        }
                    }
                }
                telephonyCallback = listener
                telephonyManager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
            }
        } catch (_: Exception) {
            // READ_PHONE_STATE not granted or telephony unavailable — call vibration disabled
            telephonyCallback = null
        }
    }

    @Suppress("DEPRECATION")
    private fun unregisterCallVibration() {
        try {
            telephonyCallback?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    telephonyManager.unregisterTelephonyCallback(it as TelephonyCallback)
                } else {
                    telephonyManager.listen(it as PhoneStateListener, PhoneStateListener.LISTEN_NONE)
                }
            }
        } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("SpectraAccessibilityService", "Handled Exception", e) }
        telephonyCallback = null
    }

    // ---- Real-time Pixel SystemUI triggers (Privacy Chip, Cutout Rim, Rotate Pill) ----
    private var pixelCameraInUse = false
    private var pixelMicInUse = false
    private val activeCameras = HashSet<String>()
    private var pixelCamCallback: CameraManager.AvailabilityCallback? = null
    private var pixelMicCallback: AudioManager.AudioRecordingCallback? = null
    private var pixelOrientListener: OrientationEventListener? = null
    private var pixelLastRotAt = 0L
    private var pixelLastRotTarget = -1

    private fun updatePrivacyChipFromSystem() {
        val cfg = PixelExtrasPrefs.load(this)
        if (!cfg.autoPrivacyChip) return
        mainScope.launch {
            PixelPrivacyChip.show(
                this@SpectraAccessibilityService,
                cameraActive = pixelCameraInUse,
                micActive = pixelMicInUse,
                windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            )
        }
    }

    private fun registerPixelExtrasListeners() {
        val mainHandler = Handler(Looper.getMainLooper())
        val cm = getSystemService(CameraManager::class.java)
        val camCb = object : CameraManager.AvailabilityCallback() {
            override fun onCameraUnavailable(cameraId: String) {
                if (activeCameras.add(cameraId) && !pixelCameraInUse) {
                    pixelCameraInUse = true
                    updatePrivacyChipFromSystem()
                    if (PixelExtrasPrefs.load(this@SpectraAccessibilityService).autoCutoutRim) {
                        mainScope.launch {
                            PixelCutoutRimOverlay.show(
                                this@SpectraAccessibilityService,
                                durationMs = 3000L,
                                windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                            )
                        }
                    }
                }
            }

            override fun onCameraAvailable(cameraId: String) {
                activeCameras.remove(cameraId)
                val nowInUse = activeCameras.isNotEmpty()
                if (nowInUse != pixelCameraInUse) {
                    pixelCameraInUse = nowInUse
                    updatePrivacyChipFromSystem()
                }
            }
        }
        pixelCamCallback = camCb
        runCatching { cm?.registerAvailabilityCallback(camCb, mainHandler) }

        val am = getSystemService(AudioManager::class.java)
        val micCb = object : AudioManager.AudioRecordingCallback() {
            override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
                val nowMic = !configs.isNullOrEmpty()
                if (nowMic != pixelMicInUse) {
                    pixelMicInUse = nowMic
                    updatePrivacyChipFromSystem()
                }
            }
        }
        pixelMicCallback = micCb
        runCatching { am?.registerAudioRecordingCallback(micCb, mainHandler) }

        val orient = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN || !isScreenOn) return
                val cfg = PixelExtrasPrefs.load(this@SpectraAccessibilityService)
                if (!cfg.autoRotatePill) return
                val autoRot = runCatching {
                    Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                }.getOrDefault(0)
                if (autoRot != 0) return

                val target = when (orientation) {
                    in 70..110 -> Surface.ROTATION_270
                    in 250..290 -> Surface.ROTATION_90
                    in 0..20, in 340..359 -> Surface.ROTATION_0
                    else -> return
                }
                val current = runCatching {
                    Settings.System.getInt(contentResolver, Settings.System.USER_ROTATION, Surface.ROTATION_0)
                }.getOrDefault(Surface.ROTATION_0)
                if (target == current) {
                    pixelLastRotTarget = -1
                    return
                }
                val now = SystemClock.uptimeMillis()
                if (target != pixelLastRotTarget || now - pixelLastRotAt > 6000L) {
                    pixelLastRotTarget = target
                    pixelLastRotAt = now
                    mainScope.launch {
                        PixelRotationOverlay.show(
                            this@SpectraAccessibilityService,
                            targetRotation = target,
                            windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        )
                    }
                }
            }
        }
        pixelOrientListener = orient
        runCatching { if (orient.canDetectOrientation()) orient.enable() }
    }

    private fun unregisterPixelExtrasListeners() {
        pixelCamCallback?.let { cb ->
            runCatching { getSystemService(CameraManager::class.java)?.unregisterAvailabilityCallback(cb) }
        }
        pixelCamCallback = null
        pixelMicCallback?.let { cb ->
            runCatching { getSystemService(AudioManager::class.java)?.unregisterAudioRecordingCallback(cb) }
        }
        pixelMicCallback = null
        pixelOrientListener?.disable()
        pixelOrientListener = null
    }

    // Vibration pattern table
    private val vibPatterns = mapOf(
        "Short Tap"     to longArrayOf(0, 60),
        "Long Press"    to longArrayOf(0, 600),
        "Double Tap"    to longArrayOf(0, 80, 80, 80),
        "Triple Tap"    to longArrayOf(0, 70, 60, 70, 60, 70),
        "Classic Ring"  to longArrayOf(0, 300, 200, 300, 200, 300),
        "Heartbeat"     to longArrayOf(0, 80, 60, 120, 500),
        "Double Heart"  to longArrayOf(0, 80, 60, 120, 120, 80, 60, 120, 500),
        "SOS"           to longArrayOf(0,100,100,100,100,100,300,300,100,300,100,300,300,100,100,100,100,100),
        "Rapid Fire"    to longArrayOf(0, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40),
        "Slow Pulse"    to longArrayOf(0, 400, 400, 400, 400),
        "Escalating"    to longArrayOf(0, 50, 100, 100, 200, 150, 300),
        "Descending"    to longArrayOf(0, 300, 150, 200, 100, 100, 50),
        "Drumroll"      to longArrayOf(0,30,30,30,30,30,30,30,30,30,30,30,30,30,30,30,30),
        "Gentle Pulse"  to longArrayOf(0, 150, 300, 150),
        "Urgent"        to longArrayOf(0, 500, 100, 500),
        "Tick Tock"     to longArrayOf(0, 80, 920, 80, 920),
        "Knock Knock"   to longArrayOf(0, 200, 150, 200),
        "Buzz Buzz"     to longArrayOf(0, 120, 80, 120, 80, 120),
        "Wave"          to longArrayOf(0, 100, 50, 200, 50, 300, 50, 200, 50, 100),
        "Syncopated"    to longArrayOf(0, 100, 200, 50, 150, 200, 100),
        "Alarm Clock"   to longArrayOf(0,200,100,200,100,200,400,200,100,200,100,200),
        "Incoming Call" to longArrayOf(0,500,500,500,500,500,500),
        "Military"      to longArrayOf(0, 200, 150, 200, 150, 200),
        "Morse Hi"      to longArrayOf(0, 300, 100, 100),
        "Silent"        to null  // no-op
    )

    fun applyVibrationPattern(patternName: String, repeat: Boolean = false) {
        if (patternName == "Silent") { vibrator.cancel(); return }
        val waveform = vibPatterns[patternName] ?: return
        if (waveform.all { it == 0L }) { vibrator.cancel(); return }
        try {
            vibrator.cancel()
            val effect = VibrationEffect.createWaveform(waveform, if (repeat) 0 else -1)
            vibrator.vibrate(effect)
        } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("SpectraAccessibilityService", "Handled Exception", e) }
    }

    // Alarm vibration via notification category
    // Alarm vibration is triggered from AutoFreezeService (merged notification listener)
    // when it detects CATEGORY_ALARM. This function is called from there.
    fun triggerAlarmVibration() {
        if (alarmVibEnabled) applyVibrationPattern(alarmVibPattern, repeat = true)
    }

    fun triggerNotifVibration() {
        if (notifVibEnabled) applyVibrationPattern(notifVibPattern)
    }

    // Service lifecycle
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

        // Do NOT override serviceInfo here — the XML config already sets all flags correctly.
        // Dynamically re-assigning serviceInfo with a bare AccessibilityServiceInfo() strips
        // feedbackType and causes undefined behaviour on some OEMs.

        soundPool = SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
        soundPool?.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0 && sampleId == tapSoundId) tapSoundLoaded = true
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
        }
        // API 33+ requires RECEIVER_NOT_EXPORTED or RECEIVER_EXPORTED flag
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }

        // Telephony registration requires READ_PHONE_STATE — guard with try/catch
        // to prevent SecurityException from crashing the whole service
        registerCallVibration()
        registerPixelExtrasListeners()
        observePreferences()
        FakeShutdownOverlay.restoreIfActive(this)
    }

    // ---- Control Center ----------------------------------------------------------------

    /** Opens the panel with the spring animation. No-op when it is already on screen. */
    fun openControlCenter(
        panel: Int = app.spectra.tweaker.features.controlcenter.ControlCenterController.PANEL_CONTROLS,
        coverSystemShade: Boolean = false,
    ) {
        mainScope.launch {
            if (ccController?.isSessionActive == true) return@launch
            ccOpenedForegroundPkg = currentForegroundPkg ?: runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
            ccOpenedAt = System.currentTimeMillis()
            val c = ensureWarmControlCenter() ?: return@launch
            if (c.beginSession(panel)) {
                if (coverSystemShade) {
                    // Cover the system Quick Settings: start part way down and collapse the
                    // system shade only once the panel hides it, instead of after fixed delays.
                    c.coverOpen {
                        ccQsDismissRetries = 2
                        performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                    }
                } else {
                    c.settle(0f, 1f)
                }
            }
        }
    }

    private fun ensureWarmControlCenter(): app.spectra.tweaker.features.controlcenter.ControlCenterController? {
        ccController?.let { return it }
        val c = newControlCenter()
        return if (runCatching { c.warmUp() }.getOrDefault(false)) {
            ccController = c
            c
        } else null
    }

    private fun newControlCenter() = app.spectra.tweaker.features.controlcenter.ControlCenterController(
        context = this,
        windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        a11y = this,
        onClosed = {
            ccPrewarmed = false
            ccQsDismissRetries = 0
            ccClosedAt = System.currentTimeMillis()
        },
    )

    // Kept for backwards compatibility; warm window is pre-composed instead of built on DOWN.
    private var ccPrewarmed = false

    private val ccSink = object : app.spectra.tweaker.features.controlcenter.CcGestureSink {
        override fun onTouchDown(panel: Int) {
            // Window is already pre-composed and warm; do nothing heavy on ACTION_DOWN.
        }

        override fun onTouchAbandoned() {
            // Nothing was started on ACTION_DOWN.
        }

        override fun onPullStart(panel: Int): Boolean {
            if (!ccEnabled) return false
            // A pull that starts while a session is still animating catches it mid-flight.
            ccController?.takeIf { it.isSessionActive }?.let { existing ->
                return runCatching { existing.beginPull() }.getOrDefault(false)
            }
            ccLastPullPanel = panel
            ccLastPullAt = System.currentTimeMillis()
            app.spectra.tweaker.features.controlcenter.CcDebugState.lastPullStartPanel.value =
                if (panel == app.spectra.tweaker.features.controlcenter.ControlCenterController.PANEL_NOTIFICATIONS) {
                    "Notifications"
                } else {
                    "Controls"
                }
            ccOpenedForegroundPkg = currentForegroundPkg ?: runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
            ccOpenedAt = System.currentTimeMillis()
            val c = ensureWarmControlCenter() ?: return false
            return runCatching { c.beginSession(panel) }.getOrDefault(false)
        }

        override fun onPullProgress(dyPx: Float) {
            runCatching { ccController?.dragTo(dyPx) }
        }

        override fun onPullEnd(velocityY: Float, distancePx: Float, durationMs: Long) {
            runCatching { ccController?.settle(velocityY, distancePx = distancePx, durationMs = durationMs) }
        }
    }

    private fun replayTapAt(x: Float, y: Float, onDone: () -> Unit) {
        val path = android.graphics.Path().apply { moveTo(x, y) }
        val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0L, 10L)
        val gesture = android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = runCatching {
            dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription?) {
                        onDone()
                    }

                    override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription?) {
                        onDone()
                    }
                },
                null,
            )
        }.getOrDefault(false)
        if (!dispatched) onDone()
    }

    private fun buildCcTriggerConfig(): app.spectra.tweaker.features.controlcenter.CcTriggerConfig {
        val existing = ccZone?.buildTriggerConfig()
        if (existing != null) return existing
        val metrics = windowManager.currentWindowMetrics
        val insetsTop = runCatching {
            metrics.windowInsets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.statusBars()).top
        }.getOrDefault(0)
        val px = if (insetsTop > 0) insetsTop else {
            val id = resources.getIdentifier("status_bar_height", "dimen", "android")
            if (id > 0) resources.getDimensionPixelSize(id) else (24f * resources.displayMetrics.density).toInt()
        }
        val minPx = (6f * resources.displayMetrics.density).toInt()
        val heightPx = (px * ccZoneHeight.coerceIn(0.5f, 1.5f)).toInt().coerceAtLeast(minPx)
        return app.spectra.tweaker.features.controlcenter.CcTriggerConfig(
            side = ccZoneSide,
            widthFraction = ccZoneWidth.coerceIn(0.2f, 1f),
            edgeHeightPx = heightPx,
            screenWidthPx = metrics.bounds.width(),
            touchSlopPx = android.view.ViewConfiguration.get(this).scaledTouchSlop.toFloat(),
        )
    }

    private fun syncControlCenterZone() {
        mainScope.launch {
            app.spectra.tweaker.features.controlcenter.CcDebugState.savedZoneSide.value = ccZoneSide
            if (ccEnabled) {
                ensureWarmControlCenter()
            } else {
                ccController?.release()
                ccController = null
            }
            val locked = keyguardManager?.isKeyguardLocked == true
            val unlockedOrAllowed = !locked || ccAllowLocked
            val passThroughLive = ccEnabled && ccPassThrough &&
                app.spectra.tweaker.features.controlcenter.CcDebugState.passThroughActive.value

            if (ccEnabled && ccEdgeZoneOn && !passThroughLive) {
                val zone = ccZone ?: app.spectra.tweaker.features.controlcenter.ControlCenterEdgeZone(
                    context = this@SpectraAccessibilityService,
                    sink = ccSink,
                    onReplayTap = { x, y, onDone -> replayTapAt(x, y, onDone) },
                ).also { ccZone = it }
                zone.show(ccZoneSide, ccZoneWidth, ccAllowLocked, ccZoneHeight)
            } else {
                ccZone?.hide()
                ccZone = null
                app.spectra.tweaker.features.controlcenter.CcDebugState.zoneWindowAdded.value = false
                if (!ccEnabled) ccController?.dismissNow()
            }

            val triggerCfg = buildCcTriggerConfig()
            app.spectra.tweaker.features.controlcenter.CcPassThroughTrigger.sync(
                context = this@SpectraAccessibilityService,
                enabled = ccEnabled && ccPassThrough,
                gestureSink = ccSink,
                config = triggerCfg,
                active = ccEnabled && isScreenOn && unlockedOrAllowed,
            )
            app.spectra.tweaker.features.controlcenter.CcShadeSuppressor.sync(
                context = this@SpectraAccessibilityService,
                shouldSuppress = ccEnabled && ccHideSystemShade && isScreenOn && unlockedOrAllowed,
            )
        }
    }

    private fun observePreferences() {
        scope.launch {
            AppPreferences.get(AppPreferences.CC_COVER_QS, true).collect { ccCoverQs = it }
        }
        scope.launch {
            AppPreferences.get(AppPreferences.CC_COVER_KEYWORD, "").collect { ccCoverKeyword = it }
        }
        scope.launch {
            AppPreferences.get(AppPreferences.CC_ZONE_HEIGHT, 1f).collect {
                ccZoneHeight = it
                syncControlCenterZone()
            }
        }
        scope.launch {
            AppPreferences.get(AppPreferences.CC_PASSTHROUGH_TOUCH, false).collect {
                ccPassThrough = it
                syncControlCenterZone()
            }
        }
        scope.launch {
            AppPreferences.get(AppPreferences.CC_HIDE_SYSTEM_SHADE, false).collect {
                ccHideSystemShade = it
                syncControlCenterZone()
            }
        }
        scope.launch {
            app.spectra.tweaker.shizuku.ShizukuManager.readyFlow.collect {
                syncControlCenterZone()
            }
        }
        scope.launch {
            app.spectra.tweaker.features.controlcenter.CcDebugState.passThroughActive.collect {
                syncControlCenterZone()
            }
        }
        scope.launch {
            kotlinx.coroutines.flow.combine(
                AppPreferences.get(AppPreferences.CC_ENABLED, false),
                AppPreferences.get(AppPreferences.CC_EDGE_ZONE, true),
                AppPreferences.get(AppPreferences.CC_ZONE_SIDE, app.spectra.tweaker.features.controlcenter.CcPrefs.ZONE_SPLIT),
                AppPreferences.get(AppPreferences.CC_ZONE_WIDTH, 0.5f),
                AppPreferences.get(AppPreferences.CC_LOCKSCREEN, false),
            ) { enabled, zoneOn, side, width, locked ->
                ccEnabled = enabled
                ccEdgeZoneOn = zoneOn
                ccZoneSide = side
                ccZoneWidth = width
                ccAllowLocked = locked
            }.collect { syncControlCenterZone() }
        }
        scope.launch { AppPreferences.get(AppPreferences.CUSTOM_HAPTICS_ENABLED, false).collect { hapticsEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.HAPTICS_SCROLL_ENABLED, false).collect { hapticsScrollEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.HAPTICS_TAP_INTENSITY, 150).collect { hapticsTapIntensity = it } }
        scope.launch { AppPreferences.get(AppPreferences.HAPTICS_SCROLL_INTENSITY, 80).collect { hapticsScrollIntensity = it } }
        scope.launch { AppPreferences.get(AppPreferences.HAPTICS_PATTERN, "Click").collect { hapticsPattern = it } }
        scope.launch { AppPreferences.get(AppPreferences.TAP_SOUND_ENABLED, false).collect { tapSoundEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.TAP_SOUND_URI, "").collect { uri -> tapSoundUri = uri; mainScope.launch { reloadTapSound(uri) } } }
        scope.launch { AppPreferences.get(AppPreferences.LOCK_SOUND_ENABLED, false).collect { lockSoundEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.UNLOCK_SOUND_ENABLED, false).collect { unlockSoundEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.LOCK_SOUND_URI, "").collect { lockSoundUri = it } }
        scope.launch { AppPreferences.get(AppPreferences.UNLOCK_SOUND_URI, "").collect { unlockSoundUri = it } }
        scope.launch { AppPreferences.get(AppPreferences.KEEP_SCREEN_ON_ENABLED, false).collect { keepScreenOn = it } }
        scope.launch {
            AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_ENABLED, false).collect { enabled ->
                doubleTapBackEnabled = enabled
                if (enabled) {
                    if (backTapDetector == null) {
                        backTapDetector = BackTapDetector(
                            context = this@SpectraAccessibilityService,
                            onDoubleTap = { handleDoubleTapBack() },
                            onTripleTap = { handleTripleTapBack() },
                        )
                    }
                    backTapDetector?.start()
                } else {
                    backTapDetector?.stop()
                }
            }
        }
        scope.launch { AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_ACTION, "torch").collect { doubleTapBackAction = it } }
        scope.launch { AppPreferences.get(AppPreferences.TRIPLE_TAP_BACK_ACTION, "none").collect { tripleTapBackAction = it } }
        scope.launch { AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_APP, "").collect { doubleTapBackApp = it } }
        scope.launch { AppPreferences.get(AppPreferences.BACK_TAP_SENSITIVITY, 0.5f).collect { backTapDetector?.sensitivity = it } }
        scope.launch { AppPreferences.get(AppPreferences.BACK_TAP_GATE_SCREEN_OFF, true).collect { backTapDetector?.gateScreenOff = it } }
        scope.launch { AppPreferences.get(AppPreferences.BACK_TAP_GATE_CALL, true).collect { backTapDetector?.gateInCall = it } }
        scope.launch { AppPreferences.get(AppPreferences.BACK_TAP_GATE_POCKET, true).collect { backTapDetector?.gatePocket = it } }
        // Vibration patterns were ON by default (true), meaning they fired
        // immediately on first launch without user enabling them. Changed defaults to false.
        scope.launch { AppPreferences.get(AppPreferences.CALL_VIBRATION_ENABLED, false).collect { callVibEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.CALL_VIBRATION_PATTERN, "Classic Ring").collect { callVibPattern = it } }
        scope.launch { AppPreferences.get(AppPreferences.ALARM_VIBRATION_ENABLED, false).collect { alarmVibEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.ALARM_VIBRATION_PATTERN, "Urgent").collect { alarmVibPattern = it } }
        scope.launch { AppPreferences.get(AppPreferences.NOTIF_VIBRATION_ENABLED, false).collect { notifVibEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.NOTIF_VIBRATION_PATTERN, "Gentle Pulse").collect { notifVibPattern = it } }
        // Double power
        scope.launch { AppPreferences.get(AppPreferences.DOUBLE_POWER_ENABLED, false).collect { doublePowerEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.DOUBLE_POWER_ACTION, "flashlight").collect { doublePowerAction = it } }
        scope.launch { AppPreferences.get(AppPreferences.DOUBLE_POWER_APP, "").collect { doublePowerApp = it } }
        // M3E volume panel switch
        scope.launch { AppPreferences.get(AppPreferences.VOLUME_STYLES_ENABLED, false).collect { volumePanelEnabled = it } }
        // Power menu trigger and the power dialog learned on this phone
        scope.launch { AppPreferences.get(AppPreferences.POWER_MENU_TRIGGER, PowerMenuTrigger.OFF).collect { powerMenuTrigger = it } }
        scope.launch { AppPreferences.get(AppPreferences.POWER_MENU_FORCE_SHOT_BLUR, false).collect { powerMenuForceShotBlur = it } }
        // Fake Shutdown preferences
        scope.launch { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_ENABLED, false).collect { fakeShutdownEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_AUTO_TRIGGER, false).collect { fakeShutdownAutoTrigger = it } }
        scope.launch { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_ALWAYS_ACTIVE, false).collect { fakeShutdownAlwaysActive = it } }
        scope.launch { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_STYLE, "pixel").collect { fakeShutdownStyle = it } }
        scope.launch { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_MAX_DURATION_MIN, 60).collect { fakeShutdownMaxDurationMin = it } }
        scope.launch { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_CHARGING_UI, true).collect { fakeShutdownChargingUi = it } }
        scope.launch { AppPreferences.get(AppPreferences.FAKE_SHUTDOWN_HIDE_CALLS, true).collect { fakeShutdownHideCalls = it } }
        scope.launch {
            kotlinx.coroutines.flow.combine(
                AppPreferences.get(AppPreferences.POWER_MENU_SIG_PKG, ""),
                AppPreferences.get(AppPreferences.POWER_MENU_SIG_CLASS, ""),
                AppPreferences.get(AppPreferences.POWER_MENU_SIG_TEXT, ""),
            ) { pkg, cls, text -> PowerDialogDetector.Signature(pkg, cls, text) }
                .collect { PowerDialogDetector.signature = it }
        }
        // Screen-off actions
        scope.launch { AppPreferences.get(AppPreferences.SCREEN_OFF_ACTIONS_ENABLED, false).collect { screenOffActionsEnabled = it } }
        scope.launch { AppPreferences.get(AppPreferences.SCREEN_OFF_POWER_LONG, "flashlight").collect { screenOffPowerLongAction = it } }
        scope.launch { AppPreferences.get(AppPreferences.SCREEN_OFF_POWER_LONG_APP, "").collect { screenOffPowerLongApp = it } }
        scope.launch { AppPreferences.get(AppPreferences.SCREEN_OFF_VOL_UP_LONG, "none").collect { screenOffVolUpLongAction = it } }
        scope.launch { AppPreferences.get(AppPreferences.SCREEN_OFF_VOL_UP_LONG_APP, "").collect { screenOffVolUpLongApp = it } }
        scope.launch { AppPreferences.get(AppPreferences.SCREEN_OFF_VOL_DOWN_LONG, "none").collect { screenOffVolDownLongAction = it } }
        scope.launch { AppPreferences.get(AppPreferences.SCREEN_OFF_VOL_DOWN_LONG_APP, "").collect { screenOffVolDownLongApp = it } }
    }

    // Key events
    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code   = event.keyCode
        val action = event.action

        val isVolumeKey = code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN
        if (isVolumeKey && action == KeyEvent.ACTION_UP) volumeRepeatJob?.cancel()

        // Power key down is only noted (for "Learn power dialog"); the key is never consumed here.
        if (code == KeyEvent.KEYCODE_POWER && action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            PowerDialogDetector.onPowerKeyDown()
        }

        // Back closes the Spectra power menu (or its confirm step) while it is showing.
        if (code == KeyEvent.KEYCODE_BACK && powerMenu?.isShowing == true) {
            if (action == KeyEvent.ACTION_UP) powerMenu?.requestClose()
            return true
        }

        // Back closes the Control Center (or its tile editor) while it is open.
        if (code == KeyEvent.KEYCODE_BACK && ccController?.isOpen == true) {
            if (action == KeyEvent.ACTION_UP) {
                val c = ccController
                if (c?.editing?.value == true) c.editing.value = false else c?.requestClose()
            }
            return true
        }

        // Hardware volume keys (screen ON): only intercept if overlay permission is granted
        // so we never swallow keys when the panel cannot be shown.
        if (volumePanelEnabled && isScreenOn && !isRingingOrAlarm() &&
            android.provider.Settings.canDrawOverlays(this) &&
            (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                stepVolumeFromKey(code)
                startVolumeKeyRepeat(code)
            }
            return true
        }

        // Double tap back
        if (doubleTapBackEnabled && code == KeyEvent.KEYCODE_BACK && action == KeyEvent.ACTION_UP) {
            val now = System.currentTimeMillis()
            if (now - lastBackTime < DOUBLE_TAP_MS) {
                lastBackTime = 0L; backDelayJob?.cancel(); backDelayJob = null
                handleDoubleTapBack(); return true
            }
            lastBackTime = now
            backDelayJob?.cancel()
            backDelayJob = mainScope.launch {
                delay(DOUBLE_TAP_MS)
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            return true
        }

        // Double power press (screen ON)
        // ROOT CAUSE: Accessibility can intercept KEYCODE_POWER via FLAG_REQUEST_FILTER_KEY_EVENTS.
        // We use a 600ms window to detect a second press.
        if (doublePowerEnabled && code == KeyEvent.KEYCODE_POWER && action == KeyEvent.ACTION_UP && isScreenOn) {
            val now = System.currentTimeMillis()
            if (now - lastPowerTime < DOUBLE_POWER_MS) {
                lastPowerTime = 0L
                handleDoublePower()
                return true
            }
            lastPowerTime = now
            return false  // let first press pass through (screen off / lock normally)
        }

        // Screen-off long press actions
        // ROOT CAUSE: When screen is off, normal tap is not accessible.
        // We track KEY_DOWN time and on KEY_UP, if elapsed > LONG_PRESS_MS, trigger action.
        // Works with screen off because accessibility service is still running.
        if (screenOffActionsEnabled && !isScreenOn) {
            when (code) {
                KeyEvent.KEYCODE_POWER -> {
                    when (action) {
                        KeyEvent.ACTION_DOWN -> powerKeyDownTime = System.currentTimeMillis()
                        KeyEvent.ACTION_UP -> {
                            val held = System.currentTimeMillis() - powerKeyDownTime
                            powerKeyDownTime = 0L
                            if (held >= LONG_PRESS_MS) {
                                executeScreenOffAction(screenOffPowerLongAction, screenOffPowerLongApp)
                                return true
                            }
                        }
                    }
                }
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (screenOffVolUpLongAction == "none") return false
                    when (action) {
                        KeyEvent.ACTION_DOWN -> volUpKeyDownTime = System.currentTimeMillis()
                        KeyEvent.ACTION_UP -> {
                            val held = System.currentTimeMillis() - volUpKeyDownTime
                            volUpKeyDownTime = 0L
                            if (held >= LONG_PRESS_MS) {
                                executeScreenOffAction(screenOffVolUpLongAction, screenOffVolUpLongApp)
                                return true
                            }
                        }
                    }
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (screenOffVolDownLongAction == "none") return false
                    when (action) {
                        KeyEvent.ACTION_DOWN -> volDownKeyDownTime = System.currentTimeMillis()
                        KeyEvent.ACTION_UP -> {
                            val held = System.currentTimeMillis() - volDownKeyDownTime
                            volDownKeyDownTime = 0L
                            if (held >= LONG_PRESS_MS) {
                                executeScreenOffAction(screenOffVolDownLongAction, screenOffVolDownLongApp)
                                return true
                            }
                        }
                    }
                }
            }
        }
        return false
    }

    /** While a call or alarm is sounding, volume keys belong to the system (silence or snooze). */
    private fun isRingingOrAlarm(): Boolean {
        val am = getSystemService(AUDIO_SERVICE) as? android.media.AudioManager ?: return false
        return am.mode == android.media.AudioManager.MODE_RINGTONE ||
            am.activePlaybackConfigurations.any { it.audioAttributes.usage == AudioAttributes.USAGE_ALARM }
    }

    private fun stepVolumeFromKey(code: Int) {
        val am = getSystemService(AUDIO_SERVICE) as? android.media.AudioManager
        val dir = if (code == KeyEvent.KEYCODE_VOLUME_UP) {
            android.media.AudioManager.ADJUST_RAISE
        } else {
            android.media.AudioManager.ADJUST_LOWER
        }
        runCatching {
            am?.adjustSuggestedStreamVolume(dir, android.media.AudioManager.USE_DEFAULT_STREAM_TYPE, 0)
        }
        showVolumePanelFromKey()
    }

    /** Keys we consume get no system auto-repeat, so a held key is repeated here until key up. */
    private fun startVolumeKeyRepeat(code: Int) {
        volumeRepeatJob?.cancel()
        volumeRepeatJob = mainScope.launch {
            delay(android.view.ViewConfiguration.getLongPressTimeout().toLong())
            // Bounded, in case the key up event is ever lost.
            repeat(MAX_VOLUME_REPEATS) {
                stepVolumeFromKey(code)
                delay(VOLUME_REPEAT_MS)
            }
        }
    }

    private fun showVolumePanelFromKey() {
        if (!android.provider.Settings.canDrawOverlays(this)) return
        runCatching {
            startService(
                Intent(this, VolumeOverlayService::class.java)
                    .putExtra(VolumeOverlayService.EXTRA_FROM_KEY, true),
            )
        }
    }

    private fun handleDoubleTapBack() {
        vibrator.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
        executeBackTapAction(doubleTapBackAction)
    }

    private fun handleTripleTapBack() {
        if (tripleTapBackAction == "none") return
        vibrator.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
        executeBackTapAction(tripleTapBackAction)
    }

    private fun executeBackTapAction(action: String) {
        when (action) {
            "torch"            -> toggleTorch()
            "app"              -> launchApp(doubleTapBackApp)
            "home"             -> performGlobalAction(GLOBAL_ACTION_HOME)
            "recents"          -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "screenshot"       -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            "notifications"    -> if (ccEnabled) {
                openControlCenter(app.spectra.tweaker.features.controlcenter.ControlCenterController.PANEL_NOTIFICATIONS)
            } else {
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            }
            "quick_settings"   -> if (ccEnabled) {
                openControlCenter(app.spectra.tweaker.features.controlcenter.ControlCenterController.PANEL_CONTROLS)
            } else {
                performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            }
            "volume_panel"     -> runCatching { startService(Intent(this, VolumeOverlayService::class.java)) }
            "media_play_pause" -> {
                val am = getSystemService(AUDIO_SERVICE) as? android.media.AudioManager
                am?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
                am?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            }
        }
    }

    private fun handleDoublePower() {
        vibrator.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
        when (doublePowerAction) {
            "flashlight" -> toggleTorch()
            "dnd"        -> toggleDnd()
            "app"        -> launchApp(doublePowerApp)
        }
    }

    private fun executeScreenOffAction(action: String, appPkg: String) {
        when (action) {
            "flashlight" -> toggleTorch()
            "dnd"        -> toggleDnd()
            "app"        -> launchApp(appPkg)
        }
    }

    // Accessibility events
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                if (hapticsEnabled) performTapHaptic()
                if (tapSoundEnabled && tapSoundLoaded && tapSoundId != 0) {
                    soundPool?.play(tapSoundId, 1f, 1f, 1, 0, 1f)
                }
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (hapticsScrollEnabled) performScrollHaptic()
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> handleWindowState(event)
            else -> {}
        }
    }

    /**
     * Window changes: feeds app profiles exactly as before, plus the power dialog logic.
     * Spectra's own menu window and the system power dialog are not real foreground apps, so
     * they are kept away from app profiles (otherwise opening the menu would flip a profile).
     */
    private fun handleWindowState(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString()
        val cls = event.className?.toString()
        val text = event.text.joinToString(" ") { it?.toString().orEmpty() }.trim()
        val ours = pkg == packageName
        val isSystemUi = pkg?.contains("systemui", ignoreCase = true) == true
        val isIme = pkg?.contains("inputmethod", ignoreCase = true) == true ||
            cls?.contains("InputMethod", ignoreCase = true) == true
        val isTransient = cls != null && (
            cls.contains("Dialog", ignoreCase = true) ||
                cls.contains("Popup", ignoreCase = true) ||
                cls.contains("Toast", ignoreCase = true) ||
                cls.contains("Tooltip", ignoreCase = true) ||
                cls.contains("BottomSheet", ignoreCase = true)
            )
        if (!ours && !pkg.isNullOrBlank() && !isSystemUi && !isIme && !isTransient) {
            currentForegroundPkg = pkg
        }

        // Only close Control Center on real navigation (Home, Recents, or a new app launch).
        // Ignore dialogs, IME, SystemUI transient events, and events from the already-open foreground app.
        ccController?.let { cc ->
            if (cc.isShowing && !ours && !pkg.isNullOrBlank() && !isIme && !isTransient &&
                System.currentTimeMillis() - ccOpenedAt > 450L
            ) {
                val isRecents = cls?.contains("Recents", ignoreCase = true) == true ||
                    cls?.contains("Overview", ignoreCase = true) == true
                val isHome = cls?.contains("Launcher", ignoreCase = true) == true || isDefaultHomePackage(pkg)
                val isNewAppLaunch = !isSystemUi && ccOpenedForegroundPkg != null && pkg != ccOpenedForegroundPkg && cc.isOpen
                if (isRecents || isHome || isNewAppLaunch) {
                    cc.requestClose()
                }
            }
        }

        if (ccEnabled && ccEdgeZoneOn && !ours) {
            isStatusBarHiddenOrNull()?.let { ccZone?.setFullscreen(it) }
        }
        if (isSystemUi) {
            app.spectra.tweaker.features.controlcenter.CcDebugState.lastSystemUiEvent.value =
                "${pkg ?: "?"} / ${cls?.substringAfterLast('.') ?: "?"} / ${text.take(40)}"
        }

        // Our own overlay (while showing, or just closed) must not look like a foreground change.
        if (ours && (powerMenu?.isShowing == true || System.currentTimeMillis() - powerMenuClosedAt < 800L)) return

        val learning = PowerDialogDetector.learning.value
        if (learning || powerMenuTrigger == PowerMenuTrigger.COVER || (fakeShutdownEnabled && fakeShutdownAutoTrigger)) {
            PowerDialogDetector.record(pkg, cls, text)
        }

        if (learning) {
            val learned = PowerDialogDetector.learnCandidate(packageName, pkg, cls, text)
            if (learned != null) {
                PowerDialogDetector.signature = learned
                scope.launch {
                    AppPreferences.set(AppPreferences.POWER_MENU_SIG_PKG, learned.pkg)
                    AppPreferences.set(AppPreferences.POWER_MENU_SIG_CLASS, learned.cls)
                    AppPreferences.set(AppPreferences.POWER_MENU_SIG_TEXT, learned.text)
                }
                PowerMenuController.toast(this, "Learned power dialog: ${learned.pkg} / ${learned.cls.substringAfterLast('.')}")
                return
            }
        }

        if (FakeShutdownOverlay.isActive(this) &&
            PowerDialogDetector.matchesOrHeuristic(pkg, cls, allowHeuristic = true, ownPackage = packageName)
        ) {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
            performGlobalAction(GLOBAL_ACTION_BACK)
            return
        }

        // Home, recents or the notification shade must not reveal the phone is not really off.
        if (FakeShutdownOverlay.isActive(this) && !ours) {
            FakeShutdownOverlay.bringToFront(this)
            return
        }

        // Automatic Fake Shutdown intercept when the system power dialog appears.
        if (fakeShutdownEnabled && fakeShutdownAutoTrigger && !ours) {
            val gateOk = fakeShutdownAlwaysActive || (keyguardManager?.isKeyguardLocked == true)
            if (gateOk && PowerDialogDetector.shouldIntercept(
                    pkg = pkg,
                    cls = cls,
                    text = text,
                    busy = fakeShutdownTriggerJob?.isActive == true,
                    allowHeuristic = true,
                    ownPackage = packageName,
                )
            ) {
                triggerFakeShutdownFromDialog()
                return
            }
        }

        if (powerMenuTrigger == PowerMenuTrigger.COVER && !ours) {
            val menuBusy = powerMenu?.isShowing == true || powerMenuBusy
            if (PowerDialogDetector.shouldCover(pkg, cls, text, menuBusy)) {
                showPowerMenu("cover", dismissSystemDialog = true)
                return
            }
            // Same window but not covered now (allowed through, debounced or already covered).
            if (PowerDialogDetector.matches(pkg, cls)) return
        }

        // Control Center: cover or dismiss the system shade when it opens by any route.
        val shadeKind = app.spectra.tweaker.features.controlcenter.CcShadeDetector.classify(
            pkg = pkg,
            cls = cls,
            text = text,
            keyword = ccCoverKeyword,
        )
        if (ccEnabled && ccCoverQs && !ours && shadeKind != app.spectra.tweaker.features.controlcenter.CcShadeDetector.ShadeKind.NONE) {
            if (ccController?.isSessionActive == true) {
                // Dismiss any stock shade that appears while Spectra's panel is already active.
                performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                if (ccQsDismissRetries > 0) ccQsDismissRetries--
                return
            }
            val recentNotifPull = ccLastPullPanel == app.spectra.tweaker.features.controlcenter.ControlCenterController.PANEL_NOTIFICATIONS &&
                System.currentTimeMillis() - ccLastPullAt < 500L
            val echoGuard = System.currentTimeMillis() - ccClosedAt < 250L
            if (!recentNotifPull && !echoGuard) {
                val locked = keyguardManager?.isKeyguardLocked == true
                if (!locked || ccAllowLocked) {
                    val targetPanel = if (shadeKind == app.spectra.tweaker.features.controlcenter.CcShadeDetector.ShadeKind.NOTIFICATION_SHADE &&
                        ccZoneSide == app.spectra.tweaker.features.controlcenter.CcPrefs.ZONE_SPLIT
                    ) {
                        app.spectra.tweaker.features.controlcenter.ControlCenterController.PANEL_NOTIFICATIONS
                    } else {
                        app.spectra.tweaker.features.controlcenter.ControlCenterController.PANEL_CONTROLS
                    }
                    openControlCenter(panel = targetPanel, coverSystemShade = true)
                    return
                }
            }
        }

        if (!ours && !pkg.isNullOrBlank()) {
            app.spectra.tweaker.features.applock.AppLockManager.onForegroundPackageChanged(this, pkg)
        }

    }

    /**
     * Shows the Spectra power menu as an accessibility overlay. [dismissSystemDialog] is used by
     * Cover mode: the system power dialog is closed with Back first, then the screen is captured
     * (so the dialog is not in the blurred background) and the menu is shown.
     */
    fun showPowerMenu(source: String, dismissSystemDialog: Boolean = false) {
        mainScope.launch {
            if (powerMenu?.isShowing == true || powerMenuBusy) return@launch
            powerMenuBusy = true
            try {
                if (dismissSystemDialog) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    delay(320) // let the system dialog finish closing before capturing the screen
                }
                val style = PowerMenuLauncher.loadStyle()
                val backdrop = PowerMenuBackdrop.prepare(windowManager, this@SpectraAccessibilityService, powerMenuForceShotBlur)
                backdrop.note?.let { PowerMenuController.toast(this@SpectraAccessibilityService, it) }
                val controller = PowerMenuController(
                    context = this@SpectraAccessibilityService,
                    windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    openSystemMenu = { openSystemPowerMenu() },
                    onClosed = {
                        powerMenu = null
                        powerMenuClosedAt = System.currentTimeMillis()
                    },
                )
                powerMenu = controller
                if (!controller.show(backdrop, style)) powerMenu = null
                else android.util.Log.i("SpectraPowerMenu", "menu shown (source=$source, backdrop=${backdrop.kind})")
            } catch (e: Exception) {
                powerMenu = null
                PowerMenuController.toast(this@SpectraAccessibilityService, "Power menu failed: ${e.message ?: "unknown error"}")
            } finally {
                powerMenuBusy = false
            }
        }
    }

    /** Locks the screen via AccessibilityService (API 28+, no Device Admin force-lock needed). */
    fun lockScreenNow(): Boolean = performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)

    /**
     * Dismisses the system power dialog with repeated Back / shade-dismiss passes (~8 x 200 ms)
     * and launches Fake Shutdown so the thief sees "Powering off…" instead of the real menu.
     */
    private fun triggerFakeShutdownFromDialog() {
        fakeShutdownTriggerJob?.cancel()
        fakeShutdownTriggerJob = mainScope.launch {
            repeat(2) {
                performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                performGlobalAction(GLOBAL_ACTION_BACK)
                delay(180L)
            }
            FakeShutdownOverlay.show(
                context = this@SpectraAccessibilityService,
                testMode = false,
                maxDurationMin = fakeShutdownMaxDurationMin,
                style = fakeShutdownStyle,
                chargingUi = fakeShutdownChargingUi,
            )
            repeat(6) {
                if (FakeShutdownOverlay.isBlack(this@SpectraAccessibilityService)) return@launch
                performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                performGlobalAction(GLOBAL_ACTION_BACK)
                delay(200L)
            }
        }
    }

    /** Opens the original system power menu and makes sure Cover mode does not catch it again. */
    fun openSystemPowerMenu(): String? {
        PowerDialogDetector.allowSystemDialogOnce()
        return if (performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)) null
        else "Android refused to open the system power menu"
    }

    // Haptics
    private fun performTapHaptic() {
        val amp = hapticsTapIntensity.coerceIn(1, 255)
        val effect = when (hapticsPattern) {
            "Tick"         -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
            "Heavy Click"  -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
            "Double Click" -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
            "Soft"         -> VibrationEffect.createOneShot(8, (amp * 0.4f).toInt().coerceIn(1, 255))
            "Custom"       -> VibrationEffect.createOneShot(20, amp)
            else           -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
        }
        vibrator.vibrate(effect)
    }

    private fun performScrollHaptic() {
        vibrator.vibrate(VibrationEffect.createOneShot(6, hapticsScrollIntensity.coerceIn(1, 255)))
    }

    // Torch
    private fun toggleTorch() {
        try {
            val id = cameraManager.cameraIdList.firstOrNull {
                cameraManager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            torchOn = !torchOn
            cameraManager.setTorchMode(id, torchOn)
        } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("SpectraAccessibilityService", "Handled Exception", e) }
    }

    // DND
    private fun toggleDnd() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm?.isNotificationPolicyAccessGranted == true) {
                val current = nm.currentInterruptionFilter
                nm.setInterruptionFilter(
                    if (current == NotificationManager.INTERRUPTION_FILTER_ALL)
                        NotificationManager.INTERRUPTION_FILTER_NONE
                    else NotificationManager.INTERRUPTION_FILTER_ALL
                )
            }
        } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("SpectraAccessibilityService", "Handled Exception", e) }
    }

    // App launch
    private fun launchApp(packageName: String) {
        if (packageName.isBlank()) return
        try {
            startActivity(packageManager.getLaunchIntentForPackage(packageName)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) } ?: return)
        } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("SpectraAccessibilityService", "Handled Exception", e) }
    }

    // Sound
    private fun reloadTapSound(uri: String) {
        if (uri.isBlank()) { tapSoundId = 0; tapSoundLoaded = false; return }
        tapSoundLoaded = false; tapSoundId = 0
        try {
            val parsedUri = Uri.parse(uri)
            val sp = soundPool ?: return
            tapSoundId = if (parsedUri.scheme == "content") {
                val afd = contentResolver.openAssetFileDescriptor(parsedUri, "r") ?: return
                sp.load(afd.fileDescriptor, afd.startOffset, afd.length, 1).also { afd.close() }
            } else sp.load(parsedUri.path, 1)
        } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("SpectraAccessibilityService", "Handled Exception", e) }
    }

    private fun playLockSound(uri: String) {
        if (uri.isBlank()) return
        mainScope.launch {
            try {
                val parsedUri = Uri.parse(uri)
                val vol = (audioManager.getStreamVolume(AudioManager.STREAM_RING).toFloat() /
                           audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)).coerceIn(0f, 1f)
                MediaPlayer().apply {
                    setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    if (parsedUri.scheme == "content") setDataSource(applicationContext, parsedUri)
                    else setDataSource(uri)
                    setVolume(vol, vol); prepare()
                    setOnCompletionListener { release() }; start()
                }
            } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("SpectraAccessibilityService", "Handled Exception", e) }
        }
    }

    fun playSound(uri: String) = playLockSound(uri)

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotation, theme or a size change: release and re-warm at the new config/dimensions.
        ccController?.release()
        ccController = null
        if (ccEnabled) mainScope.launch { ensureWarmControlCenter() }
    }

    private fun isStatusBarHiddenOrNull(): Boolean? {
        val winList = runCatching { windows }.getOrNull()
        // Without flagRetrieveInteractiveWindows, windows is empty; do not treat that as fullscreen.
        if (winList.isNullOrEmpty()) return null
        val hasStatusBarWindow = winList.any { w ->
            w.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM &&
                android.graphics.Rect().also { w.getBoundsInScreen(it) }.let { r ->
                    r.top <= 4 && r.height() in 10..260 && r.width() > 200
                }
        }
        return !hasStatusBarWindow
    }

    private fun isDefaultHomePackage(pkg: String): Boolean = try {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = packageManager.resolveActivity(intent, 0)
        res?.activityInfo?.packageName == pkg
    } catch (_: Exception) {
        false
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        powerMenu?.dismiss(); powerMenu = null
        ccController?.release(); ccController = null
        ccZone?.hide(); ccZone = null
        app.spectra.tweaker.features.controlcenter.CcPassThroughTrigger.stop(this)
        app.spectra.tweaker.features.controlcenter.CcShadeSuppressor.stop(this)
        try { unregisterReceiver(screenReceiver) } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("SpectraAccessibilityService", "Handled Exception", e) }
        unregisterCallVibration()
        unregisterPixelExtrasListeners()
        scope.cancel(); mainScope.cancel()
        soundPool?.release(); soundPool = null
        super.onDestroy()
    }

    companion object {
        var instance: SpectraAccessibilityService? = null
    }
}
