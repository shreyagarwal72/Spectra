// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.walkietalkie

import app.spectra.tweaker.i18n.trText
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.abs

/** Keeps the walkie talkie alive in the background and shows a hold-to-talk bubble. */
class WalkieTalkieService : Service() {
    private var bubble: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, trText("Walkie Talkie"), NotificationManager.IMPORTANCE_LOW),
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, WalkieTalkieService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(trText("Walkie Talkie listening"))
            .setContentText(trText("Channel: ${WalkieTalkieManager.channel}"))
            .setOngoing(true)
            .addAction(0, trText("Turn off"), stop)
            .build()
        try {
            startForeground(4210, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        WalkieTalkieManager.start(this)
        running.value = true
        if (bubble == null && Settings.canDrawOverlays(this)) showBubble()
        return START_NOT_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        val wm = getSystemService(WindowManager::class.java)
        val px = resources.displayMetrics.density
        val circle = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(IDLE) }
        val view = TextView(this).apply {
            text = trText("TALK")
            contentDescription = trText("Hold to talk, drag to move")
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = circle
        }
        val params = WindowManager.LayoutParams(
            (72 * px).toInt(), (72 * px).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; x = (16 * px).toInt(); y = (200 * px).toInt() }
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        view.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = params.x; startY = params.y; dragging = false
                    circle.setColor(LIVE)
                    WalkieTalkieManager.startTalking()
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - downX) > slop * 3 || abs(e.rawY - downY) > slop * 3) dragging = true
                    if (dragging) {
                        WalkieTalkieManager.stopTalking()
                        circle.setColor(IDLE)
                        params.x = startX + (e.rawX - downX).toInt()
                        params.y = startY + (e.rawY - downY).toInt()
                        runCatching { wm.updateViewLayout(view, params) }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    WalkieTalkieManager.stopTalking()
                    circle.setColor(IDLE)
                }
            }
            true
        }
        if (runCatching { wm.addView(view, params) }.isSuccess) bubble = view
    }

    override fun onDestroy() {
        bubble?.let { runCatching { getSystemService(WindowManager::class.java).removeViewImmediate(it) } }
        bubble = null
        running.value = false
        WalkieTalkieManager.stop()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "spectra_walkie"
        private const val ACTION_STOP = "app.spectra.tweaker.ACTION_STOP_WALKIE"
        private const val IDLE = 0xFF00796B.toInt()
        private const val LIVE = 0xFFD32F2F.toInt()
        val running = MutableStateFlow(false)

        fun start(context: Context) {
            context.startForegroundService(Intent(context, WalkieTalkieService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WalkieTalkieService::class.java))
        }
    }
}
