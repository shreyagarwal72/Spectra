// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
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
                    val cm = context.getSystemService(CameraManager::class.java)
                    val camId = cm.cameraIdList.firstOrNull {
                        cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    }
                    if (camId == null) CcResult(false, "This phone has no flashlight.")
                    else {
                        cm.setTorchMode(camId, on)
                        CcResult.OK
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

                else -> CcResult(false, "Unknown tile.")
            }
        } catch (e: Exception) {
            CcResult(false, e.message ?: "That switch failed.")
        }
    }

    /** Where a long press on the tile goes (the same page the system tile opens). */
    fun detailsIntent(id: String): Intent? {
        val intent = when (id) {
            CcTiles.INTERNET, CcTiles.DATA -> Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            CcTiles.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            CcTiles.DND -> Intent("android.settings.ZEN_MODE_SETTINGS")
            CcTiles.AIRPLANE -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            CcTiles.ROTATE, CcTiles.DARK, CcTiles.FONT -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            CcTiles.LOCATION -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            CcTiles.HOTSPOT -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
            CcTiles.SAVER -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            CcTiles.NFC -> Intent(Settings.ACTION_NFC_SETTINGS)
            CcTiles.CAST -> Intent(Settings.ACTION_CAST_SETTINGS)
            CcTiles.ALARM -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            else -> null
        }
        return intent?.let { newTask(it) }
    }

    /** Presses another app's Quick Settings tile through SystemUI (needs Shizuku, ADB or root). */
    suspend fun clickCustomTile(component: String): Boolean = withContext(Dispatchers.IO) {
        shell("cmd statusbar click-tile $component")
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
 * Brightness the way the system slider does it: the slider position is in "gamma" space (finer at
 * the dark end), the setting is an integer 1..255 that maps linearly to the display range.
 * Same curve as AOSP's BrightnessUtils (HLG-style, R/A/B/C constants).
 */
object CcBrightness {
    private const val R = 0.5f
    private const val A = 0.17883277f
    private const val B = 0.28466892f
    private const val C = 0.55991073f

    private fun gammaToLinear(gamma: Float): Float {
        val g = gamma.coerceIn(0f, 1f)
        val ret = if (g <= R) {
            val n = g / R
            n * n
        } else {
            exp((g - C) / A) + B
        }
        return (ret.coerceIn(0f, 12f)) / 12f
    }

    private fun linearToGamma(linear: Float): Float {
        val n = linear.coerceIn(0f, 1f) * 12f
        val ret = if (n <= 1f) sqrt(n) * R else A * ln(n - B) + C
        return ret.coerceIn(0f, 1f)
    }

    private fun settingFor(slider: Float): Int =
        (1 + (gammaToLinear(slider) * 254f).roundToInt()).coerceIn(1, 255)

    fun read(context: Context): Float {
        val value = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (_: Exception) {
            128
        }
        return linearToGamma(((value - 1).coerceIn(0, 254)) / 254f)
    }

    fun isAuto(context: Context): Boolean = try {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) ==
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    } catch (_: Exception) {
        false
    }

    /**
     * Applies the value live when the app may modify system settings. Returns false when it may
     * not, so the caller can fall back to [commitViaShell] once the finger lifts.
     * Dragging while auto-brightness is on switches to manual, because auto mode ignores manual values.
     */
    fun writeLive(context: Context, slider: Float): Boolean {
        if (!Settings.System.canWrite(context)) return false
        return try {
            val cr = context.contentResolver
            if (isAuto(context)) {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            }
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, settingFor(slider))
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Blocking; call off the main thread. */
    fun commitViaShell(slider: Float): Boolean =
        CcActions.shell("settings put system screen_brightness_mode 0 && settings put system screen_brightness ${settingFor(slider)}")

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
