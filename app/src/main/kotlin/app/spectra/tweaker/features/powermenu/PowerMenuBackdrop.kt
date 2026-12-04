// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.WindowManager
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Decides what goes behind the power menu card, in this order:
 *  1. native window blur (Android 12+, only when the system reports it is enabled),
 *  2. a blurred screenshot taken through the accessibility service,
 *  3. a blurred screenshot taken through Shizuku or root (`screencap`),
 *  4. a solid dim, only when all of the above fail or the screen is protected.
 */
object PowerMenuBackdrop {
    private const val TAG = "SpectraPowerMenu"
    private const val SHOT_TIMEOUT_MS = 1_800L
    private const val DOWNSCALE = 6

    enum class Kind { NATIVE, SHOT, SOLID }

    /** [note] is a short, user-facing reason when the result is weaker than a real blur. */
    class Result(val kind: Kind, val bitmap: Bitmap?, val note: String?)

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun prepare(
        windowManager: WindowManager,
        a11y: AccessibilityService?,
        forceScreenshot: Boolean,
    ): Result {
        val nativeOk = !forceScreenshot && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)
        if (nativeOk) return Result(Kind.NATIVE, null, null)

        val failures = mutableListOf<String>()
        var sawBlank = false

        if (a11y != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bmp = withTimeoutOrNull(SHOT_TIMEOUT_MS) { shotViaAccessibility(a11y, failures) }
            if (bmp != null) {
                if (isBlank(bmp)) { sawBlank = true; bmp.recycle() } else return Result(Kind.SHOT, bmp, null)
            }
        } else if (a11y == null) {
            failures += "accessibility service is off"
        }

        // hasRoot() may run `su`, so never on the main thread.
        val canShell = withContext(Dispatchers.IO) { ShizukuManager.isReady() || PowerMenuTrigger.hasRoot() }
        if (canShell) {
            val bmp = withTimeoutOrNull(SHOT_TIMEOUT_MS + 700) { ioScope.async { shotViaShell() }.await() }
            if (bmp != null) {
                if (isBlank(bmp)) { sawBlank = true; bmp.recycle() } else return Result(Kind.SHOT, bmp, null)
            } else failures += "screencap failed"
        } else {
            failures += "no Shizuku or root"
        }

        val note = if (sawBlank) "This screen is protected, so the menu uses a plain dim background."
        else "Could not blur the background (${failures.joinToString(", ")}). Using a plain dim instead."
        Log.w(TAG, "backdrop fell back to solid: $note")
        return Result(Kind.SOLID, null, note)
    }

    private suspend fun shotViaAccessibility(a11y: AccessibilityService, failures: MutableList<String>): Bitmap? =
        suspendCancellableCoroutine { cont ->
            try {
                a11y.takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    a11y.mainExecutor,
                    object : AccessibilityService.TakeScreenshotCallback {
                        override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                            val out = try {
                                val hw = screenshot.hardwareBuffer
                                val wrapped = Bitmap.wrapHardwareBuffer(hw, screenshot.colorSpace)
                                val soft = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                                wrapped?.recycle()
                                hw.close()
                                soft?.let { shrink(it) }
                            } catch (e: Exception) {
                                Log.w(TAG, "screenshot decode failed", e)
                                null
                            }
                            if (out == null) failures += "screenshot decode failed"
                            if (cont.isActive) cont.resume(out)
                        }

                        override fun onFailure(errorCode: Int) {
                            failures += "accessibility screenshot error $errorCode"
                            if (cont.isActive) cont.resume(null)
                        }
                    },
                )
            } catch (e: Exception) {
                // Typically: canTakeScreenshot not granted until the service is re-enabled.
                failures += "accessibility screenshot unavailable"
                Log.w(TAG, "takeScreenshot threw", e)
                if (cont.isActive) cont.resume(null)
            }
        }

    private fun shotViaShell(): Bitmap? = try {
        val bytes: ByteArray? = if (ShizukuManager.isReady()) {
            ShizukuProcessHelper.newProcess(arrayOf("screencap", "-p"))?.let { p ->
                val data = p.inputStream.readBytes()
                p.waitFor()
                data
            }
        } else {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "screencap -p"))
            val data = p.inputStream.readBytes()
            p.waitFor()
            data
        }
        if (bytes == null || bytes.size < 100) null
        else BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = 4 })
    } catch (e: Exception) {
        Log.w(TAG, "shell screencap failed", e)
        null
    }

    private fun shrink(src: Bitmap): Bitmap {
        val w = (src.width / DOWNSCALE).coerceAtLeast(1)
        val h = (src.height / DOWNSCALE).coerceAtLeast(1)
        val out = Bitmap.createScaledBitmap(src, w, h, true)
        if (out !== src) src.recycle()
        return out
    }

    /** Protected (FLAG_SECURE) content comes back black; treat an all-black grab as unusable. */
    private fun isBlank(bmp: Bitmap): Boolean {
        val steps = 12
        for (yi in 0 until steps) for (xi in 0 until steps) {
            val px = bmp.getPixel(
                ((bmp.width - 1) * xi / (steps - 1)),
                ((bmp.height - 1) * yi / (steps - 1)),
            )
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            if (r + g + b > 12) return false
        }
        return true
    }
}
