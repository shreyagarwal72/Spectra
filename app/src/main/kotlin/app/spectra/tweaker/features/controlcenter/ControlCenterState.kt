// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.UiModeManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.database.ContentObserver
import android.graphics.Bitmap
import android.hardware.SensorPrivacyManager
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserManager
import android.view.Display
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import app.spectra.tweaker.features.hotspot.HotspotManagerHelper
import app.spectra.tweaker.services.SpectraNotificationListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Everything the panel shows, read in one go. Plain values, so the UI only re-reads on change. */
data class CcSnapshot(
    val wifiOn: Boolean = false,
    val wifiSsid: String? = null,
    val dataOn: Boolean = false,
    val dataNetworkLabel: String? = null,
    val bluetoothOn: Boolean = false,
    val bluetoothConnecting: Boolean = false,
    val bluetoothDevice: String? = null,
    val bluetoothDeviceCount: Int = 0,
    val dndOn: Boolean = false,
    val torchOn: Boolean = false,
    val torchAvailable: Boolean = true,
    val torchLevel: Int = 0,
    val torchMaxLevel: Int = 1,
    val torchStrengthPercent: Int = 0,
    val airplaneOn: Boolean = false,
    val dataSaverOn: Boolean = false,
    val autoRotateOn: Boolean = false,
    val locationOn: Boolean = false,
    val saverOn: Boolean = false,
    val darkOn: Boolean = false,
    val darkScheduleLabel: String? = null,
    val nfcOn: Boolean = false,
    val inversionOn: Boolean = false,
    val colorCorrectionOn: Boolean = false,
    val nightLightOn: Boolean = false,
    val extraDimOn: Boolean = false,
    val oneHandedOn: Boolean = false,
    val micBlocked: Boolean = false,
    val cameraBlocked: Boolean = false,
    val hasWorkProfile: Boolean = false,
    val workProfileOn: Boolean = false,
    val nextAlarm: String? = null,
    val fontScale: Float = 1f,
    val brightness: Float = 0.5f,
    val autoBrightness: Boolean = false,
    val ringerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    val volume: Float = 0.5f,
    val batteryPercent: Int = 100,
    val charging: Boolean = false,
    /** Estimated time to full charge in ms, or -1 when unknown / not charging. */
    val chargeTimeMs: Long = -1L,
    /** Name of the active Do Not Disturb mode, or null when off. */
    val dndModeName: String? = null,
)

/**
 * Keeps [snapshot] in sync with the real system state while the panel is on screen. It listens
 * (broadcasts, settings observers, network and torch callbacks) instead of polling, and stops
 * listening as soon as the panel is closed.
 */
class CcStateHolder(context: Context) {
    private val app: Context = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main +
            kotlinx.coroutines.CoroutineExceptionHandler { _, _ -> }
    )

    val snapshot = mutableStateOf(cachedSnapshot ?: CcSnapshot())
    val hotspotOn = mutableStateOf(false)
    val hotspotDeviceCount = mutableStateOf(0)
    @Volatile private var btConnecting = false

    /** Taps show their result at once; this holds that guess until the system confirms (or 2.5 s pass). */
    private val overrides = mutableStateMapOf<String, Boolean>()
    private val overrideExpiry = HashMap<String, Long>()

    private val wifi = app.getSystemService(WifiManager::class.java)
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val audio = app.getSystemService(AudioManager::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val power = app.getSystemService(PowerManager::class.java)
    private val location = app.getSystemService(LocationManager::class.java)
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val camera = app.getSystemService(CameraManager::class.java)
    private val telephony = app.getSystemService(TelephonyManager::class.java)
    private val bluetooth: BluetoothAdapter? =
        app.getSystemService(BluetoothManager::class.java)?.adapter
    private val nfc: NfcAdapter? = try { NfcAdapter.getDefaultAdapter(app) } catch (_: Exception) { null }

    private val hasFlash = app.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
    private val hasTelephony = app.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)

    private var started = false
    @Volatile private var torch = false
    private val activeTorchIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val unavailableTorchIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val torchLevels = java.util.concurrent.ConcurrentHashMap<String, Int>()

    fun isSupported(id: String): Boolean = when (id) {
        CcTiles.NFC -> nfc != null
        CcTiles.DATA -> hasTelephony
        CcTiles.FLASHLIGHT -> hasFlash
        CcTiles.BLUETOOTH -> bluetooth != null
        CcTiles.MIC_ACCESS, CcTiles.CAMERA_ACCESS -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        CcTiles.WORK_PROFILE -> snapshot.value.hasWorkProfile
        CcTiles.NOTES -> app.packageManager.resolveActivity(android.content.Intent("android.intent.action.CREATE_NOTE"), 0) != null
        CcTiles.QR_SCANNER, CcTiles.DEVICE_CONTROLS, CcTiles.WALLET, CcTiles.RECORD_ISSUE, CcTiles.HEARING_DEVICES ->
            CcActions.detailsIntent(id)?.let { app.packageManager.resolveActivity(it, 0) != null } == true
        else -> true
    }

    /** Pixel SystemUI runtime availability conditions (Tile.STATE_UNAVAILABLE). */
    fun isAvailable(id: String): Boolean {
        val s = snapshot.value
        return when (id) {
            CcTiles.SAVER -> !s.charging
            CcTiles.DARK -> !s.saverOn
            CcTiles.HOTSPOT -> !s.airplaneOn && !s.dataSaverOn
            CcTiles.DATA -> hasTelephony && !s.airplaneOn
            CcTiles.FLASHLIGHT -> hasFlash && s.torchAvailable
            CcTiles.NFC -> nfc != null
            CcTiles.BLUETOOTH -> bluetooth != null
            CcTiles.MIC_ACCESS, CcTiles.CAMERA_ACCESS -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            CcTiles.WORK_PROFILE -> s.hasWorkProfile
            else -> true
        }
    }

    fun unavailableSubtitle(id: String): String {
        val s = snapshot.value
        return when (id) {
            CcTiles.DARK -> if (s.saverOn) "Battery Saver" else "Unavailable"
            CcTiles.HOTSPOT -> if (s.dataSaverOn && !s.airplaneOn) "Data saver is on" else "Unavailable"
            else -> "Unavailable"
        }
    }

    // ---- reading ---------------------------------------------------------------------------

    fun isOn(id: String): Boolean = overrides[id] ?: rawOn(id)

    private fun rawOn(id: String): Boolean {
        val s = snapshot.value
        return when (id) {
            CcTiles.INTERNET -> s.wifiOn
            CcTiles.DATA -> s.dataOn && !s.airplaneOn
            CcTiles.BLUETOOTH -> s.bluetoothOn
            CcTiles.DND -> s.dndOn
            CcTiles.FLASHLIGHT -> s.torchOn
            CcTiles.AIRPLANE -> s.airplaneOn
            CcTiles.ROTATE -> s.autoRotateOn
            CcTiles.LOCATION -> s.locationOn
            CcTiles.SAVER -> s.saverOn
            CcTiles.DARK -> s.darkOn
            CcTiles.NFC -> s.nfcOn
            CcTiles.INVERSION -> s.inversionOn
            CcTiles.COLOR_CORRECTION -> s.colorCorrectionOn
            CcTiles.NIGHT_LIGHT -> s.nightLightOn
            CcTiles.EXTRA_DIM -> s.extraDimOn
            CcTiles.ONE_HANDED -> s.oneHandedOn
            CcTiles.MIC_ACCESS -> !s.micBlocked
            CcTiles.CAMERA_ACCESS -> !s.cameraBlocked
            CcTiles.WORK_PROFILE -> s.workProfileOn
            CcTiles.RINGER_MODE -> s.ringerMode == AudioManager.RINGER_MODE_NORMAL
            CcTiles.AUTO_BRIGHTNESS -> s.autoBrightness
            CcTiles.HOTSPOT -> hotspotOn.value
            CcTiles.PRIVATE_DNS -> runCatching {
                Settings.Global.getString(app.contentResolver, "private_dns_mode").let { it != null && it != "off" }
            }.getOrDefault(false)
            else -> false
        }
    }

    /** The second line of a wide tile. Empty means "show only the title". */
    fun subtitle(id: String): String {
        val s = snapshot.value
        val on = isOn(id)
        return when (id) {
            CcTiles.INTERNET -> when {
                on -> s.wifiSsid ?: "On"
                s.dataOn && !s.airplaneOn -> s.dataNetworkLabel ?: "Mobile data"
                s.airplaneOn -> "Airplane mode"
                else -> "Off"
            }
            CcTiles.DATA -> when {
                s.airplaneOn -> "Airplane mode"
                on -> s.dataNetworkLabel ?: "On"
                else -> "Off"
            }
            CcTiles.BLUETOOTH -> when {
                s.bluetoothConnecting -> "Connecting..."
                on && s.bluetoothDeviceCount > 1 -> "${s.bluetoothDeviceCount} devices"
                on -> s.bluetoothDevice ?: "On"
                else -> "Off"
            }
            CcTiles.DARK -> s.darkScheduleLabel ?: if (on) "On" else "Off"
            CcTiles.HOTSPOT -> when {
                on && hotspotDeviceCount.value == 1 -> "1 device"
                on && hotspotDeviceCount.value > 1 -> "${hotspotDeviceCount.value} devices"
                on -> "On"
                else -> "Off"
            }
            CcTiles.FLASHLIGHT -> if (on) {
                if (s.torchMaxLevel > 1 && s.torchStrengthPercent > 0) "${s.torchStrengthPercent}%" else "On"
            } else "Off"
            CcTiles.ALARM -> "Alarm: " + (s.nextAlarm ?: "No alarm set")
            CcTiles.DND -> if (on) (s.dndModeName ?: "On") else "Off"
            CcTiles.RINGER_MODE -> when (s.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> "Silent"
                AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                else -> "Sound"
            }
            CcTiles.AUTO_BRIGHTNESS -> if (s.autoBrightness) "On" else "Off"
            CcTiles.SCREENSHOT -> "Capture screen"
            CcTiles.CAST -> "Tap to cast"
            CcTiles.SCREEN_RECORD -> {
                val recording = CcNotificationStore.items.value.any {
                    it.pkg == "com.android.systemui" &&
                        (it.title.contains("Recording", ignoreCase = true) || it.text.contains("Recording", ignoreCase = true))
                }
                if (recording) "Recording" else "Tap to record"
            }
            CcTiles.FONT -> "${(s.fontScale * 100f).roundToInt()}%"
            CcTiles.MIC_ACCESS, CcTiles.CAMERA_ACCESS -> if (on) "Available" else "Blocked"
            CcTiles.WORK_PROFILE -> if (on) "On" else "Paused"
            CcTiles.LOCK, CcTiles.POWER,
            CcTiles.DEVICE_CONTROLS, CcTiles.QR_SCANNER -> ""
            else -> if (on) "On" else "Off"
        }
    }

    /** Shows the expected result of a tap immediately. */
    fun setOptimistic(id: String, value: Boolean) {
        overrides[id] = value
        overrideExpiry[id] = SystemClock.uptimeMillis() + OPTIMISTIC_MS
        main.postDelayed({ expireOverrides() }, OPTIMISTIC_MS + 50)
    }

    fun clearOptimistic(id: String) {
        overrides.remove(id)
        overrideExpiry.remove(id)
    }

    private fun expireOverrides() {
        val now = SystemClock.uptimeMillis()
        for (id in overrideExpiry.keys.toList()) {
            if ((overrideExpiry[id] ?: 0L) <= now) clearOptimistic(id)
        }
    }

    // ---- lifecycle -------------------------------------------------------------------------

    private val refreshRunnable = Runnable { refreshNow() }

    // ---- brightness sync -------------------------------------------------------------------

    /** While the user drags (and briefly after release) our own value wins over system echoes. */
    @Volatile private var brightnessHoldUntil = 0L

    /** Call from the main thread with the slider value the user just set. */
    fun holdBrightness(value: Float, holdMs: Long = 700L) {
        brightnessHoldUntil = SystemClock.uptimeMillis() + holdMs
        if (snapshot.value.brightness != value) snapshot.value = snapshot.value.copy(brightness = value)
    }

    /** True while a finger is on the brightness slider; system echoes are ignored the whole time. */
    @Volatile private var brightnessDragging = false

    fun setBrightnessDragging(active: Boolean) {
        brightnessDragging = active
        if (!active) holdBrightness(snapshot.value.brightness, 900L)
    }

    private fun brightnessHeld() = brightnessDragging || SystemClock.uptimeMillis() < brightnessHoldUntil

    /** Pulls brightness + adaptive mode from the system unless the user is mid-gesture. */
    private fun syncBrightness() {
        val auto = CcBrightness.isAuto(app)
        val cur = snapshot.value
        val b = if (brightnessHeld()) cur.brightness else CcBrightness.read(app)
        if (b != cur.brightness || auto != cur.autoBrightness) {
            snapshot.value = cur.copy(brightness = b, autoBrightness = auto)
        }
        // Re-check once the hold ends so we land on the system's final value.
        if (brightnessHeld() && !brightnessDragging) {
            main.removeCallbacks(brightnessRecheck)
            main.postDelayed(brightnessRecheck, (brightnessHoldUntil - SystemClock.uptimeMillis()).coerceAtLeast(0L) + 20L)
        }
    }

    private val brightnessRecheck = Runnable { syncBrightness() }

    /**
     * Fires for every real brightness change on Android 12+ — including SystemUI's own slider,
     * adaptive brightness moving on its own, and other apps — even when no setting is written.
     */
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) syncBrightness()
        }
    }

    fun requestRefresh(delayMs: Long = 60L) {
        main.removeCallbacks(refreshRunnable)
        main.postDelayed(refreshRunnable, delayMs)
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED) {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE, -1)
                btConnecting = state == BluetoothAdapter.STATE_CONNECTING
            }
            requestRefresh()
        }
    }

    private val observer = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = requestRefresh()
        override fun onChange(selfChange: Boolean, uri: android.net.Uri?) {
            val key = uri?.lastPathSegment
            if (key == Settings.System.SCREEN_BRIGHTNESS ||
                key == "screen_brightness_float" ||
                key == Settings.System.SCREEN_BRIGHTNESS_MODE ||
                key == "screen_auto_brightness_adj"
            ) {
                syncBrightness()
            } else {
                requestRefresh()
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = requestRefresh()
        override fun onLost(network: Network) = requestRefresh()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = requestRefresh()
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            unavailableTorchIds.remove(cameraId)
            if (enabled) activeTorchIds.add(cameraId) else activeTorchIds.remove(cameraId)
            torch = activeTorchIds.isNotEmpty()
            requestRefresh(0L)
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            unavailableTorchIds.add(cameraId)
            activeTorchIds.remove(cameraId)
            torch = activeTorchIds.isNotEmpty()
            requestRefresh(0L)
        }

        override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
            torchLevels[cameraId] = newStrengthLevel
            requestRefresh(0L)
        }
    }

    private val audioDeviceCallback = object : android.media.AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = requestRefresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = requestRefresh()
    }

    @Suppress("DEPRECATION")
    fun start() {
        if (started) return
        started = true

        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(LocationManager.MODE_CHANGED_ACTION)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(ConnectivityManager.ACTION_RESTRICT_BACKGROUND_CHANGED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                app.registerReceiver(receiver, filter)
            }
        } catch (_: Exception) {
        }

        val cr = app.contentResolver
        listOf(
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
            Settings.System.getUriFor("screen_brightness_float"),
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE),
            Settings.System.getUriFor("screen_auto_brightness_adj"),
            Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
            Settings.System.getUriFor(Settings.System.FONT_SCALE),
            Settings.Global.getUriFor("mobile_data"),
            Settings.Global.getUriFor("low_power"),
            Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED),
            Settings.Secure.getUriFor("accessibility_display_daltonizer_enabled"),
            Settings.Secure.getUriFor("night_display_activated"),
            Settings.Secure.getUriFor("reduce_bright_colors_activated"),
            Settings.Secure.getUriFor("one_handed_mode_enabled"),
        ).forEach { runCatching { cr.registerContentObserver(it, false, observer) } }

        runCatching { connectivity.registerDefaultNetworkCallback(networkCallback, main) }
        runCatching { camera.registerTorchCallback(torchCallback, main) }
        runCatching { audio.registerAudioDeviceCallback(audioDeviceCallback, main) }
        runCatching {
            val dm = app.getSystemService(DisplayManager::class.java)
            // Android 14+: brightness events are opt-in via a hidden flag overload
            // (EVENT_FLAG_DISPLAY_CHANGED = 1<<2, EVENT_FLAG_DISPLAY_BRIGHTNESS = 1<<3).
            val withFlags = Build.VERSION.SDK_INT >= 34 && runCatching {
                org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(
                    DisplayManager::class.java, dm, "registerDisplayListener",
                    displayListener, main, (1L shl 2) or (1L shl 3),
                )
            }.isSuccess
            if (!withFlags) dm.registerDisplayListener(displayListener, main)
        }

        refreshNow()
    }

    fun stop() {
        if (!started) return
        started = false
        main.removeCallbacksAndMessages(null)
        runCatching { app.unregisterReceiver(receiver) }
        runCatching { app.contentResolver.unregisterContentObserver(observer) }
        runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
        runCatching { camera.unregisterTorchCallback(torchCallback) }
        runCatching { audio.unregisterAudioDeviceCallback(audioDeviceCallback) }
        runCatching { app.getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener) }
        scope.coroutineContext.cancelChildren()
    }

    /** Asks the hotspot state (a shell call, so off the main thread). Only call when the tile is in use. */
    fun refreshHotspot() {
        scope.launch(Dispatchers.IO) {
            val on = runCatching { HotspotManagerHelper.isHotspotEnabledAsync(app) }.getOrDefault(false)
            val count = if (on) runCatching { HotspotManagerHelper.getConnectedDevicesAsync().size }.getOrDefault(0) else 0
            launch(Dispatchers.Main) {
                hotspotOn.value = on
                hotspotDeviceCount.value = count
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun refreshNow() {
        val cr = app.contentResolver
        val battery = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1

        val primaryTorch = CcActions.torchVariants(app, activeTorchIds, torchLevels).firstOrNull()
        val torchMax = primaryTorch?.maxLevel ?: 1
        val torchLvl = if (torch) (primaryTorch?.currentLevel ?: 1) else 0
        val torchPct = if (torch) CcActions.torchPercentage(torchLvl, torchMax) else 0
        val torchAvail = torch || primaryTorch == null || primaryTorch.cameraId !in unavailableTorchIds
        val dataSaver = runCatching {
            connectivity.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        }.getOrDefault(false)
        val (hasWork, workOn) = readWorkProfileState()
        val micBlock = readSensorBlocked(SensorPrivacyManager.Sensors.MICROPHONE)
        val camBlock = readSensorBlocked(SensorPrivacyManager.Sensors.CAMERA)

        val btDevices = readBluetoothDevices()
        val darkOnNow = (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val locationOnNow = runCatching { location.isLocationEnabled }.getOrDefault(false)

        val next = CcSnapshot(
            wifiOn = runCatching { wifi.isWifiEnabled }.getOrDefault(false),
            wifiSsid = readSsid(),
            dataOn = readDataOn(),
            dataNetworkLabel = readDataNetworkLabel(),
            bluetoothOn = runCatching { bluetooth?.isEnabled == true }.getOrDefault(false),
            bluetoothConnecting = btConnecting,
            bluetoothDevice = btDevices.firstOrNull(),
            bluetoothDeviceCount = btDevices.size,
            dndOn = notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN,
            torchOn = torch,
            torchAvailable = torchAvail,
            torchLevel = torchLvl,
            torchMaxLevel = torchMax,
            torchStrengthPercent = torchPct,
            airplaneOn = Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
            dataSaverOn = dataSaver,
            autoRotateOn = Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION, 0) == 1,
            locationOn = locationOnNow,
            saverOn = power.isPowerSaveMode,
            darkOn = darkOnNow,
            darkScheduleLabel = readDarkScheduleLabel(darkOnNow, locationOnNow),
            nfcOn = runCatching { nfc?.isEnabled == true }.getOrDefault(false),
            inversionOn = runCatching { Settings.Secure.getInt(cr, Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED, 0) == 1 }.getOrDefault(false),
            colorCorrectionOn = runCatching { Settings.Secure.getInt(cr, "accessibility_display_daltonizer_enabled", 0) == 1 }.getOrDefault(false),
            nightLightOn = runCatching { Settings.Secure.getInt(cr, "night_display_activated", 0) == 1 }.getOrDefault(false),
            extraDimOn = runCatching { Settings.Secure.getInt(cr, "reduce_bright_colors_activated", 0) == 1 }.getOrDefault(false),
            oneHandedOn = runCatching { Settings.Secure.getInt(cr, "one_handed_mode_enabled", 0) == 1 }.getOrDefault(false),
            micBlocked = micBlock,
            cameraBlocked = camBlock,
            hasWorkProfile = hasWork,
            workProfileOn = workOn,
            nextAlarm = readNextAlarm(),
            fontScale = Settings.System.getFloat(cr, Settings.System.FONT_SCALE, 1f),
            brightness = if (brightnessHeld()) snapshot.value.brightness else CcBrightness.read(app),
            autoBrightness = CcBrightness.isAuto(app),
            ringerMode = runCatching { audio.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL),
            volume = CcVolume.read(app),
            batteryPercent = if (level >= 0 && scale > 0) (level * 100 / scale) else 100,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            chargeTimeMs = if (status == BatteryManager.BATTERY_STATUS_CHARGING) {
                runCatching { app.getSystemService(BatteryManager::class.java)?.computeChargeTimeRemaining() ?: -1L }.getOrDefault(-1L)
            } else -1L,
            dndModeName = when (notifications.currentInterruptionFilter) {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY -> "Priority only"
                NotificationManager.INTERRUPTION_FILTER_ALARMS -> "Alarms only"
                NotificationManager.INTERRUPTION_FILTER_NONE -> "Total silence"
                else -> null
            },
        )
        snapshot.value = next
        cachedSnapshot = next

        // The system confirmed a tap: drop the guess.
        for (id in overrides.keys.toList()) {
            if (overrides[id] == rawOn(id)) clearOptimistic(id)
        }
    }

    private fun readDataOn(): Boolean = try {
        telephony.isDataEnabled
    } catch (_: Exception) {
        Settings.Global.getInt(app.contentResolver, "mobile_data", 1) == 1
    }

    @Suppress("DEPRECATION")
    private fun readDataNetworkLabel(): String? = try {
        when (telephony.dataNetworkType) {
            android.telephony.TelephonyManager.NETWORK_TYPE_NR -> "5G"
            android.telephony.TelephonyManager.NETWORK_TYPE_LTE -> "LTE"
            android.telephony.TelephonyManager.NETWORK_TYPE_HSPAP,
            android.telephony.TelephonyManager.NETWORK_TYPE_HSPA,
            android.telephony.TelephonyManager.NETWORK_TYPE_HSDPA,
            android.telephony.TelephonyManager.NETWORK_TYPE_HSUPA,
            android.telephony.TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
            android.telephony.TelephonyManager.NETWORK_TYPE_EDGE,
            android.telephony.TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    @Suppress("DEPRECATION")
    private fun readSsid(): String? {
        return try {
            val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return null
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
            var ssid = (caps.transportInfo as? WifiInfo)?.ssid
            if (ssid == null || ssid == WifiManager.UNKNOWN_SSID) ssid = wifi.connectionInfo?.ssid
            ssid = ssid?.trim('"')
            if (ssid.isNullOrBlank() || ssid == WifiManager.UNKNOWN_SSID) null else ssid
        } catch (_: Exception) {
            null
        }
    }

    /** Connected Bluetooth audio devices. Needs no Bluetooth permission this way. */
    private fun readBluetoothDevices(): List<String> = try {
        audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_HEARING_AID
            }
            .mapNotNull { it.productName?.toString()?.takeIf { n -> n.isNotBlank() } }
            .distinct()
    } catch (_: Exception) {
        emptyList()
    }

    private fun readDarkScheduleLabel(darkOn: Boolean, locationOn: Boolean): String? {
        return runCatching {
            val uiMode = app.getSystemService(UiModeManager::class.java) ?: return null
            when (uiMode.nightMode) {
                UiModeManager.MODE_NIGHT_AUTO ->
                    if (locationOn) (if (darkOn) "Until sunrise" else "On at sunset") else null
                UiModeManager.MODE_NIGHT_CUSTOM -> {
                    val customType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        runCatching {
                            org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(
                                UiModeManager::class.java, uiMode, "getNightModeCustomType",
                            ) as? Int
                        }.getOrNull() ?: 0
                    } else 0
                    when (customType) {
                        0 -> { // MODE_NIGHT_CUSTOM_TYPE_SCHEDULE
                            val lt = if (darkOn) uiMode.customNightModeEnd else uiMode.customNightModeStart
                            val formatted = if (DateFormat.is24HourFormat(app)) {
                                String.format(Locale.getDefault(), "%02d:%02d", lt.hour, lt.minute)
                            } else {
                                val h12 = if (lt.hour % 12 == 0) 12 else lt.hour % 12
                                val ampm = if (lt.hour < 12) "AM" else "PM"
                                String.format(Locale.getDefault(), "%d:%02d %s", h12, lt.minute, ampm)
                            }
                            if (darkOn) "Until $formatted" else "On at $formatted"
                        }
                        1 -> // MODE_NIGHT_CUSTOM_TYPE_BEDTIME
                            if (darkOn) "Until bedtime ends" else "On at bedtime"
                        else -> null
                    }
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun readWorkProfileState(): Pair<Boolean, Boolean> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false to false
        return runCatching {
            val um = app.getSystemService(UserManager::class.java) ?: return false to false
            val profile = um.userProfiles.firstOrNull { it != android.os.Process.myUserHandle() } ?: return false to false
            true to !um.isQuietModeEnabled(profile)
        }.getOrDefault(false to false)
    }

    private fun readSensorBlocked(sensor: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return runCatching {
            val spm = app.getSystemService(SensorPrivacyManager::class.java) ?: return false
            (org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(
                SensorPrivacyManager::class.java, spm, "isSensorPrivacyEnabled", 1, sensor,
            ) as? Boolean) ?: false
        }.getOrDefault(false)
    }

    private fun readNextAlarm(): String? = try {
        val info = alarms.nextAlarmClock
        if (info == null) null else {
            val time = DateFormat.getTimeFormat(app).format(Date(info.triggerTime))
            if (DateUtils.isToday(info.triggerTime)) time
            else SimpleDateFormat("EEE", Locale.getDefault()).format(Date(info.triggerTime)) + " " + time
        }
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val OPTIMISTIC_MS = 2500L
        @Volatile var cachedSnapshot: CcSnapshot? = null
    }
}

// ---- media ---------------------------------------------------------------------------------

internal fun computeMediaPosition(
    playing: Boolean,
    positionMs: Long,
    durationMs: Long,
    updatedAtElapsedMs: Long,
    nowElapsedMs: Long,
    speed: Float,
): Long {
    val base = positionMs.coerceAtLeast(0L)
    val projected = if (!playing || updatedAtElapsedMs <= 0L) {
        base
    } else {
        val elapsed = (nowElapsedMs - updatedAtElapsedMs).coerceAtLeast(0L)
        val safeSpeed = if (speed.isFinite() && speed > 0f) speed else 1f
        base + (elapsed * safeSpeed).toLong()
    }
    return if (durationMs > 0L) projected.coerceIn(0L, durationMs) else projected.coerceAtLeast(0L)
}

class CcMedia(
    val controller: MediaController,
    val packageName: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    val speed: Float,
    val seekAvailable: Boolean = true,
) {
    /** Where playback is right now, projected from the last report. */
    fun currentPosition(): Long = computeMediaPosition(
        playing = playing,
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAtElapsedMs = updatedAt,
        nowElapsedMs = SystemClock.elapsedRealtime(),
        speed = speed,
    )
}

/**
 * Follows the active media session through Spectra's notification-listener service (Android only
 * hands media sessions to an enabled listener). Without that access, [listenerMissing] is true.
 */
class CcMediaTracker(context: Context) {
    private val app: Context = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val manager = app.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(app, SpectraNotificationListenerService::class.java)

    val media = mutableStateOf<CcMedia?>(null)
    val listenerMissing = mutableStateOf(false)

    private var controller: MediaController? = null
    private var started = false

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list) }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    fun start() {
        if (started) return
        started = true
        try {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
            listenerMissing.value = false
            refreshSessions()
        } catch (_: SecurityException) {
            listenerMissing.value = true
            media.value = null
        } catch (_: Exception) {
            media.value = null
        }
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
        runCatching { controller?.unregisterCallback(callback) }
        controller = null
        handler.removeCallbacksAndMessages(null)
    }

    private fun refreshSessions() {
        try {
            pick(manager.getActiveSessions(component))
        } catch (_: Exception) {
            media.value = null
        }
    }

    private fun pick(list: List<MediaController>?) {
        val all = list.orEmpty()
        val best = all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: all.firstOrNull { it.metadata != null }
        if (best?.sessionToken != controller?.sessionToken) {
            runCatching { controller?.unregisterCallback(callback) }
            controller = best
            best?.registerCallback(callback, handler)
        }
        publish()
    }

    private fun publish() {
        val c = controller
        val md = c?.metadata
        if (c == null || md == null) {
            media.value = null
            return
        }
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        if (title.isBlank()) {
            media.value = null
            return
        }
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val state = c.playbackState
        val rawUpdatedAt = state?.lastPositionUpdateTime ?: 0L
        val updatedAt = if (rawUpdatedAt > 0L) rawUpdatedAt else SystemClock.elapsedRealtime()
        val seekAvailable = ((state?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO) != 0L
        media.value = CcMedia(
            controller = c,
            packageName = c.packageName,
            title = title,
            artist = artist,
            art = art,
            playing = state?.state == PlaybackState.STATE_PLAYING,
            positionMs = (state?.position ?: 0L).coerceAtLeast(0L),
            durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION),
            updatedAt = updatedAt,
            speed = state?.playbackSpeed ?: 1f,
            seekAvailable = seekAvailable,
        )
    }
}
