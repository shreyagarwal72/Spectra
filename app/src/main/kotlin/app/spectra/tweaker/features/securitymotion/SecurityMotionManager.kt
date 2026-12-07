package app.spectra.tweaker.features.securitymotion

import android.app.KeyguardManager
import android.content.Context
import android.hardware.*
import android.os.Handler
import android.os.Looper
import kotlin.math.sqrt

class SecurityMotionManager(private val context: Context) : SensorEventListener {
    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    var sensitivity = 0.5f
    var onMotionDetected: (() -> Unit)? = null

    // Gravity baseline (low-pass). Seeded from the first sample: starting it at 0 made the whole
    // 1 g look like movement until the filter caught up.
    private val gravityEma = FloatArray(3)
    private var seeded = false
    private var sampleCount = 0
    private var wasLocked = false
    private val SETTLE_SAMPLES = 15   // let the phone rest after arming (~3 s at SENSOR_DELAY_NORMAL)

    // Cooldown
    private var lastAlarm = 0L
    private val COOLDOWN_MS = 6_000L

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val v = event.values

        if (!seeded) {
            for (i in 0..2) gravityEma[i] = v[i]
            seeded = true
            return
        }

        // Dynamic acceleration = sample minus the baseline as it was BEFORE this sample, so a sudden
        // jolt is not partly absorbed into its own baseline.
        val dx = v[0] - gravityEma[0]
        val dy = v[1] - gravityEma[1]
        val dz = v[2] - gravityEma[2]
        val alpha = 0.9f
        for (i in 0..2) gravityEma[i] = alpha * gravityEma[i] + (1f - alpha) * v[i]

        // Only a locked phone is "guarded": walking or shaking it while you are using it is not theft.
        // Each time the phone becomes locked, wait for it to settle so putting it down doesn't count.
        val locked = keyguard?.isKeyguardLocked ?: true
        if (!locked) {
            wasLocked = false
            sampleCount = 0
            return
        }
        if (!wasLocked) {
            wasLocked = true
            sampleCount = 0
        }

        if (++sampleCount < SETTLE_SAMPLES) return
        val mag = sqrt(dx * dx + dy * dy + dz * dz)

        // threshold: 1.5 m/s² (high sensitivity) .. 4.5 m/s² (low)
        val threshold = 1.5f + (1f - sensitivity) * 3.0f
        val now = System.currentTimeMillis()
        if (mag > threshold && now - lastAlarm > COOLDOWN_MS) {
            lastAlarm = now
            handler.post { onMotionDetected?.invoke() }
        }
    }

    fun start() {
        if (running) return
        sampleCount = 0; seeded = false; wasLocked = false; lastAlarm = 0L
        gravityEma.fill(0f)
        // A wake-up accelerometer keeps delivering events (and wakes the CPU) while the screen is
        // off, which is exactly when a theft alarm matters.
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        running = true
    }

    fun stop() {
        if (!running) return
        sm.unregisterListener(this)
        handler.removeCallbacksAndMessages(null)
        running = false
    }

    override fun onAccuracyChanged(s: Sensor, a: Int) {}
}
