// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.arcore

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import app.spectra.tweaker.features.appupdater.domain.ApkInstallerHelper
import app.spectra.tweaker.features.appupdater.domain.InstallMode
import app.spectra.tweaker.features.appupdater.domain.InstallResult
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ARCore helper: reports whether the phone's hardware can run ARCore, and installs / removes the
 * ARCore ("Google Play Services for AR") package.
 *
 * Google decides which phones are "supported" with a server-side list, and ADB / Shizuku cannot change
 * that list. What this does is make the real requirements visible and let the user replace the installed
 * ARCore with a build of their own choice (Spectra does not bundle or download one).
 */
object ArCoreHelper {
    const val ARCORE_PKG = "com.google.ar.core"

    enum class Level { OK, WARN, FAIL }

    data class Check(
        val title: String,
        val detail: String,
        val level: Level,
        /** A FAIL on a required check means ARCore cannot work on this phone at all. */
        val required: Boolean,
    )

    data class Report(val checks: List<Check>, val arCoreVersion: String?) {
        val hardwareReady: Boolean get() = checks.none { it.required && it.level == Level.FAIL }
    }

    suspend fun check(context: Context): Report = withContext(Dispatchers.IO) {
        val checks = mutableListOf<Check>()

        checks += if (Build.VERSION.SDK_INT >= 24) {
            Check("Android version", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", Level.OK, true)
        } else {
            Check("Android version", "ARCore needs Android 7.0 (API 24) or newer", Level.FAIL, true)
        }

        checks += cameraCheck(context)

        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        checks += sensorCheck(sm, Sensor.TYPE_ACCELEROMETER, "Accelerometer")
        checks += sensorCheck(sm, Sensor.TYPE_GYROSCOPE, "Gyroscope")

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val gles = am.deviceConfigurationInfo.reqGlEsVersion
        checks += Check(
            "OpenGL ES",
            "Version ${gles shr 16}.${gles and 0xFFFF}",
            if (gles >= 0x30000) Level.OK else Level.FAIL,
            true,
        )

        checks += Check(
            "64-bit support",
            if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) "arm64 available" else "32-bit only. Current ARCore builds target 64-bit",
            if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) Level.OK else Level.WARN,
            false,
        )

        val declared = context.packageManager.hasSystemFeature("android.hardware.camera.ar")
        checks += Check(
            "Phone declares AR support",
            if (declared) "The system reports the AR camera feature" else "Not declared by the phone maker. This is what 'unsupported' usually means",
            if (declared) Level.OK else Level.WARN,
            false,
        )

        val version = installedVersion(context)
        checks += Check(
            "ARCore (Google Play Services for AR)",
            version?.let { "Installed, version $it" } ?: "Not installed",
            if (version != null) Level.OK else Level.WARN,
            false,
        )

        Report(checks, version)
    }

    private fun cameraCheck(context: Context): Check = try {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val back = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
        if (back == null) {
            Check("Camera2 (back camera)", "No back camera found", Level.FAIL, true)
        } else {
            val level = cm.getCameraCharacteristics(back).get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
            val name = when (level) {
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL 3"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
                else -> "unknown"
            }
            val ok = level != CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY
            Check(
                "Camera2 (back camera)",
                if (ok) "Hardware level $name" else "Hardware level LEGACY. Camera2 is too limited for AR",
                if (ok) Level.OK else Level.FAIL,
                true,
            )
        }
    } catch (e: Exception) {
        Check("Camera2 (back camera)", "Could not read the camera: ${e.message ?: "unknown error"}", Level.WARN, true)
    }

    private fun sensorCheck(sm: SensorManager, type: Int, name: String): Check {
        val present = sm.getDefaultSensor(type) != null
        return Check(
            name,
            if (present) "Present" else "Missing. ARCore needs it for motion tracking",
            if (present) Level.OK else Level.FAIL,
            true,
        )
    }

    @Suppress("DEPRECATION")
    fun installedVersion(context: Context): String? = try {
        context.packageManager.getPackageInfo(ARCORE_PKG, 0).versionName ?: "unknown"
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    /**
     * Installs an ARCore APK the user picked. Refuses anything that is not the ARCore package, so this
     * cannot be used as a general-purpose installer.
     */
    suspend fun installPicked(context: Context, uri: Uri, onStatus: (String) -> Unit): InstallResult =
        withContext(Dispatchers.IO) {
            val file = File(context.cacheDir, "arcore_pick.apk")
            try {
                onStatus("Reading the file...")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { input.copyTo(it) }
                } ?: return@withContext InstallResult.Failed("Could not open the selected file")

                @Suppress("DEPRECATION")
                val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
                    ?: return@withContext InstallResult.Failed("That file is not a valid APK")
                if (info.packageName != ARCORE_PKG) {
                    file.delete()
                    return@withContext InstallResult.Failed("That APK is ${info.packageName}, not ARCore ($ARCORE_PKG)")
                }
                ApkInstallerHelper.install(context, file, InstallMode.PACKAGE_INSTALLER_UNATTENDED, onStatus)
            } catch (e: Exception) {
                InstallResult.Failed(e.message ?: "Install failed")
            }
        }

    /** Removes the installed ARCore. Silent through Shizuku when it is ready, otherwise the system dialog. */
    suspend fun uninstall(context: Context): String = withContext(Dispatchers.IO) {
        if (installedVersion(context) == null) return@withContext "ARCore is not installed"
        if (ShizukuManager.isReady()) {
            val (code, out, err) = ShizukuProcessHelper.runCommandDetailed("pm uninstall $ARCORE_PKG")
            if (code == 0 || out.contains("Success", ignoreCase = true)) "ARCore removed"
            else "Could not remove ARCore: ${err.ifBlank { out }.trim().take(120)}"
        } else {
            context.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.parse("package:$ARCORE_PKG")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "Confirm the removal in the system dialog"
        }
    }

    fun openPlayStore(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$ARCORE_PKG"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$ARCORE_PKG"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
