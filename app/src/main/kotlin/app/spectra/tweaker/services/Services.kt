// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.services

import android.app.*
import android.content.*
import android.os.*
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.camera.TwistCameraManager
import app.spectra.tweaker.features.charging.ChargingAnimationManager
import app.spectra.tweaker.features.charging.ChargingSoundManager
import app.spectra.tweaker.features.chargelimit.ChargeLimitManager
import app.spectra.tweaker.features.flipdnd.FlipToDndManager
import app.spectra.tweaker.features.flows.FlowCodec
import app.spectra.tweaker.features.flows.FlowEngine
import app.spectra.tweaker.features.keepon.KeepScreenOnTileService
import app.spectra.tweaker.features.musiclight.MusicLightManager
import app.spectra.tweaker.features.musicleveler.MusicLevelerOverlayService
import app.spectra.tweaker.features.quarantine.InstallQuarantineManager
import app.spectra.tweaker.features.securitymotion.SecurityMotionManager
import app.spectra.tweaker.features.temppermissions.TempGrantCodec
import app.spectra.tweaker.features.temppermissions.TempPermissions
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.features.torch.ShakeTorchManager
import app.spectra.tweaker.features.volumebooster.VolumeBoosterManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class SpectraForegroundService : Service() {

    private lateinit var shakeTorchManager:     ShakeTorchManager
    private lateinit var twistCameraManager:    TwistCameraManager
    private lateinit var musicLightManager:     MusicLightManager
    private lateinit var chargingSoundManager:  ChargingSoundManager
    private lateinit var chargingAnimManager:   ChargingAnimationManager
    private lateinit var flipToDndManager:      FlipToDndManager
    private lateinit var volumeBoosterManager:  VolumeBoosterManager
    private lateinit var securityMotionManager: SecurityMotionManager
    private lateinit var chargeLimitManager:    ChargeLimitManager
    private lateinit var flowEngine:            FlowEngine
    private lateinit var quarantineManager:     InstallQuarantineManager

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // Tracks observation job to prevent stacking duplicate collectors on multiple onStartCommand calls
    private var observeJob: Job? = null

    // BUG FIX: auto-update used delay() inside collect{} stacking on every emit.
    // Use a dedicated cancellable Job instead.
    private var autoUpdateJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        shakeTorchManager     = ShakeTorchManager(this)
        twistCameraManager    = TwistCameraManager(this)
        musicLightManager     = MusicLightManager(this)
        chargingSoundManager  = ChargingSoundManager(this)
        chargingAnimManager   = ChargingAnimationManager(this)
        flipToDndManager      = FlipToDndManager(this)
        volumeBoosterManager  = VolumeBoosterManager(this)
        securityMotionManager = SecurityMotionManager(this)
        chargeLimitManager    = ChargeLimitManager(this)
        flowEngine            = FlowEngine(this)
        quarantineManager     = InstallQuarantineManager(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        promoteToForeground()
        if (observeJob == null || observeJob?.isActive != true) {
            observePreferences()
        }
        return START_STICKY
    }

    // Android 14+/targetSdk 34+: the microphone FGS type requires RECORD_AUDIO to be granted
    // AND the app to be in a while-in-use eligible state (not boot/background). Declaring it
    // unconditionally crashed with SecurityException. Add it only when valid, and fall back.
    private fun promoteToForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification)
            return
        }
        val special = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        val micGranted = androidx.core.content.ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (micGranted) {
            try {
                androidx.core.app.ServiceCompat.startForeground(
                    this, NOTIF_ID, notification,
                    special or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
                return
            } catch (_: Exception) {
                // Not eligible for mic FGS right now (started from background, or from a boot
                // broadcast on Android 15+). That throws SecurityException or
                // ForegroundServiceStartNotAllowedException - fall through to specialUse only.
            }
        }
        try {
            androidx.core.app.ServiceCompat.startForeground(this, NOTIF_ID, notification, special)
        } catch (e: Exception) {
            stopSelf()
        }
    }

    private fun observePreferences() {
        observeJob?.cancel()
        observeJob = scope.launch {
            launch { AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false).collect { if (it) shakeTorchManager.start() else shakeTorchManager.stop() } }
            launch { AppPreferences.get(AppPreferences.SHAKE_SENSITIVITY, 12f).collect { shakeTorchManager.setSensitivity(it) } }
            launch { AppPreferences.get(AppPreferences.SHAKE_PROXIMITY_ENABLED, false).collect { shakeTorchManager.setProximityEnabled(it) } }
            launch { AppPreferences.get(AppPreferences.TWIST_CAMERA_ENABLED, false).collect { if (it) twistCameraManager.start() else twistCameraManager.stop() } }
            launch { AppPreferences.get(AppPreferences.TWIST_SENSITIVITY, 3.5f).collect { twistCameraManager.setSensitivity(it) } }
            launch { AppPreferences.get(AppPreferences.TWIST_PROXIMITY_ENABLED, false).collect { twistCameraManager.setProximityEnabled(it) } }
            launch {
                AppPreferences.get(AppPreferences.MUSIC_LIGHT_ENABLED, false).collect { lightEnabled ->
                    val vibEnabled = AppPreferences.get(AppPreferences.MUSIC_VIBRATE_ENABLED, false).first()
                    if (lightEnabled || vibEnabled) {
                        musicLightManager.lightEnabled = lightEnabled
                        musicLightManager.vibrationEnabled = vibEnabled
                        musicLightManager.start()
                    } else musicLightManager.stop()
                }
            }
            launch {
                AppPreferences.get(AppPreferences.MUSIC_VIBRATE_ENABLED, false).collect { vibEnabled ->
                    musicLightManager.vibrationEnabled = vibEnabled
                    val lightEnabled = AppPreferences.get(AppPreferences.MUSIC_LIGHT_ENABLED, false).first()
                    if (vibEnabled || lightEnabled) {
                        musicLightManager.lightEnabled = lightEnabled
                        musicLightManager.start()
                    } else {
                        musicLightManager.stop()
                    }
                }
            }
            launch { AppPreferences.get(AppPreferences.MUSIC_LIGHT_SENSITIVITY, 0.35f).collect { musicLightManager.sensitivity = it } }
            // FIX: UI saves blinkSpeed to MUSIC_SPEED_SENSITIVITY; observe the correct key
            launch { AppPreferences.get(AppPreferences.MUSIC_SPEED_SENSITIVITY, 1.0f).collect { musicLightManager.blinkSpeed = it } }
            launch { AppPreferences.get(AppPreferences.MUSIC_BLINK_DURATION_MS, 80).collect { musicLightManager.blinkDurationMs = it } }
            launch { AppPreferences.get(AppPreferences.MUSIC_VIBRATION_INTENSITY, 160).collect { musicLightManager.vibrationIntensity = it } }
            launch { AppPreferences.get(AppPreferences.KEEP_SCREEN_ON_ENABLED, false).collect { if (it) KeepScreenOnTileService.acquireWakeLock(applicationContext) else KeepScreenOnTileService.releaseWakeLock() } }
            launch { AppPreferences.get(AppPreferences.CHARGING_SOUND_ENABLED, false).collect { if (it) chargingSoundManager.start() else chargingSoundManager.stop() } }
            // New: Charging Animation — defaults false so no drain on first install
            launch { AppPreferences.get(AppPreferences.CHARGING_ANIMATION_ENABLED, false).collect { if (it) chargingAnimManager.start() else chargingAnimManager.stop() } }
            launch { AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false).collect { if (it) flipToDndManager.start() else flipToDndManager.stop() } }
            launch {
                AppPreferences.get(AppPreferences.VOLUME_BOOST_ENABLED, false).collect { enabled ->
                    val level = AppPreferences.get(AppPreferences.VOLUME_BOOST_LEVEL, 300).first()
                    volumeBoosterManager.setBoost(enabled, level)
                }
            }
            launch {
                AppPreferences.get(AppPreferences.VOLUME_BOOST_LEVEL, 300).collect { level ->
                    val enabled = AppPreferences.get(AppPreferences.VOLUME_BOOST_ENABLED, false).first()
                    if (enabled) volumeBoosterManager.setBoost(true, level)
                }
            }
            launch {
                AppPreferences.get(AppPreferences.SECURITY_MOTION_ENABLED, false).collect { enabled ->
                    if (enabled) {
                        val sens = AppPreferences.get(AppPreferences.SECURITY_MOTION_SENSITIVITY, 0.5f).first()
                        securityMotionManager.sensitivity = sens
                        securityMotionManager.onMotionDetected = {
                            val nm = getSystemService(NotificationManager::class.java)
                            nm?.notify(SECURITY_NOTIF_ID,
                                NotificationCompat.Builder(applicationContext, SpectraApp.CHANNEL_ALERTS)
                                    .setContentTitle("⚠️ Motion Detected!")
                                    .setContentText("Device was moved or tampered with.")
                                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                                    .setAutoCancel(true).build())
                        }
                        securityMotionManager.start()
                    } else securityMotionManager.stop()
                }
            }
            launch { AppPreferences.get(AppPreferences.FLOWS_JSON, "").collect { flowEngine.update(FlowCodec.decode(it)) } }
            // Retry revoking expired temporary permissions as soon as Shizuku is available
            launch { ShizukuManager.readyFlow.collect { if (it) TempPermissions.sweep(applicationContext) } }
            launch { AppPreferences.get(AppPreferences.QUARANTINE_ENABLED, false).collect { if (it) quarantineManager.start() else quarantineManager.stop() } }
            launch { AppPreferences.get(AppPreferences.CHARGE_LIMIT_ENABLED, false).collect { if (it) chargeLimitManager.start() else chargeLimitManager.stop() } }
            launch { AppPreferences.get(AppPreferences.MUSIC_LEVELER_ENABLED, false).collect { if (it) MusicLevelerOverlayService.start(applicationContext) else MusicLevelerOverlayService.stop(applicationContext) } }
            // BUG FIX: use dedicated cancellable Job for auto-update delay
            launch {
                AppPreferences.get(AppPreferences.AUTO_UPDATE_ENABLED, false).collect { enabled ->
                    autoUpdateJob?.cancel()
                    if (!enabled) return@collect
                    val intervalHours = AppPreferences.get(AppPreferences.AUTO_UPDATE_INTERVAL_HOURS, 24).first()
                    autoUpdateJob = scope.launch {
                        delay(intervalHours * 60 * 60 * 1000L)
                        try {
                            val result = app.spectra.tweaker.features.appupdater.AppUpdaterHelper.checkSelfUpdate(applicationContext)
                            if (result?.hasUpdate == true) {
                                val nm = getSystemService(NotificationManager::class.java)
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(result.downloadUrl)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                val pi = android.app.PendingIntent.getActivity(applicationContext, 0, intent, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
                                nm?.notify(UPDATE_NOTIF_ID, NotificationCompat.Builder(applicationContext, SpectraApp.CHANNEL_ALERTS)
                                    .setContentTitle("🔄 Update Available!").setContentText("Spectra v${result.latestVersion} is ready")
                                    .setSmallIcon(android.R.drawable.stat_sys_download).setPriority(NotificationCompat.PRIORITY_DEFAULT).setAutoCancel(true).setContentIntent(pi).build())
                            }
                        } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("Services", "Handled Exception", e) }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy(); scope.cancel()
        shakeTorchManager.stop(); twistCameraManager.stop(); musicLightManager.stop()
        chargingSoundManager.stop(); chargingAnimManager.stop(); flipToDndManager.stop()
        volumeBoosterManager.release(); securityMotionManager.stop(); chargeLimitManager.stop()
        flowEngine.stop(); quarantineManager.stop()
        KeepScreenOnTileService.releaseWakeLock()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, SpectraApp.CHANNEL_FOREGROUND)
            .setContentTitle("Spectra Active")
            .setContentText("Gesture & feature monitoring running")
            .setSmallIcon(android.R.drawable.ic_menu_manage).setOngoing(true).build()

    companion object {
        private const val NOTIF_ID          = 1001
        private const val SECURITY_NOTIF_ID = 1002
        private const val UPDATE_NOTIF_ID   = 1003

        fun start(context: Context) {
            val intent = Intent(context, SpectraForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun stop(context: Context) = context.stopService(Intent(context, SpectraForegroundService::class.java))
    }
}

// Boot Receiver
// BUG FIX: was starting service unconditionally on every boot — wasted battery
// even when all features were disabled. Now only starts if at least one
// sensor/background feature is enabled.
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val bootActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
        )
        if (intent.action !in bootActions) return

        // Re-apply the saved GPU renderer: debug.hwui.renderer is runtime-only and resets on reboot.
        // Done via WorkManager because waiting for Shizuku can outlive a broadcast's time limit.
        try {
            androidx.work.WorkManager.getInstance(context).enqueueUniqueWork(
                "renderer_restore_on_boot",
                androidx.work.ExistingWorkPolicy.REPLACE,
                androidx.work.OneTimeWorkRequestBuilder<app.spectra.tweaker.features.renderer.RendererRestoreWorker>()
                    .setInitialDelay(20, java.util.concurrent.TimeUnit.SECONDS)
                    .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
            )
        } catch (_: Exception) {
        }

        try {
            androidx.work.WorkManager.getInstance(context).enqueueUniqueWork(
                "oplus_effects_restore_on_boot",
                androidx.work.ExistingWorkPolicy.REPLACE,
                androidx.work.OneTimeWorkRequestBuilder<app.spectra.tweaker.features.flagship.OplusEffectsRestoreWorker>()
                    .setInitialDelay(25, java.util.concurrent.TimeUnit.SECONDS)
                    .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
            )
        } catch (_: Exception) {
        }


        // Re-apply the saved Chromatica theme (waits for Shizuku, so it runs in WorkManager).
        try {
            androidx.work.WorkManager.getInstance(context).enqueueUniqueWork(
                "chromatica_restore_on_boot",
                androidx.work.ExistingWorkPolicy.REPLACE,
                androidx.work.OneTimeWorkRequestBuilder<app.spectra.tweaker.features.chromatica.ChromaticaRestoreWorker>()
                    .setInitialDelay(20, java.util.concurrent.TimeUnit.SECONDS)
                    .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
            )
        } catch (_: Exception) {
        }

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
          try {
            val flowsEnabled = FlowCodec.decode(AppPreferences.get(AppPreferences.FLOWS_JSON, "").first())
                .any { it.enabled }
            val anyEnabled = listOf(
                AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED,        false).first(),
                AppPreferences.get(AppPreferences.TWIST_CAMERA_ENABLED,       false).first(),
                AppPreferences.get(AppPreferences.MUSIC_LIGHT_ENABLED,        false).first(),
                AppPreferences.get(AppPreferences.MUSIC_VIBRATE_ENABLED,      false).first(),
                AppPreferences.get(AppPreferences.CHARGING_SOUND_ENABLED,     false).first(),
                AppPreferences.get(AppPreferences.CHARGING_ANIMATION_ENABLED, false).first(),
                AppPreferences.get(AppPreferences.FLIP_DND_ENABLED,           false).first(),
                AppPreferences.get(AppPreferences.VOLUME_BOOST_ENABLED,       false).first(),
                AppPreferences.get(AppPreferences.SECURITY_MOTION_ENABLED,    false).first(),
                AppPreferences.get(AppPreferences.CHARGE_LIMIT_ENABLED,       false).first(),
                AppPreferences.get(AppPreferences.MUSIC_LEVELER_ENABLED,      false).first(),
                AppPreferences.get(AppPreferences.KEEP_SCREEN_ON_ENABLED,     false).first(),
                AppPreferences.get(AppPreferences.AUTO_UPDATE_ENABLED,        false).first(),
                AppPreferences.get(AppPreferences.QUARANTINE_ENABLED,         false).first(),
                TempGrantCodec.decode(AppPreferences.get(AppPreferences.TEMP_PERMS_JSON, "").first()).isNotEmpty(),
                flowsEnabled,
            ).any { it }

            if (anyEnabled) {
                try {
                    SpectraForegroundService.start(context)
                } catch (_: Exception) {
                    // Background FGS start can be refused on some OEM builds; don't crash the receiver process.
                }
            }
          } finally {
            pending.finish()
          }
        }
    }
}
