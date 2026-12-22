// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import app.spectra.tweaker.features.systemsettings.SystemSettingsRepository
import app.spectra.tweaker.features.systemsettings.SettingsNamespace
import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.TypedValue
import android.view.Display
import app.spectra.tweaker.features.hotspot.HotspotManagerHelper
import app.spectra.tweaker.features.powermenu.PowerMenuTrigger
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** [fallback] is the Android settings page to open when the tile could not be switched directly. */
class CcResult(val ok: Boolean, val message: String? = null, val fallback: Intent? = null) {
    companion object {
        val OK = CcResult(true)
    }
}

/**
 * Every real switch. Order of preference for each tile: a normal Android API when the app is
 * allowed to use it, then a privileged shell command (Shizuku or Spectra's wireless ADB, then
 * root), and only then Android's own settings page so the tile is never a dead end.
 */
object CcActions {

    /** Runs a shell command with Shizuku/ADB first and root second. Blocking: call off the main thread. */
    fun shell(command: String): Boolean {
        if (ShizukuManager.isReady() && ShizukuProcessHelper.runCommand(command)) return true
        if (PowerMenuTrigger.hasRoot()) return runRoot(command)
        return false
    }

    private fun runRoot(command: String): Boolean = try {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
        if (p.waitFor(4, TimeUnit.SECONDS)) p.exitValue() == 0 else { p.destroy(); false }
    } catch (_: Exception) {
        false
    }

    private fun word(on: Boolean) = if (on) "enable" else "disable"

    private fun newTask(intent: Intent): Intent = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun needPriv(what: String, fallback: Intent) = CcResult(
        ok = false,
        message = "$what needs Shizuku, wireless ADB or root. Opening Android's page instead.",
        fallback = newTask(fallback),
    )

    fun writeSettingsIntent(context: Context): Intent = newTask(
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
    )

    suspend fun setToggle(context: Context, id: String, on: Boolean): CcResult = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        val v = if (on) 1 else 0
        try {
            when (id) {
                CcTiles.INTERNET ->
                    if (shell("svc wifi ${word(on)}")) CcResult.OK
                    else needPriv("Wi-Fi", Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))

                CcTiles.PRIVATE_DNS -> {
                    val mode = if (on) "opportunistic" else "off"
                    val ok = try {
                        Settings.Global.putString(cr, "private_dns_mode", mode)
                    } catch (_: SecurityException) {
                        shell("settings put global private_dns_mode $mode")
                    }
                    if (ok) CcResult.OK else needPriv("Private DNS", Intent(Settings.ACTION_WIRELESS_SETTINGS))
                }

                CcTiles.DATA ->
                    if (shell("svc data ${word(on)}")) CcResult.OK
                    else needPriv("Mobile data", Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))

                CcTiles.BLUETOOTH ->
                    if (shell("cmd bluetooth_manager ${word(on)}") || shell("svc bluetooth ${word(on)}")) CcResult.OK
                    else needPriv("Bluetooth", Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

                CcTiles.DND -> {
                    val nm = context.getSystemService(NotificationManager::class.java)
                    if (nm.isNotificationPolicyAccessGranted) {
                        nm.setInterruptionFilter(
                            if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                            else NotificationManager.INTERRUPTION_FILTER_ALL
                        )
                        CcResult.OK
                    } else if (shell("cmd notification set_dnd ${if (on) "priority" else "off"}")) {
                        CcResult.OK
                    } else {
                        CcResult(
                            false,
                            "Allow Do Not Disturb access for Spectra to switch it directly.",
                            newTask(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)),
                        )
                    }
                }

                CcTiles.FLASHLIGHT -> {
                    val variants = torchVariants(context)
                    if (variants.isEmpty()) CcResult(false, "This phone has no flashlight.")
                    else {
                        var anyOk = false
                        var lastErr: Throwable? = null
                        for (v in variants) {
                            val ok = runCatching {
                                if (on) {
                                    val target = (preferredTorchLevels[v.cameraId] ?: v.defaultLevel).coerceIn(1, v.maxLevel)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && v.maxLevel > 1) {
                                        context.getSystemService(CameraManager::class.java)
                                            .turnOnTorchWithStrengthLevel(v.cameraId, target)
                                    } else {
                                        context.getSystemService(CameraManager::class.java)
                                            .setTorchMode(v.cameraId, true)
                                    }
                                } else {
                                    context.getSystemService(CameraManager::class.java)
                                        .setTorchMode(v.cameraId, false)
                                }
                            }.onFailure { lastErr = it }.isSuccess
                            if (ok) anyOk = true
                        }
                        if (anyOk) CcResult.OK
                        else CcResult(false, lastErr?.message ?: "Unable to toggle flashlight.")
                    }
                }

                CcTiles.AIRPLANE ->
                    if (shell("cmd connectivity airplane-mode ${word(on)}") ||
                        shell("settings put global airplane_mode_on $v && am broadcast -a android.intent.action.AIRPLANE_MODE --ez state $on")
                    ) CcResult.OK
                    else needPriv("Airplane mode", Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))

                CcTiles.ROTATE ->
                    if (Settings.System.canWrite(context)) {
                        Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, v)
                        CcResult.OK
                    } else if (shell("settings put system accelerometer_rotation $v")) {
                        CcResult.OK
                    } else {
                        CcResult(false, "Allow \"Modify system settings\" for Spectra to switch rotation.", writeSettingsIntent(context))
                    }

                CcTiles.LOCATION ->
                    if (shell("cmd location set-location-enabled $on")) CcResult.OK
                    else needPriv("Location", Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))

                CcTiles.HOTSPOT ->
                    if (!ShizukuManager.isReady()) {
                        needPriv("Hotspot", Intent(Settings.ACTION_WIRELESS_SETTINGS))
                    } else {
                        val done = if (on) HotspotManagerHelper.startHotspot() else HotspotManagerHelper.stopHotspot()
                        if (done) CcResult.OK else CcResult(false, "Could not change the hotspot.")
                    }

                CcTiles.SAVER -> {
                    val secure = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
                        PackageManager.PERMISSION_GRANTED
                    if (secure) {
                        Settings.Global.putInt(cr, "low_power", v)
                        CcResult.OK
                    } else if (shell("settings put global low_power $v")) {
                        CcResult.OK
                    } else needPriv("Battery Saver", Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
                }

                CcTiles.DARK ->
                    if (shell("cmd uimode night ${if (on) "yes" else "no"}")) CcResult.OK
                    else needPriv("Dark theme", Intent(Settings.ACTION_DISPLAY_SETTINGS))

                CcTiles.NFC ->
                    if (shell("svc nfc ${word(on)}")) CcResult.OK
                    else needPriv("NFC", Intent(Settings.ACTION_NFC_SETTINGS))

                CcTiles.INVERSION ->
                    putSecureToggle(context, Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED, v, "Color inversion", Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

                CcTiles.COLOR_CORRECTION ->
                    putSecureToggle(context, "accessibility_display_daltonizer_enabled", v, "Color correction", Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

                CcTiles.NIGHT_LIGHT ->
                    putSecureToggle(context, "night_display_activated", v, "Night Light", Intent("android.settings.NIGHT_DISPLAY_SETTINGS"))

                CcTiles.EXTRA_DIM ->
                    putSecureToggle(context, "reduce_bright_colors_activated", v, "Extra dim", Intent("android.settings.REDUCE_BRIGHT_COLORS_SETTINGS"))

                CcTiles.ONE_HANDED ->
                    putSecureToggle(context, "one_handed_mode_enabled", v, "One-handed mode", Intent(Settings.ACTION_SETTINGS))

                CcTiles.MIC_ACCESS ->
                    if (shell("cmd sensor_privacy ${if (on) "disable" else "enable"} 0 microphone")) CcResult.OK
                    else needPriv("Mic access", Intent(Settings.ACTION_PRIVACY_SETTINGS))

                CcTiles.CAMERA_ACCESS ->
                    if (shell("cmd sensor_privacy ${if (on) "disable" else "enable"} 0 camera")) CcResult.OK
                    else needPriv("Camera access", Intent(Settings.ACTION_PRIVACY_SETTINGS))

                CcTiles.RINGER_MODE -> {
                    val am = context.getSystemService(AudioManager::class.java)
                    val nextMode = when (am.ringerMode) {
                        AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                        AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                        else -> AudioManager.RINGER_MODE_NORMAL
                    }
                    val ok = runCatching { am.ringerMode = nextMode; true }.getOrDefault(false)
                    if (ok) CcResult.OK else needPriv("Ringer mode", Intent(Settings.ACTION_SOUND_SETTINGS))
                }

                CcTiles.AUTO_BRIGHTNESS ->
                    if (CcBrightness.setAuto(context, on)) CcResult.OK
                    else needPriv("Adaptive brightness", Intent(Settings.ACTION_DISPLAY_SETTINGS))

                else -> CcResult(false, "Unknown tile.")
            }
        } catch (e: Exception) {
            CcResult(false, e.message ?: "That switch failed.")
        }
    }

    private fun putSecureToggle(context: Context, key: String, value: Int, label: String, fallback: Intent): CcResult {
        val hasPerm = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
        if (hasPerm && runCatching { Settings.Secure.putInt(context.contentResolver, key, value) }.getOrDefault(false)) {
            return CcResult.OK
        }
        if (shell("settings put secure $key $value")) return CcResult.OK
        return needPriv(label, fallback)
    }

    data class TorchVariant(
        val cameraId: String,
        val label: String,
        val facing: Int,
        val maxLevel: Int,
        val defaultLevel: Int,
        val currentLevel: Int,
        val isOn: Boolean,
    )

    private val preferredTorchLevels = java.util.concurrent.ConcurrentHashMap<String, Int>()

    fun torchPercentage(level: Int, maxLevel: Int): Int {
        if (maxLevel <= 0 || level <= 0) return 0
        return ((level.coerceIn(0, maxLevel).toFloat() / maxLevel.toFloat()) * 100f).roundToInt().coerceIn(1, 100)
    }

    /** Enumerates all distinct flash-capable camera variants (e.g. Rear, Front, Secondary). */
    fun torchVariants(
        context: Context,
        activeIds: Set<String> = emptySet(),
        levels: Map<String, Int> = emptyMap(),
    ): List<TorchVariant> {
        return runCatching {
            val cm = context.getSystemService(CameraManager::class.java)
            val seen = mutableSetOf<String>()
            val out = mutableListOf<TorchVariant>()
            for (camId in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(camId)
                if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) != true) continue
                val facing = chars.get(CameraCharacteristics.LENS_FACING) ?: CameraCharacteristics.LENS_FACING_BACK
                val max = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    (chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1).coerceAtLeast(1)
                } else 1
                val def = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    (chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) ?: 1).coerceIn(1, max)
                } else 1
                val key = "$facing:$max"
                if (!seen.add(key)) continue
                val cur = levels[camId] ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && max > 1) {
                    runCatching { cm.getTorchStrengthLevel(camId) }.getOrDefault(def)
                } else def
                val label = when (facing) {
                    CameraCharacteristics.LENS_FACING_BACK -> "Rear Flashlight"
                    CameraCharacteristics.LENS_FACING_FRONT -> "Front Flashlight"
                    else -> "Secondary Flashlight"
                }
                out += TorchVariant(
                    cameraId = camId,
                    label = label,
                    facing = facing,
                    maxLevel = max,
                    defaultLevel = def,
                    currentLevel = cur.coerceIn(1, max),
                    isOn = camId in activeIds,
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    /** Returns (currentLevel, maxLevel) for API 33+ torch strength, or null if unsupported. */
    fun flashlightStrength(context: Context): Pair<Int, Int>? {
        val primary = torchVariants(context).firstOrNull() ?: return null
        if (primary.maxLevel <= 1) return null
        return primary.currentLevel to primary.maxLevel
    }

    /** Sets torch strength level (API 33+) or turns torch off when level <= 0. */
    fun setFlashlightStrength(context: Context, level: Int, cameraId: String? = null): Boolean {
        return runCatching {
            val cm = context.getSystemService(CameraManager::class.java)
            val camId = cameraId ?: cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            if (level <= 0) {
                val ok = runCatching { cm.setTorchMode(camId, false) }.isSuccess
                if (!ok) return false
            } else {
                val max = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    (cm.getCameraCharacteristics(camId)
                        .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1).coerceAtLeast(1)
                } else 1
                val clamped = level.coerceIn(1, max)
                preferredTorchLevels[camId] = clamped
                val ok = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && max > 1) {
                        cm.turnOnTorchWithStrengthLevel(camId, clamped)
                    } else {
                        cm.setTorchMode(camId, true)
                    }
                }.isSuccess
                if (!ok) return false
            }
            true
        }.getOrDefault(false)
    }

    /** Where a long press on the tile goes (the same page the system tile opens). */
    fun detailsIntent(id: String): Intent? {
        val intent = when (id) {
            CcTiles.INTERNET, CcTiles.DATA -> Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            CcTiles.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            CcTiles.DND -> Intent("android.settings.ZEN_MODE_SETTINGS")
            CcTiles.AIRPLANE -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            CcTiles.ROTATE, CcTiles.DARK, CcTiles.FONT, CcTiles.AUTO_BRIGHTNESS -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            CcTiles.RINGER_MODE -> Intent(Settings.ACTION_SOUND_SETTINGS)
            CcTiles.DREAM -> Intent(Settings.ACTION_DREAM_SETTINGS)
            CcTiles.LOCATION -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            CcTiles.HOTSPOT, CcTiles.PRIVATE_DNS -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
            CcTiles.SAVER -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            CcTiles.NFC -> Intent(Settings.ACTION_NFC_SETTINGS)
            CcTiles.CAST -> Intent(Settings.ACTION_CAST_SETTINGS)
            CcTiles.ALARM -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            CcTiles.INVERSION -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            CcTiles.NIGHT_LIGHT -> Intent("android.settings.NIGHT_DISPLAY_SETTINGS")
            CcTiles.EXTRA_DIM -> Intent("android.settings.REDUCE_BRIGHT_COLORS_SETTINGS")
            CcTiles.MIC_ACCESS, CcTiles.CAMERA_ACCESS -> Intent(Settings.ACTION_PRIVACY_SETTINGS)
            CcTiles.ONE_HANDED, CcTiles.DEVICE_CONTROLS, CcTiles.WORK_PROFILE, CcTiles.WALLET, CcTiles.RECORD_ISSUE -> Intent(Settings.ACTION_SETTINGS)
            CcTiles.COLOR_CORRECTION, CcTiles.HEARING_DEVICES -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            else -> null
        }
        return intent?.let { newTask(it) }
    }

    /** Presses another app's Quick Settings tile through SystemUI (needs Shizuku, ADB or root). */
    suspend fun clickCustomTile(component: String): Boolean = withContext(Dispatchers.IO) {
        // Never pass a bare spec name to `cmd statusbar click-tile`: ColorOS SystemUI crashes
        // with NullPointerException when ComponentName.unflattenFromString returns null.
        val flat = ComponentName.unflattenFromString(component)?.flattenToString() ?: return@withContext false
        val currentTiles = shellOut("settings get secure sysui_qs_tiles").orEmpty()
        if (!currentTiles.contains(flat)) {
            shell("cmd statusbar add-tile $flat")
            delay(250L)
        }
        if (shell("cmd statusbar click-tile $flat")) return@withContext true
        shell("cmd statusbar add-tile $flat && sleep 0.25 && cmd statusbar click-tile $flat")
    }

    /**
     * Runs a built-in action tile without passing bare spec names to `cmd statusbar click-tile`
     * (which crashes SystemUI on ColorOS/Oplus when ComponentName.unflattenFromString returns null).
     */
    suspend fun performSystemTileAction(context: Context, id: String): CcResult = withContext(Dispatchers.IO) {
        when (id) {
            CcTiles.SCREEN_RECORD -> {
                val tileComp = findTileServiceComponent(
                    context,
                    candidates = listOf(
                        "com.oplus.screenrecorder/com.oplus.screenrecorder.floatwindow.services.QuickPanelService",
                        "com.coloros.screenrecorder/com.coloros.screenrecorder.floatwindow.services.QuickPanelService",
                        "com.miui.screenrecorder/com.miui.screenrecorder.service.RecorderTileService",
                        "com.samsung.android.app.smartcapture/com.samsung.android.app.screenrecorder.view.RecordTileService",
                    ),
                    packageHints = listOf("screenrecorder", "screenrecord", "screen_record", "smartcapture"),
                )
                if (tileComp != null && clickCustomTile(tileComp)) {
                    return@withContext CcResult.OK
                }
                if (shell("am start -n com.android.systemui/.screenrecord.ScreenRecordDialogActivity")) {
                    return@withContext CcResult.OK
                }
                val fallback = resolveFirstActivity(
                    context,
                    listOfNotNull(
                        Intent("oplus.intent.action.SCREEN_RECORDER_JUMP"),
                        Intent().setClassName("com.android.systemui", "com.android.systemui.screenrecord.ScreenRecordDialogActivity"),
                        Intent().setClassName("com.oplus.screenrecorder", "com.oplus.screenrecorder.MainActivity"),
                        Intent("oplus.intent.action.SCREENRECORDER_SETTINGS"),
                    ),
                )
                if (fallback != null) CcResult(false, fallback = fallback)
                else CcResult(false, "System Screen Record tile is internal to SystemUI on this device.")
            }

            CcTiles.QR_SCANNER -> {
                val fallback = resolveFirstActivity(
                    context,
                    listOfNotNull(
                        Intent("com.android.systemui.qs.tiles.QRCodeScannerTile"),
                        Intent("com.google.android.gms.action.SHOW_QR_CODE_SCANNER"),
                        context.packageManager.getLaunchIntentForPackage("com.coloros.ocrscanner"),
                    ),
                )
                if (fallback != null) CcResult(false, fallback = fallback)
                else CcResult(false, "QR scanner is not available on this device.")
            }

            CcTiles.DEVICE_CONTROLS -> {
                val fallback = resolveFirstActivity(
                    context,
                    listOfNotNull(
                        Intent("android.service.controls.action.CONTROLS"),
                        Intent().setClassName("com.android.systemui", "com.android.systemui.controls.ui.ControlsActivity"),
                        context.packageManager.getLaunchIntentForPackage("com.google.android.apps.chromecast.app"),
                    ),
                ) ?: detailsIntent(id)
                if (fallback != null) CcResult(false, fallback = fallback)
                else CcResult(false, "Device controls are not available on this device.")
            }

            CcTiles.WALLET -> {
                val fallback = resolveFirstActivity(
                    context,
                    listOfNotNull(
                        Intent("android.service.quickaccesswallet.QuickAccessWalletService"),
                        Intent().setClassName("com.android.systemui", "com.android.systemui.wallet.ui.WalletActivity"),
                        context.packageManager.getLaunchIntentForPackage("com.google.android.apps.walletnfcrel"),
                        context.packageManager.getLaunchIntentForPackage("com.finshell.wallet"),
                    ),
                ) ?: detailsIntent(id)
                if (fallback != null) CcResult(false, fallback = fallback)
                else CcResult(false, "Wallet app is not installed.")
            }

            CcTiles.HEARING_DEVICES -> {
                val fallback = resolveFirstActivity(
                    context,
                    listOf(
                        Intent("android.settings.HEARING_DEVICES_SETTINGS"),
                        Intent("android.settings.HEARING_AIDS_SETTINGS"),
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                    ),
                ) ?: detailsIntent(id)
                CcResult(false, fallback = fallback)
            }

            CcTiles.WORK_PROFILE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val um = context.getSystemService(UserManager::class.java)
                    val workProfile = runCatching {
                        um?.userProfiles?.firstOrNull { it != android.os.Process.myUserHandle() }
                    }.getOrNull()
                    if (um != null && workProfile != null) {
                        val toggled = runCatching {
                            um.requestQuietModeEnabled(!um.isQuietModeEnabled(workProfile), workProfile)
                        }.getOrDefault(false)
                        if (toggled) return@withContext CcResult.OK
                    }
                }
                CcResult(false, fallback = detailsIntent(id))
            }

            CcTiles.RECORD_ISSUE -> {
                val fallback = resolveFirstActivity(
                    context,
                    listOf(
                        Intent().setClassName("com.android.systemui", "com.android.systemui.recordissue.RecordIssueDialog"),
                        Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                        Intent(Settings.ACTION_SETTINGS),
                    ),
                ) ?: detailsIntent(id)
                CcResult(false, fallback = fallback)
            }

            else -> CcResult(false, fallback = detailsIntent(id))
        }
    }

    private fun resolveFirstActivity(context: Context, candidates: List<Intent>): Intent? {
        val pm = context.packageManager
        for (intent in candidates) {
            if (runCatching { pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) }.getOrNull() != null) {
                return newTask(intent)
            }
        }
        return null
    }

    private fun findTileServiceComponent(
        context: Context,
        candidates: List<String>,
        packageHints: List<String>,
    ): String? {
        val services = runCatching {
            context.packageManager.queryIntentServices(
                Intent(TileService.ACTION_QS_TILE),
                PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.MATCH_DEFAULT_ONLY,
            )
        }.getOrDefault(emptyList())
        val available = services.mapNotNull { ri ->
            val si = ri.serviceInfo ?: return@mapNotNull null
            ComponentName(si.packageName, si.name).flattenToString()
        }
        for (c in candidates) {
            val normalized = ComponentName.unflattenFromString(c)?.flattenToString() ?: continue
            if (normalized in available) return normalized
        }
        return available.firstOrNull { comp ->
            packageHints.any { hint -> comp.contains(hint, ignoreCase = true) }
        }
    }

    /**
     * Reads `Settings.Secure sysui_qs_tiles` via Shizuku, ADB or root first (since SDK 36+ may
     * restrict direct reads), falling back to `Settings.Secure.getString`.
     */
    suspend fun readSystemQsTiles(context: Context): Pair<String?, String?> = withContext(Dispatchers.IO) {
        // Shared settings layer first: API, WRITE_SECURE_SETTINGS, then Shizuku / wireless ADB / root shell.
        val shared = SystemSettingsRepository.read(
            SettingsNamespace.SECURE, "sysui_qs_tiles", context,
        )?.trim()
        if (!shared.isNullOrBlank() && shared != "null") {
            return@withContext shared to SystemSettingsRepository.bestPath(context).label
        }
        if (ShizukuManager.isReady()) {
            val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("settings get secure sysui_qs_tiles")
            if (ok && out.isNotBlank() && out != "null") {
                return@withContext out.trim() to ShizukuManager.backendName()
            }
        }
        if (PowerMenuTrigger.hasRoot()) {
            val out = runCatching {
                val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "settings get secure sysui_qs_tiles"))
                val text = p.inputStream.bufferedReader().readText().trim()
                if (p.waitFor(4, TimeUnit.SECONDS) && p.exitValue() == 0) text else ""
            }.getOrDefault("")
            if (out.isNotBlank() && out != "null") {
                return@withContext out to "Root"
            }
        }
        val direct = runCatching {
            Settings.Secure.getString(context.contentResolver, "sysui_qs_tiles")
        }.getOrNull()?.trim()
        if (!direct.isNullOrBlank() && direct != "null") {
            return@withContext direct to "System"
        }
        null to null
    }

    /** Steps the system font size through 85% / 100% / 115% / 130%. */
    suspend fun cycleFontScale(context: Context): CcResult = withContext(Dispatchers.IO) {
        val steps = floatArrayOf(0.85f, 1.0f, 1.15f, 1.3f)
        val cr = context.contentResolver
        val current = Settings.System.getFloat(cr, Settings.System.FONT_SCALE, 1f)
        val index = steps.indexOfFirst { abs(it - current) < 0.03f }
        val next = steps[(index + 1) % steps.size]
        try {
            if (Settings.System.canWrite(context)) {
                Settings.System.putFloat(cr, Settings.System.FONT_SCALE, next)
                CcResult.OK
            } else if (shell("settings put system font_scale $next")) {
                CcResult.OK
            } else {
                CcResult(false, "Allow \"Modify system settings\" for Spectra to change the font size.", writeSettingsIntent(context))
            }
        } catch (e: Exception) {
            CcResult(false, e.message ?: "Could not change the font size.")
        }
    }
}

/**
 * Brightness matching AOSP's BrightnessUtils on Android 12+:
 * - Uses the display's real minimum/maximum float brightness bounds when available.
 * - Maps slider position [0..1] in HLG gamma space to linear float [min..max].
 * - Reads/writes `screen_brightness_float` in manual mode (or DisplayManager via `cmd display
 *   set-brightness` when WRITE_SETTINGS is missing), and `screen_auto_brightness_adj` [-1..1] in
 *   adaptive mode without forcing manual mode.
 */
object CcBrightness {
    private const val R = 0.5f
    private const val A = 0.17883277f
    private const val B = 0.28466892f
    private const val C = 0.55991073f

    private const val KEY_BRIGHTNESS_FLOAT = "screen_brightness_float"
    private const val KEY_AUTO_BRIGHTNESS_ADJ = "screen_auto_brightness_adj"

    data class Bounds(val min: Float, val max: Float, val currentBrightness: Float? = null) {
        /** True for standard AOSP [0..1] float brightness; false for OEM raw scales (e.g. [6..9114]). */
        val isNormalized: Boolean get() = max <= 1.01f
    }

    fun getBounds(context: Context): Bounds {
        // 1. Try Display.getBrightnessInfo() on Android 11+ (provides exact min, max, and current float).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val dm = context.getSystemService(DisplayManager::class.java)
                val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
                if (display != null) {
                    val info = display.javaClass.getMethod("getBrightnessInfo").invoke(display)
                    if (info != null) {
                        val cls = info.javaClass
                        val min = cls.getField("brightnessMinimum").getFloat(info)
                        val max = cls.getField("brightnessMaximum").getFloat(info)
                        val cur = cls.getField("brightness").getFloat(info)
                        if (min.isFinite() && max.isFinite() && min >= 0f && max > min) {
                            val validCur = if (cur.isFinite() && cur >= 0f) cur else null
                            return Bounds(min, max, validCur)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        // 2. Fallback to framework float resources.
        try {
            val res = Resources.getSystem()
            val minId = res.getIdentifier("config_screenBrightnessSettingMinimumFloat", "dimen", "android")
            val maxId = res.getIdentifier("config_screenBrightnessSettingMaximumFloat", "dimen", "android")
            if (minId != 0 && maxId != 0) {
                val tvMin = TypedValue()
                val tvMax = TypedValue()
                res.getValue(minId, tvMin, true)
                res.getValue(maxId, tvMax, true)
                val min = tvMin.float
                val max = tvMax.float
                if (min.isFinite() && max.isFinite() && min >= 0f && max > min) {
                    return Bounds(min, max)
                }
            }
        } catch (_: Exception) {
        }
        return Bounds(0f, 1f)
    }

    internal fun gammaToLinear(gamma: Float, min: Float, max: Float): Float {
        val g = gamma.coerceIn(0f, 1f)
        val ret = if (g <= R) {
            val n = g / R
            n * n
        } else {
            exp((g - C) / A) + B
        }
        val norm = (ret.coerceIn(0f, 12f)) / 12f
        return (min + (max - min) * norm).coerceIn(min, max)
    }

    internal fun linearToGamma(linear: Float, min: Float, max: Float): Float {
        val span = (max - min).coerceAtLeast(1e-4f)
        val norm = ((linear - min) / span).coerceIn(0f, 1f) * 12f
        val ret = if (norm <= 1f) sqrt(norm) * R else A * ln(norm - B) + C
        return ret.coerceIn(0f, 1f)
    }

    /** Slider position [0..1] (perceptual) → linear display brightness float. */
    fun sliderToLinear(context: Context, slider: Float): Float = sliderToLinear(getBounds(context), slider)

    /** Same mapping with bounds the caller already resolved (avoids reflection on every touch event). */
    fun sliderToLinear(bounds: Bounds, slider: Float): Float = gammaToLinear(slider, bounds.min, bounds.max)

    /** Locale-safe, never scientific notation (shell `settings`/`cmd` can't parse "1.0E-4"). */
    private fun f(v: Float): String = String.format(java.util.Locale.US, "%.6f", v)

    internal fun intSettingFor(linear: Float, bounds: Bounds): Int {
        if (!bounds.isNormalized) {
            val lo = bounds.min.roundToInt().coerceAtLeast(1)
            val hi = bounds.max.roundToInt().coerceAtLeast(lo)
            return linear.roundToInt().coerceIn(lo, hi)
        }
        val span = (bounds.max - bounds.min).coerceAtLeast(1e-4f)
        val norm = ((linear - bounds.min) / span).coerceIn(0f, 1f)
        return (1 + (norm * 254f).roundToInt()).coerceIn(1, 255)
    }

    internal fun sliderFromSystemValues(
        bounds: Bounds,
        sysFloat: Float,
        intVal: Int,
        auto: Boolean,
        adj: Float,
    ): Float {
        // Manual mode on standard AOSP: the setting is the *target*. `currentBrightness` is the
        // value the panel is ramping through, which made the slider slide back after release.
        if (!auto && bounds.isNormalized && sysFloat.isFinite() && sysFloat >= 0f) {
            return linearToGamma(sysFloat, bounds.min, bounds.max)
        }
        if (bounds.currentBrightness != null) {
            return linearToGamma(bounds.currentBrightness, bounds.min, bounds.max)
        }
        if (!bounds.isNormalized) {
            val linear = if (auto && adj.isFinite() && adj >= bounds.min) {
                adj
            } else {
                intVal.toFloat()
            }
            return linearToGamma(linear, bounds.min, bounds.max)
        }
        if (sysFloat.isFinite() && sysFloat >= 0f) {
            return linearToGamma(sysFloat, bounds.min, bounds.max)
        }
        if (auto && adj.isFinite() && adj in -1f..1f) {
            return ((adj + 1f) / 2f).coerceIn(0f, 1f)
        }
        return linearToGamma(((intVal - 1).coerceIn(0, 254)) / 254f, 0f, 1f)
    }

    fun read(context: Context): Float {
        val cr = context.contentResolver
        val bounds = getBounds(context)
        val sysFloat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { Settings.System.getFloat(cr, KEY_BRIGHTNESS_FLOAT, Float.NaN) }
                .getOrDefault(Float.NaN)
        } else {
            Float.NaN
        }
        val auto = isAuto(context)
        val adj = if (auto) {
            runCatching { Settings.System.getFloat(cr, KEY_AUTO_BRIGHTNESS_ADJ, Float.NaN) }
                .getOrDefault(Float.NaN)
        } else {
            Float.NaN
        }
        val intVal = runCatching {
            Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(if (bounds.isNormalized) 128 else ((bounds.min + bounds.max) * 0.4f).roundToInt())

        return sliderFromSystemValues(bounds, sysFloat, intVal, auto, adj)
    }

    fun isAuto(context: Context): Boolean = try {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) ==
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    } catch (_: Exception) {
        false
    }

    /**
     * Applies brightness live when WRITE_SETTINGS is granted. In adaptive mode on standard AOSP
     * it writes `screen_auto_brightness_adj` [-1..1]; on OEM non-normalized scales it writes the
     * display-range integer to `screen_brightness` (and `screen_auto_brightness_adj` if permitted).
     */
    fun writeLive(context: Context, slider: Float): Boolean {
        if (!Settings.System.canWrite(context)) return false
        val s = slider.coerceIn(0f, 1f)
        val bounds = getBounds(context)
        return try {
            val cr = context.contentResolver
            if (isAuto(context) && bounds.isNormalized) {
                val adj = (s * 2f - 1f).coerceIn(-1f, 1f)
                // Private key: normal apps get IllegalArgumentException here → caller falls back to shell.
                Settings.System.putFloat(cr, KEY_AUTO_BRIGHTNESS_ADJ, adj)
            } else {
                val linear = gammaToLinear(s, bounds.min, bounds.max)
                val intVal = intSettingFor(linear, bounds)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && bounds.isNormalized) {
                    runCatching { Settings.System.putFloat(cr, KEY_BRIGHTNESS_FLOAT, linear) }
                }
                if (isAuto(context) && !bounds.isNormalized) {
                    runCatching { Settings.System.putFloat(cr, KEY_AUTO_BRIGHTNESS_ADJ, intVal.toFloat()) }
                }
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, intVal)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    /** Blocking; call off the main thread. Uses DisplayManager / Settings via Shizuku, ADB or root. */
    fun commitViaShell(context: Context, slider: Float): Boolean {
        val s = slider.coerceIn(0f, 1f)
        val bounds = getBounds(context)
        return if (isAuto(context) && bounds.isNormalized) {
            val adj = (s * 2f - 1f).coerceIn(-1f, 1f)
            CcActions.shell("settings put system $KEY_AUTO_BRIGHTNESS_ADJ ${f(adj)}")
        } else {
            val linear = gammaToLinear(s, bounds.min, bounds.max)
            val intVal = intSettingFor(linear, bounds)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                CcActions.shell("cmd display set-brightness ${f(linear)}") ||
                    CcActions.shell("settings put system screen_brightness $intVal")
            } else {
                CcActions.shell("settings put system screen_brightness $intVal")
            }
        }
    }

    fun setAuto(context: Context, auto: Boolean): Boolean {
        val mode = if (auto) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        if (Settings.System.canWrite(context)) {
            return try {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, mode)
                true
            } catch (_: Exception) {
                false
            }
        }
        return CcActions.shell("settings put system screen_brightness_mode $mode")
    }
}

object CcVolume {
    fun read(context: Context): Float {
        val am = context.getSystemService(AudioManager::class.java)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    fun write(context: Context, fraction: Float) {
        val am = context.getSystemService(AudioManager::class.java)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        if (target != am.getStreamVolume(AudioManager.STREAM_MUSIC)) {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }
}
