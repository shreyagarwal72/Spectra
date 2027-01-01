// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.pixelgrid

import app.spectra.tweaker.i18n.trText
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Overlay View that renders a strictly un-interpolated 1-physical-pixel black dot pattern
 * across the screen using a repeating BitmapShader.
 * On OLED / AMOLED screens, black pixels consume zero power, saving 11% to 50% display battery.
 */
class PixelGridOverlayView(context: Context) : View(context) {

    private val gridPaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
        isDither = false
    }

    private var currentMode: Int = 0

    init {
        setWillNotDraw(false)
        updateSpacing(2)
    }

    fun updateSpacing(mode: Int) {
        val clamped = mode.coerceIn(2, 4)
        if (currentMode == clamped && gridPaint.shader != null) return
        currentMode = clamped

        val bitmap: Bitmap = when (clamped) {
            // Mode 2: 2x2 tile with 1 physical black pixel (25% subpixels off)
            2 -> Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.TRANSPARENT)
                setPixel(0, 0, Color.BLACK)
            }
            // Mode 3: 3x3 tile with 1 physical black pixel (~11% subpixels off, ultra subtle)
            3 -> Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.TRANSPARENT)
                setPixel(0, 0, Color.BLACK)
            }
            // Mode 4: 2x2 checkerboard with 2 black pixels (50% subpixels off, max saving)
            else -> Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.TRANSPARENT)
                setPixel(0, 0, Color.BLACK)
                setPixel(1, 1, Color.BLACK)
            }
        }

        gridPaint.shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), gridPaint)
    }
}

/**
 * Foreground Service running the hardware-accelerated Pixel Grid overlay.
 * Uses TYPE_APPLICATION_OVERLAY with touch pass-through (FLAG_NOT_TOUCHABLE, FLAG_NOT_FOCUSABLE).
 */
class PixelGridService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: PixelGridOverlayView? = null
    private var isViewAdded = false

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var prefsJob: Job? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

                if (level >= 0 && scale > 0) {
                    val pct = (level * 100) / scale
                    handleBatteryCheck(pct, isCharging)
                }
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "spectra_pixel_grid_channel"
        private const val NOTIFICATION_ID = 2049

        const val ACTION_START = "app.spectra.tweaker.pixelgrid.START"
        const val ACTION_STOP = "app.spectra.tweaker.pixelgrid.STOP"
        const val ACTION_UPDATE = "app.spectra.tweaker.pixelgrid.UPDATE"

        fun start(context: Context) {
            val intent = Intent(context, PixelGridService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, PixelGridService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun update(context: Context) {
            val intent = Intent(context, PixelGridService::class.java).apply {
                action = ACTION_UPDATE
            }
            context.startService(intent)
        }

        fun hasOverlayPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else true
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                removeOverlay()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                reloadPreferences()
            }
            else -> {
                startForeground(NOTIFICATION_ID, buildNotification())
                showOverlay()
                reloadPreferences()
            }
        }
        return START_STICKY
    }

    private fun reloadPreferences() {
        prefsJob?.cancel()
        prefsJob = serviceScope.launch {
            val mode = AppPreferences.get(AppPreferences.PIXEL_GRID_MODE, 2).first()
            overlayView?.updateSpacing(mode)
        }
    }

    private fun handleBatteryCheck(batteryPct: Int, isCharging: Boolean) {
        serviceScope.launch {
            val autoEnabled = AppPreferences.get(AppPreferences.PIXEL_GRID_AUTO_BATTERY, false).first()
            if (!autoEnabled) return@launch

            val threshold = AppPreferences.get(AppPreferences.PIXEL_GRID_BATTERY_THRESHOLD, 20).first()
            if (!isCharging && batteryPct <= threshold) {
                if (!isViewAdded) showOverlay()
            } else if (isCharging || batteryPct > threshold) {
                val manualEnabled = AppPreferences.get(AppPreferences.PIXEL_GRID_ENABLED, false).first()
                if (!manualEnabled && isViewAdded) {
                    removeOverlay()
                }
            }
        }
    }

    private fun showOverlay() {
        if (isViewAdded || !hasOverlayPermission(this)) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )

        val view = PixelGridOverlayView(this)
        overlayView = view
        try {
            windowManager?.addView(view, params)
            isViewAdded = true
        } catch (_: Exception) {
            isViewAdded = false
        }
    }

    private fun removeOverlay() {
        if (isViewAdded && overlayView != null) {
            try {
                windowManager?.removeView(overlayView)
            } catch (_: Exception) {}
            isViewAdded = false
            overlayView = null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                trText("OLED Pixel Saver"),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the AMOLED subpixel saver overlay active"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(trText("OLED Pixel Saver Active"))
            .setContentText(trText("Subpixel grid is active to reduce OLED power draw."))
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        prefsJob?.cancel()
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {}
        removeOverlay()
        super.onDestroy()
    }
}
