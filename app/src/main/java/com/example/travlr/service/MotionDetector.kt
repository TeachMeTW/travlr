package com.example.travlr.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import com.example.travlr.util.AppLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

/**
 * Detects device motion using two signals:
 * 1. Accelerometer variance (primary, fast on real devices)
 * 2. GPS displacement (fallback, works on emulators)
 *
 * Transitions:
 * - idle → moving: 3 seconds of accelerometer motion OR GPS displacement > 30m
 * - moving → idle: 60 seconds of accelerometer stillness AND no GPS displacement
 */
class MotionDetector(context: Context) : SensorEventListener {

    companion object {
        private const val TAG = "Motion"
        private const val WINDOW_SIZE = 50 // ~10 seconds at SENSOR_DELAY_NORMAL
        private const val VARIANCE_THRESHOLD = 0.3f
        private const val IDLE_DELAY_MS = 60_000L // 60s of stillness before idle
        private const val MOVING_DELAY_MS = 3_000L // 3s of motion before moving
        private const val DISPLACEMENT_THRESHOLD_M = 30f // GPS displacement to force moving
    }

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _isMoving = MutableStateFlow(true) // assume moving on start
    val isMoving: StateFlow<Boolean> = _isMoving.asStateFlow()

    private val magnitudeWindow = ArrayDeque<Float>(WINDOW_SIZE + 1)
    private var lastTransitionTime = System.currentTimeMillis()
    private var accelerometerMoving = true

    // GPS displacement tracking
    private var lastIdleLocation: Location? = null
    private var previousGpsLocation: Location? = null
    private var gpsMoving = false

    // Throttle logging
    private var evalCount = 0

    fun start() {
        _isMoving.value = true
        accelerometerMoving = true
        gpsMoving = false
        lastTransitionTime = System.currentTimeMillis()
        lastIdleLocation = null
        previousGpsLocation = null
        evalCount = 0
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
            AppLogger.i(TAG, "Started (accelerometer available)")
        } else {
            AppLogger.w(TAG, "Started (NO accelerometer — GPS displacement only)")
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        magnitudeWindow.clear()
        lastIdleLocation = null
        previousGpsLocation = null
        AppLogger.i(TAG, "Stopped")
    }

    /**
     * Called by the service on every GPS fix.
     * Tracks consecutive displacement to keep the device marked as moving
     * even when the accelerometer says still (e.g. emulator).
     * Returns true if displacement forced a wake from idle.
     */
    fun onGpsLocationReceived(location: Location): Boolean {
        var wokeFromIdle = false

        // Check displacement from idle anchor (wake from idle)
        val idleLoc = lastIdleLocation
        if (idleLoc != null) {
            val dist = idleLoc.distanceTo(location)
            if (dist > DISPLACEMENT_THRESHOLD_M && !_isMoving.value) {
                AppLogger.i(TAG, "GPS displacement %.0fm > %.0fm threshold — waking from idle".format(dist, DISPLACEMENT_THRESHOLD_M))
                _isMoving.value = true
                gpsMoving = true
                lastTransitionTime = System.currentTimeMillis()
                lastIdleLocation = null
                wokeFromIdle = true
            } else {
                AppLogger.d(TAG, "GPS displacement from idle anchor: %.0fm (threshold=%.0fm)".format(dist, DISPLACEMENT_THRESHOLD_M))
            }
        }

        // Track consecutive GPS displacement (prevent going idle while moving)
        val prev = previousGpsLocation
        if (prev != null) {
            val dist = prev.distanceTo(location)
            if (dist > DISPLACEMENT_THRESHOLD_M) {
                gpsMoving = true
                lastTransitionTime = System.currentTimeMillis()
            } else {
                gpsMoving = false
            }
        }
        previousGpsLocation = location

        return wokeFromIdle
    }

    /**
     * Called by the service when transitioning to idle.
     * Saves the location for displacement checking.
     */
    fun setIdleLocation(location: Location) {
        lastIdleLocation = location
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val magnitude = sqrt(x * x + y * y + z * z)

        magnitudeWindow.addLast(magnitude)
        if (magnitudeWindow.size > WINDOW_SIZE) magnitudeWindow.removeFirst()
        if (magnitudeWindow.size < WINDOW_SIZE) return

        val mean = magnitudeWindow.average().toFloat()
        var varianceSum = 0f
        for (m in magnitudeWindow) {
            val diff = m - mean
            varianceSum += diff * diff
        }
        val variance = varianceSum / WINDOW_SIZE

        val sensorSaysMoving = variance > VARIANCE_THRESHOLD
        val now = System.currentTimeMillis()

        // Either signal (accelerometer OR gps displacement) counts as moving
        val eitherMoving = sensorSaysMoving || gpsMoving

        if (eitherMoving != accelerometerMoving) {
            accelerometerMoving = eitherMoving
            lastTransitionTime = now
        }

        val elapsed = now - lastTransitionTime
        val currentlyMoving = _isMoving.value

        // Log every 10th evaluation (~2 seconds) to avoid spam
        evalCount++
        if (evalCount % 10 == 0) {
            AppLogger.d(TAG, "variance=%.3f threshold=%.1f accel=%s gps=%s state=%s elapsed=%.0fs".format(
                variance, VARIANCE_THRESHOLD,
                if (sensorSaysMoving) "moving" else "still",
                if (gpsMoving) "moving" else "still",
                if (currentlyMoving) "MOVING" else "IDLE",
                elapsed / 1000f
            ))
        }

        if (currentlyMoving && !accelerometerMoving && elapsed >= IDLE_DELAY_MS) {
            // Been still for 60s (both accelerometer and GPS) → go idle
            AppLogger.i(TAG, "-> IDLE (still for ${elapsed/1000}s)")
            _isMoving.value = false
        } else if (!currentlyMoving && accelerometerMoving && elapsed >= MOVING_DELAY_MS) {
            // Been moving for 3s → go active
            AppLogger.i(TAG, "-> MOVING (motion for ${elapsed/1000}s)")
            _isMoving.value = true
            lastIdleLocation = null
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
