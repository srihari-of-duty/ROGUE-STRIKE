package com.example.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import kotlin.math.sqrt

data class MotionTelemetry(
    val sway: Offset = Offset.Zero,
    val azimuthDeg: Float = 0f,     // Real-world compass heading 0..360°
    val pitchDeg: Float = 0f,       // Real-world vertical tilt -90..90°
    val rollDeg: Float = 0f,
    val accelG: Float = 1.0f,       // Real-time accelerometer magnitude in G
    val isMovingDodge: Boolean = false
)

/**
 * Fuses REAL Android hardware sensors:
 * - TYPE_ACCELEROMETER (gravity, tilt, real-life dodge/movement G-force)
 * - TYPE_MAGNETIC_FIELD (compass azimuth for anchoring virtual 3D AR healing points in real space)
 * - TYPE_GYROSCOPE (fluid handheld weapon inertia & sway)
 * Throttled to ~30Hz with deadband suppression to keep Compose rendering silky smooth.
 */
@Composable
fun rememberMotionTelemetry(): State<MotionTelemetry> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(MotionTelemetry()) }

    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gyro = manager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val accel = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = manager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (manager == null || (gyro == null && accel == null)) {
            return@DisposableEffect onDispose { }
        }

        val lastAccel = FloatArray(3)
        val lastMag = FloatArray(3)
        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var hasAccel = false
        var hasMag = false

        var smoothSwayX = 0f
        var smoothSwayY = 0f
        var smoothAzimuth = 0f
        var smoothPitch = 0f
        var smoothRoll = 0f
        var currentG = 1f
        var lastEmitMs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_GYROSCOPE -> {
                        val tx = (-event.values[1] * 14f).coerceIn(-24f, 24f)
                        val ty = (event.values[0] * 12f).coerceIn(-20f, 20f)
                        smoothSwayX += (tx - smoothSwayX) * 0.22f
                        smoothSwayY += (ty - smoothSwayY) * 0.22f
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, lastAccel, 0, 3)
                        hasAccel = true
                        val gx = event.values[0] / SensorManager.GRAVITY_EARTH
                        val gy = event.values[1] / SensorManager.GRAVITY_EARTH
                        val gz = event.values[2] / SensorManager.GRAVITY_EARTH
                        currentG = sqrt(gx * gx + gy * gy + gz * gz)
                        if (gyro == null) {
                            smoothSwayX += ((-gx * 10f).coerceIn(-18f, 18f) - smoothSwayX) * 0.16f
                            smoothSwayY += ((gy * 6f).coerceIn(-14f, 14f) - smoothSwayY) * 0.16f
                        }
                        if (!hasMag) {
                            val pitchRaw = Math.toDegrees(kotlin.math.atan2(gy.toDouble(), gz.toDouble())).toFloat()
                            smoothPitch += (pitchRaw.coerceIn(-65f, 65f) - smoothPitch) * 0.15f
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, lastMag, 0, 3)
                        hasMag = true
                    }
                }

                if (hasAccel && hasMag && SensorManager.getRotationMatrix(rotMatrix, null, lastAccel, lastMag)) {
                    SensorManager.getOrientation(rotMatrix, orientation)
                    val azDeg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                    var diff = azDeg - smoothAzimuth
                    if (diff > 180f) diff -= 360f
                    if (diff < -180f) diff += 360f
                    smoothAzimuth = (smoothAzimuth + diff * 0.18f + 360f) % 360f
                    val pitchDeg = Math.toDegrees(orientation[1].toDouble()).toFloat()
                    val rollDeg = Math.toDegrees(orientation[2].toDouble()).toFloat()
                    smoothPitch += (pitchDeg - smoothPitch) * 0.18f
                    smoothRoll += (rollDeg - smoothRoll) * 0.18f
                }

                // Throttle UI state emissions to ~30Hz (33ms) and ignore micro jitter
                val now = SystemClock.elapsedRealtime()
                if (now - lastEmitMs < 33L) return
                val prev = state.value
                val dodge = currentG > 1.28f || currentG < 0.78f
                val changed = abs(smoothSwayX - prev.sway.x) > 0.25f ||
                    abs(smoothSwayY - prev.sway.y) > 0.25f ||
                    abs(smoothAzimuth - prev.azimuthDeg) > 0.45f ||
                    abs(smoothPitch - prev.pitchDeg) > 0.45f ||
                    abs(currentG - prev.accelG) > 0.04f ||
                    dodge != prev.isMovingDodge
                if (!changed) return

                lastEmitMs = now
                state.value = MotionTelemetry(
                    sway = Offset(smoothSwayX, smoothSwayY),
                    azimuthDeg = smoothAzimuth,
                    pitchDeg = smoothPitch,
                    rollDeg = smoothRoll,
                    accelG = currentG,
                    isMovingDodge = dodge
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        gyro?.let { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        accel?.let { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        mag?.let { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }

        onDispose { manager.unregisterListener(listener) }
    }

    return state
}
