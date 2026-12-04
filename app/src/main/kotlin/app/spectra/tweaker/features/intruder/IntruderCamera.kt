// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.intruder

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import java.io.File

/** One-shot front camera still, without a preview. */
object IntruderCamera {
    private const val WARMUP_FRAMES = 12
    private const val TIMEOUT_MS = 6_000L

    @SuppressLint("MissingPermission")
    fun capture(context: Context, target: File, onDone: (Boolean) -> Unit) {
        val manager = context.getSystemService(CameraManager::class.java)
        val thread = HandlerThread("intruder-camera").apply { start() }
        val handler = Handler(thread.looper)
        var device: CameraDevice? = null
        var reader: ImageReader? = null
        var finished = false

        fun finish(ok: Boolean) {
            if (finished) return
            finished = true
            handler.removeCallbacksAndMessages(null)
            runCatching { device?.close() }
            runCatching { reader?.close() }
            thread.quitSafely()
            onDone(ok)
        }

        handler.post {
            try {
                val id = manager.cameraIdList.first {
                    manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                        CameraCharacteristics.LENS_FACING_FRONT
                }
                val chars = manager.getCameraCharacteristics(id)
                val sizes = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!
                    .getOutputSizes(ImageFormat.JPEG)
                val size = sizes.filter { it.width <= 1920 }.maxByOrNull { it.width * it.height }
                    ?: sizes.minBy { it.width * it.height }
                val rotation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
                val images = ImageReader.newInstance(size.width, size.height, ImageFormat.JPEG, 3)
                reader = images
                var frames = 0
                images.setOnImageAvailableListener({ r ->
                    if (finished) return@setOnImageAvailableListener
                    val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                    // Early frames are dark until auto exposure settles.
                    val keep = ++frames >= WARMUP_FRAMES
                    val ok = keep && runCatching {
                        val buffer = image.planes[0].buffer
                        target.writeBytes(ByteArray(buffer.remaining()).also { buffer.get(it) })
                    }.isSuccess
                    image.close()
                    if (keep) finish(ok)
                }, handler)

                manager.openCamera(id, object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        if (finished) { camera.close(); return }
                        device = camera
                        try {
                            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                addTarget(images.surface)
                                set(CaptureRequest.JPEG_ORIENTATION, rotation)
                            }.build()
                            camera.createCaptureSession(SessionConfiguration(
                                SessionConfiguration.SESSION_REGULAR,
                                listOf(OutputConfiguration(images.surface)),
                                { handler.post(it) },
                                object : CameraCaptureSession.StateCallback() {
                                    override fun onConfigured(session: CameraCaptureSession) {
                                        runCatching { session.setRepeatingRequest(request, null, handler) }
                                            .onFailure { finish(false) }
                                    }
                                    override fun onConfigureFailed(session: CameraCaptureSession) = finish(false)
                                },
                            ))
                        } catch (_: Exception) {
                            finish(false)
                        }
                    }
                    override fun onDisconnected(camera: CameraDevice) = finish(false)
                    override fun onError(camera: CameraDevice, error: Int) = finish(false)
                }, handler)
                handler.postDelayed({ finish(false) }, TIMEOUT_MS)
            } catch (_: Exception) {
                finish(false)
            }
        }
    }
}
