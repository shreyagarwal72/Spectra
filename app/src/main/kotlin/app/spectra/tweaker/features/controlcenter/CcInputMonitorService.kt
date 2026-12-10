// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.os.Binder
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.util.Log
import android.view.Display
import android.view.InputChannel
import android.view.InputEvent
import android.view.InputEventReceiver
import android.view.MotionEvent
import android.view.VelocityTracker
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Shizuku UserService (runs in shell uid) that monitors system-wide touch events via
 * `InputManagerGlobal.monitorGestureInput` and an [InputEventReceiver] on a dedicated [HandlerThread].
 *
 * Only touches starting inside the configured top-edge strip are tracked; once a downward pull
 * is confirmed by [CcPullRecognizer], `pilferPointers()` cancels the underlying app/SystemUI
 * touch stream and one-way binder callbacks drive the panel in the app process.
 */
class CcInputMonitorService : Binder() {

    private var monitor: Any? = null
    private var receiver: InputEventReceiver? = null
    private var thread: HandlerThread? = null
    @Volatile private var callback: IBinder? = null
    @Volatile private var active = false
    @Volatile private var triggerConfig = CcTriggerConfig(
        side = CcPrefs.ZONE_SPLIT,
        widthFraction = 0.5f,
        edgeHeightPx = 96,
        screenWidthPx = 1080,
        touchSlopPx = 24f,
    )

    private val recognizer = CcPullRecognizer(object : CcPullRecognizer.Listener {
        override fun onTouchDown(panel: Int) {}

        override fun onPullStart(panel: Int): Boolean {
            if (!active) return false
            pilferPointers()
            sendPullStart(panel)
            return true
        }

        override fun onPullProgress(dyPx: Float) {
            sendPullProgress(dyPx)
        }

        override fun onPullEnd(velocityY: Float, distancePx: Float, durationMs: Long) {
            sendPullEnd(velocityY, distancePx, durationMs)
        }

        override fun onTouchAbandoned(rejected: Boolean) {}
    })

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        when (code) {
            TRANSACTION_START -> {
                data.enforceInterface(DESCRIPTOR)
                callback = data.readStrongBinder()
                readConfig(data)
                val (ok, detail) = startMonitor()
                reply?.writeNoException()
                reply?.writeInt(if (ok) 1 else 0)
                reply?.writeString(detail)
                notifyStatus(ok, detail)
                return true
            }
            TRANSACTION_UPDATE_CONFIG -> {
                data.enforceInterface(DESCRIPTOR)
                readConfig(data)
                reply?.writeNoException()
                return true
            }
            TRANSACTION_STOP -> {
                data.enforceInterface(DESCRIPTOR)
                stopMonitor()
                reply?.writeNoException()
                return true
            }
            TRANSACTION_DESTROY -> {
                stopMonitor()
                reply?.writeNoException()
                Thread {
                    runCatching { Thread.sleep(50) }
                    System.exit(0)
                }.start()
                return true
            }
        }
        return super.onTransact(code, data, reply, flags)
    }

    private fun readConfig(data: Parcel) {
        val side = data.readString() ?: CcPrefs.ZONE_SPLIT
        val widthFraction = data.readFloat()
        val edgeHeightPx = data.readInt()
        val screenWidthPx = data.readInt()
        val touchSlopPx = data.readFloat()
        val isActive = data.readInt() == 1
        triggerConfig = CcTriggerConfig(
            side = side,
            widthFraction = widthFraction,
            edgeHeightPx = edgeHeightPx,
            screenWidthPx = screenWidthPx,
            touchSlopPx = touchSlopPx,
        )
        active = isActive
    }

    private fun startMonitor(): Pair<Boolean, String> {
        if (monitor != null && receiver != null) {
            return true to "Monitoring (shell uid)"
        }
        stopMonitor()
        return try {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/hardware/input/",
                "Landroid/view/InputMonitor;",
                "Landroid/view/InputChannel;",
                "Landroid/view/InputEventReceiver;",
            )
            val imGlobal = runCatching {
                Class.forName("android.hardware.input.InputManagerGlobal")
                    .getMethod("getInstance")
                    .invoke(null)
            }.getOrNull()
            val im = imGlobal ?: Class.forName("android.hardware.input.InputManager")
                .getMethod("getInstance")
                .invoke(null)
                ?: return false to "InputManager instance unavailable"

            val method = im.javaClass.getMethod(
                "monitorGestureInput",
                String::class.java,
                Int::class.javaPrimitiveType,
            )
            val created = method.invoke(im, "spectra-cc", Display.DEFAULT_DISPLAY)
                ?: return false to "monitorGestureInput returned null"
            val channel = created.javaClass.getMethod("getInputChannel").invoke(created) as? InputChannel
                ?: run {
                    runCatching { created.javaClass.getMethod("dispose").invoke(created) }
                    return false to "InputChannel unavailable"
                }

            val ht = HandlerThread("cc-input-monitor").apply { start() }
            thread = ht
            monitor = created
            receiver = MonitorReceiver(channel, ht.looper)
            val msg = "Monitoring (shell uid)"
            Log.i(TAG, msg)
            true to msg
        } catch (t: Throwable) {
            stopMonitor()
            val cause = t.cause ?: t
            val msg = "${cause.javaClass.simpleName}: ${cause.message}"
            Log.w(TAG, "startMonitor failed: $msg")
            false to msg
        }
    }

    private fun pilferPointers() {
        val m = monitor ?: return
        runCatching { m.javaClass.getMethod("pilferPointers").invoke(m) }
    }

    private fun stopMonitor() {
        active = false
        receiver?.let { r -> runCatching { r.dispose() } }
        receiver = null
        monitor?.let { m -> runCatching { m.javaClass.getMethod("dispose").invoke(m) } }
        monitor = null
        thread?.quitSafely()
        thread = null
    }

    private fun notifyStatus(ok: Boolean, detail: String) {
        val cb = callback ?: return
        val p = Parcel.obtain()
        try {
            p.writeInterfaceToken(CALLBACK_DESCRIPTOR)
            p.writeInt(if (ok) 1 else 0)
            p.writeString(detail)
            cb.transact(CB_ON_STATUS, p, null, FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            p.recycle()
        }
    }

    private fun sendPullStart(panel: Int) {
        val cb = callback ?: return
        val p = Parcel.obtain()
        try {
            p.writeInterfaceToken(CALLBACK_DESCRIPTOR)
            p.writeInt(panel)
            cb.transact(CB_ON_PULL_START, p, null, FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            p.recycle()
        }
    }

    private fun sendPullProgress(dyPx: Float) {
        val cb = callback ?: return
        val p = Parcel.obtain()
        try {
            p.writeInterfaceToken(CALLBACK_DESCRIPTOR)
            p.writeFloat(dyPx)
            cb.transact(CB_ON_PULL_PROGRESS, p, null, FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            p.recycle()
        }
    }

    private fun sendPullEnd(velocityY: Float, distancePx: Float, durationMs: Long) {
        val cb = callback ?: return
        val p = Parcel.obtain()
        try {
            p.writeInterfaceToken(CALLBACK_DESCRIPTOR)
            p.writeFloat(velocityY)
            p.writeFloat(distancePx)
            p.writeLong(durationMs)
            cb.transact(CB_ON_PULL_END, p, null, FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            p.recycle()
        }
    }

    private inner class MonitorReceiver(
        channel: InputChannel,
        looper: Looper,
    ) : InputEventReceiver(channel, looper) {
        private var tracker: VelocityTracker? = null

        override fun onInputEvent(event: InputEvent) {
            try {
                if (active && event is MotionEvent) {
                    val cfg = triggerConfig
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            tracker?.recycle()
                            tracker = VelocityTracker.obtain().also { it.addMovement(event) }
                            recognizer.onDown(
                                x = event.rawX,
                                y = event.rawY,
                                eventTimeMs = event.eventTime,
                                cfg = cfg,
                                requireEdgeBounds = true,
                            )
                        }
                        MotionEvent.ACTION_POINTER_DOWN -> {
                            recognizer.onPointerDown(event.pointerCount)
                        }
                        MotionEvent.ACTION_MOVE -> {
                            tracker?.addMovement(event)
                            recognizer.onMove(
                                x = event.rawX,
                                y = event.rawY,
                                eventTimeMs = event.eventTime,
                                touchSlopPx = cfg.touchSlopPx,
                            )
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            tracker?.addMovement(event)
                            tracker?.computeCurrentVelocity(1000)
                            val vy = tracker?.yVelocity ?: 0f
                            tracker?.recycle()
                            tracker = null
                            recognizer.onUpOrCancel(
                                x = event.rawX,
                                y = event.rawY,
                                eventTimeMs = event.eventTime,
                                isCancel = event.actionMasked == MotionEvent.ACTION_CANCEL,
                                touchSlopPx = cfg.touchSlopPx,
                                velocityOverrideY = vy,
                            )
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "onInputEvent error: ${t.message}")
            } finally {
                finishInputEvent(event, false)
            }
        }
    }

    companion object {
        private const val TAG = "CcInputMonitor"
        const val DESCRIPTOR = "app.spectra.tweaker.features.controlcenter.ICcInputMonitor"
        const val CALLBACK_DESCRIPTOR = "app.spectra.tweaker.features.controlcenter.ICcInputCallback"
        const val TRANSACTION_START = FIRST_CALL_TRANSACTION + 1
        const val TRANSACTION_UPDATE_CONFIG = FIRST_CALL_TRANSACTION + 2
        const val TRANSACTION_STOP = FIRST_CALL_TRANSACTION + 3
        private const val TRANSACTION_DESTROY = 16777114

        const val CB_ON_STATUS = FIRST_CALL_TRANSACTION + 1
        const val CB_ON_PULL_START = FIRST_CALL_TRANSACTION + 2
        const val CB_ON_PULL_PROGRESS = FIRST_CALL_TRANSACTION + 3
        const val CB_ON_PULL_END = FIRST_CALL_TRANSACTION + 4
    }
}
