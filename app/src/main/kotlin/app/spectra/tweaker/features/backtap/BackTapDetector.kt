// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.backtap

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.PowerManager
import kotlin.math.abs

/**
 * Clean-room accelerometer/linear-acceleration back-tap impulse detector
 * supporting double-tap, triple-tap, sensitivity tuning, and contextual gates.
 */
class BackTapDetector(
    private val context: Context,
    private val onDoubleTap: () -> Unit,
    private val onTripleTap: () -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var accelSensor: Sensor? = null
    private var proxSensor: Sensor? = null
    private var isNearPocket = false

    @Volatile var sensitivity: Float = 0.5f
    @Volatile var gateScreenOff: Boolean = true
    @Volatile var gateInCall: Boolean = true
    @Volatile var gatePocket: Boolean = true

    private var lastZ = 0f
    private var lastTapMs = 0L
    private var tapCount = 0
    private var lastTriggerMs = 0L

    private val proxListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val maxRange = proxSensor?.maximumRange ?: 5f
            isNearPocket = event.values[0] < maxRange.coerceAtMost(3f)
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start() {
        val sm = sensorManager ?: return
        accelSensor = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        proxSensor = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY)

        accelSensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        proxSensor?.let { sm.registerListener(proxListener, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
        sensorManager?.unregisterListener(proxListener)
        tapCount = 0
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (passesGates().not()) return

        val z = event.values[2]
        val deltaZ = abs(z - lastZ)
        lastZ = z

        // Higher sensitivity -> lower threshold (range ~4.5 to ~16.0 m/s^2)
        val threshold = 16.0f - (sensitivity.coerceIn(0.1f, 1.0f) * 11.5f)
        val now = System.currentTimeMillis()

        if (deltaZ > threshold && now - lastTapMs > 95L && now - lastTriggerMs > 600L) {
            if (now - lastTapMs <= 420L) {
                tapCount++
            } else {
                tapCount = 1
            }
            lastTapMs = now

            when (tapCount) {
                2 -> {
                    lastTriggerMs = now
                    onDoubleTap()
                }
                3 -> {
                    lastTriggerMs = now
                    tapCount = 0
                    onTripleTap()
                }
            }
        } else if (now - lastTapMs > 450L) {
            tapCount = 0
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun passesGates(): Boolean {
        if (gateScreenOff && powerManager?.isInteractive == false) return false
        if (gatePocket && isNearPocket) return false
        if (gateInCall) {
            val mode = audioManager?.mode ?: AudioManager.MODE_NORMAL
            if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION) return false
        }
        return true
    }
}
