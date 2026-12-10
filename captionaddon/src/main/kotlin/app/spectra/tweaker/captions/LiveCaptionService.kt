// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.captions

import android.annotation.SuppressLint
import android.app.Activity
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import kotlin.concurrent.thread

/** Captions the phone's own playback fully on-device. Audio is never saved or sent anywhere. */
class LiveCaptionService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    @Volatile private var record: AudioRecord? = null
    @Volatile private var active = false
    private var overlay: View? = null
    private var captionView: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (active) return START_NOT_STICKY
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }
        if (data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            val manager = getSystemService(MediaProjectionManager::class.java)
            val granted = checkNotNull(manager.getMediaProjection(Activity.RESULT_OK, data))
            projection = granted
            granted.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() = stopSelf()
            }, main)
            showOverlay()
            val audio = createRecord(granted)
            record = audio
            active = true
            running.value = true
            broadcastState(this, true)
            recognize(audio)
        } catch (e: Exception) {
            fail(e)
        }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun createRecord(granted: MediaProjection): AudioRecord {
        val capture = AudioPlaybackCaptureConfiguration.Builder(granted)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val minimum = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        return AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minimum, SAMPLE_RATE))
            .setAudioPlaybackCaptureConfig(capture)
            .build()
    }

    private fun recognize(audio: AudioRecord) {
        val path = CaptionModelStore.modelDir(this).absolutePath
        thread(name = "live-caption") {
            try {
                Model(path).use { model ->
                    Recognizer(model, SAMPLE_RATE.toFloat()).use { recognizer ->
                        if (!active) return@use
                        audio.startRecording()
                        show("Listening…")
                        val buffer = ShortArray(SAMPLE_RATE / 5)
                        var previous = ""
                        var lastSpeechMs = System.currentTimeMillis()
                        var showingMusicTag = false
                        while (active) {
                            val count = audio.read(buffer, 0, buffer.size)
                            if (count < 0) error("Audio capture stopped ($count)")
                            if (count == 0) continue
                            var energySum = 0L
                            for (i in 0 until count) {
                                val s = buffer[i].toLong()
                                energySum += s * s
                            }
                            val rms = kotlin.math.sqrt(energySum.toDouble() / count)
                            if (recognizer.acceptWaveForm(buffer, count)) {
                                val text = JSONObject(recognizer.result).optString("text")
                                if (text.isNotBlank()) {
                                    previous = text
                                    lastSpeechMs = System.currentTimeMillis()
                                    showingMusicTag = false
                                    show(text)
                                }
                            } else {
                                val partial = JSONObject(recognizer.partialResult).optString("partial")
                                if (partial.isNotBlank()) {
                                    lastSpeechMs = System.currentTimeMillis()
                                    showingMusicTag = false
                                    show("$previous $partial".trim())
                                } else if (rms > 350.0 && System.currentTimeMillis() - lastSpeechMs > 2500L && !showingMusicTag) {
                                    showingMusicTag = true
                                    show("\u266A [Music / Audio]")
                                }
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                if (active) main.post { fail(e) }
            } finally {
                runCatching { audio.release() }
            }
        }
    }

    private fun show(text: String) {
        main.post {
            captionView?.text = text.takeLast(MAX_CHARS)
        }
    }

    private fun fail(error: Throwable) {
        Toast.makeText(this, "Live Caption failed: ${error.message}", Toast.LENGTH_LONG).show()
        stopSelf()
    }

    private var expandedLines = false
    private var closeView: TextView? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var prefListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun pxToDp(value: Int) = (value / resources.displayMetrics.density).toInt()

    /** Applies size, colour and position from [CaptionPrefs] to the floating box. */
    private fun applyOverlayPrefs() {
        val box = overlay as? LinearLayout ?: return
        val params = overlayParams ?: return
        val p = CaptionPrefs.prefs(this)
        val metrics = resources.displayMetrics
        val baseLines = CaptionPrefs.maxLines(p)
        captionView?.apply {
            textSize = CaptionPrefs.textSp(p)
            maxLines = if (expandedLines) maxOf(baseLines + 3, 5) else baseLines
        }
        closeView?.visibility = if (CaptionPrefs.showClose(p)) View.VISIBLE else View.GONE
        (box.background as? GradientDrawable)?.apply {
            setColor(Color.argb((CaptionPrefs.opacity(p) * 255).toInt(), 20, 20, 24))
            setStroke((1f * resources.displayMetrics.density).toInt().coerceAtLeast(1), Color.argb(48, 255, 255, 255))
        }
        params.width = metrics.widthPixels * CaptionPrefs.widthPct(p) / 100
        when (CaptionPrefs.anchor(p)) {
            CaptionAnchor.TOP -> {
                params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                params.x = 0
                params.y = dp(CaptionPrefs.offsetY(p))
            }
            CaptionAnchor.CENTER -> {
                params.gravity = Gravity.CENTER
                params.x = 0
                params.y = dp(CaptionPrefs.offsetY(p))
            }
            CaptionAnchor.BOTTOM -> {
                params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                params.x = 0
                params.y = dp(CaptionPrefs.offsetY(p))
            }
            CaptionAnchor.CUSTOM -> {
                params.gravity = Gravity.TOP or Gravity.START
                params.x = dp(CaptionPrefs.offsetX(p)).coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
                params.y = dp(CaptionPrefs.offsetY(p)).coerceIn(0, metrics.heightPixels - dp(48))
            }
        }
        runCatching { getSystemService(WindowManager::class.java).updateViewLayout(box, params) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showOverlay() {
        val density = resources.displayMetrics.density
        val text = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 16f
            maxLines = 3
            this.text = "Loading speech model\u2026"
        }
        val close = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 18f
            this.text = "\u2715"
            contentDescription = "Stop Live Caption"
            setPadding(dp(14), dp(4), dp(4), dp(4))
            setOnClickListener { stopSelf() }
        }
        val box = LinearLayout(this).apply {
            layoutTransition = android.animation.LayoutTransition()
            setPadding(dp(18), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.argb(225, 20, 20, 24))
                cornerRadius = 24 * density
            }
            addView(text, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(close)
        }
        val params = WindowManager.LayoutParams(
            resources.displayMetrics.widthPixels - dp(32),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(CaptionPrefs.DEFAULT_OFFSET_Y)
        }
        val windows = getSystemService(WindowManager::class.java)

        // Drag to remap: the first move converts any preset into an absolute CUSTOM position,
        // and releasing saves it (snapping to the horizontal centre when close).
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var dragging = false
        box.setOnTouchListener { view, event ->
            val p = CaptionPrefs.prefs(this)
            if (CaptionPrefs.locked(p)) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val loc = IntArray(2)
                    view.getLocationOnScreen(loc)
                    startX = loc[0]
                    startY = loc[1]
                    touchX = event.rawX
                    touchY = event.rawY
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    if (!dragging && (kotlin.math.abs(dx) > dp(6) || kotlin.math.abs(dy) > dp(6))) dragging = true
                    if (dragging) {
                        val metrics = resources.displayMetrics
                        params.gravity = Gravity.TOP or Gravity.START
                        params.x = (startX + dx.toInt()).coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
                        params.y = (startY + dy.toInt()).coerceIn(0, metrics.heightPixels - view.height)
                        windows.updateViewLayout(view, params)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        val metrics = resources.displayMetrics
                        val centeredX = (metrics.widthPixels - params.width) / 2
                        if (CaptionPrefs.snap(p) && kotlin.math.abs(params.x - centeredX) < dp(CaptionPrefs.SNAP_DP)) {
                            params.x = centeredX
                            windows.updateViewLayout(view, params)
                        }
                        p.edit()
                            .putString(CaptionPrefs.KEY_ANCHOR, CaptionAnchor.CUSTOM.name)
                            .putInt(CaptionPrefs.KEY_OFFSET_X, pxToDp(params.x))
                            .putInt(CaptionPrefs.KEY_OFFSET_Y, pxToDp(params.y))
                            .apply()
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        expandedLines = !expandedLines
                        applyOverlayPrefs()
                    }
                    dragging = false
                }
            }
            true
        }
        windows.addView(box, params)
        overlay = box
        overlayParams = params
        captionView = text
        closeView = close
        applyOverlayPrefs()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> main.post { applyOverlayPrefs() } }
        prefListener = listener
        CaptionPrefs.prefs(this).registerOnSharedPreferenceChangeListener(listener)
    }

    private fun notification() = NotificationCompat.Builder(this, CaptionAddonApp.CHANNEL_ID)
        .setContentTitle("Live Caption is on")
        .setContentText("Captions are made on this phone")
        .setSmallIcon(android.R.drawable.ic_btn_speak_now)
        .setOngoing(true)
        .addAction(
            0,
            "Stop",
            PendingIntent.getService(
                this,
                0,
                Intent(this, LiveCaptionService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        .build()

    override fun onDestroy() {
        active = false
        running.value = false
        broadcastState(this, false)
        runCatching { record?.stop() }
        record = null
        projection?.stop()
        projection = null
        overlay?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        prefListener?.let { CaptionPrefs.prefs(this).unregisterOnSharedPreferenceChangeListener(it) }
        prefListener = null
        overlay = null
        overlayParams = null
        captionView = null
        closeView = null
        super.onDestroy()
    }

    companion object {
        private const val ACTION_STOP = "app.spectra.tweaker.captions.action.STOP_CAPTION"
        private const val EXTRA_DATA = "projection_data"
        private const val NOTIFICATION_ID = 7421
        private const val SAMPLE_RATE = 16_000
        private const val MAX_CHARS = 140

        private val running = MutableStateFlow(false)
        val isRunning = running.asStateFlow()

        fun broadcastState(context: Context, isRunning: Boolean) {
            val intent = Intent(CaptionControlReceiver.ACTION_STATE_CHANGED)
                .setPackage(CaptionControlReceiver.MAIN_APP_PACKAGE)
                .putExtra(CaptionControlReceiver.EXTRA_RUNNING, isRunning)
            context.sendBroadcast(intent, CaptionControlReceiver.PERMISSION_CAPTION_CONTROL)
        }

        fun start(context: Context, data: Intent) {
            context.startForegroundService(
                Intent(context, LiveCaptionService::class.java).putExtra(EXTRA_DATA, data),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LiveCaptionService::class.java))
        }

        fun toggle(context: Context) {
            if (running.value) {
                stop(context)
            } else {
                context.startActivity(
                    Intent(context, LiveCaptionConsentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
}
