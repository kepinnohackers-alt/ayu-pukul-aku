package com.example.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.atan2

class HorizonLockController(context: Context) {
    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    /**
     * Emits smoothed device roll angle in degrees (-180f..180f) for real-time Horizon Lock.
     */
    fun observeRollDegrees(): Flow<Float> = callbackFlow {
        val manager = sensorManager
        if (manager == null) {
            trySend(0f)
            awaitClose {}
            return@callbackFlow
        }

        val rotationSensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        var smoothedRoll = 0f
        val alpha = 0.16f

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawRollDeg = when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.remapCoordinateSystem(
                            rotationMatrix,
                            SensorManager.AXIS_X,
                            SensorManager.AXIS_Z,
                            remappedMatrix
                        )
                        SensorManager.getOrientation(remappedMatrix, orientation)
                        Math.toDegrees(orientation[2].toDouble()).toFloat()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        val ax = event.values[0]
                        val ay = event.values[1]
                        Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
                    }
                    else -> 0f
                }

                // Unwrap angle smoothly across +-180 boundary
                var delta = rawRollDeg - smoothedRoll
                while (delta > 180f) delta -= 360f
                while (delta < -180f) delta += 360f
                smoothedRoll += alpha * delta
                trySend(smoothedRoll)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val activeSensor = rotationSensor ?: accelSensor
        if (activeSensor != null) {
            manager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            trySend(0f)
        }

        awaitClose {
            manager.unregisterListener(listener)
        }
    }

    companion object {
        fun displayRotationOffsetDegrees(displayRotation: Int): Float = when (displayRotation) {
            Surface.ROTATION_90 -> 90f
            Surface.ROTATION_180 -> 180f
            Surface.ROTATION_270 -> -90f
            else -> 0f
        }
    }
}
