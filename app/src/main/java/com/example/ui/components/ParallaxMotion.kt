package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Provides a gentle, low-pass-filtered device tilt vector in `[-1f, 1f]` for subtle Start Page
 * parallax depth. Automatically disables itself when [enabled] is false (e.g. Reduce Motion),
 * pauses when the lifecycle leaves RESUMED, and gracefully stays at [Offset.Zero] on devices
 * or emulators without a rotation-vector sensor.
 *
 * Screen rotation is always queried via [DisplayManager] for axis remapping.
 */
@Composable
fun rememberTiltParallaxOffset(enabled: Boolean): State<Offset> {
    val state = remember { mutableStateOf(Offset.Zero) }
    if (!enabled) {
        state.value = Offset.Zero
        return state
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(context, lifecycleOwner, enabled) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        if (sensorManager == null || sensor == null) {
            state.value = Offset.Zero
            return@DisposableEffect onDispose {}
        }

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var baselinePitch = Float.NaN
        var baselineRoll = Float.NaN
        var smoothX = 0f
        var smoothY = 0f
        var registered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                    ?: Surface.ROTATION_0
                val (axisX, axisY) = when (rotation) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
                SensorManager.getOrientation(remappedMatrix, orientation)

                val pitch = orientation[1]
                val roll = orientation[2]
                if (baselinePitch.isNaN() || baselineRoll.isNaN()) {
                    baselinePitch = pitch
                    baselineRoll = roll
                }

                // Gently drift baseline so holding the phone at a new angle re-centers smoothly
                baselinePitch += (pitch - baselinePitch) * 0.015f
                baselineRoll += (roll - baselineRoll) * 0.015f

                val rawX = ((roll - baselineRoll) / 0.28f).coerceIn(-1f, 1f)
                val rawY = ((pitch - baselinePitch) / 0.28f).coerceIn(-1f, 1f)
                smoothX += (rawX - smoothX) * 0.14f
                smoothY += (rawY - smoothY) * 0.14f

                if (kotlin.math.abs(smoothX - state.value.x) > 0.012f ||
                    kotlin.math.abs(smoothY - state.value.y) > 0.012f
                ) {
                    state.value = Offset(smoothX, smoothY)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!registered) {
                baselinePitch = Float.NaN
                baselineRoll = Float.NaN
                registered = sensorManager.registerListener(
                    listener,
                    sensor,
                    SensorManager.SENSOR_DELAY_UI,
                )
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
            state.value = Offset.Zero
        }
    }

    return state
}
