package com.duomotion.core.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import com.duomotion.core.math.Quaternion
import com.duomotion.core.motion.DuoMotionSource
import kotlin.math.sqrt

/**
 * Reads device attitude from the platform sensors.
 *
 * Sensor callbacks are delivered onto a dedicated background thread rather than the main
 * looper, so nothing the effect does can add work to the frame the UI is trying to draw.
 *
 * Which sensor is used is resolved at construction and never assumed: [DuoMotionSource.Auto]
 * walks a preference list and settles on the best one the hardware actually reports, all
 * the way down to producing nothing at all.
 */
public class AndroidMotionProvider(
    context: Context,
    requested: DuoMotionSource = DuoMotionSource.Auto,
    private val samplingHz: Int = 100,
) : DuoMotionProvider {

    // Application context only: a provider outlives individual screens, and holding an
    // Activity here would leak it for as long as the effect is registered anywhere.
    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val resolved: ResolvedSensors = resolve(sensorManager, requested)

    override val source: DuoMotionSource get() = resolved.source
    override val isAvailable: Boolean get() = resolved.source != DuoMotionSource.None

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var listener: SensorEventListener? = null
    private var started = false

    private val attitude = Quaternion()

    // Scratch state for the fallback paths, preallocated so sensor callbacks never
    // allocate on what is effectively a 100Hz hot loop.
    private val gravity = FloatArray(3)
    private var hasGravity = false
    private var lastGyroTimestamp = 0L
    private val gyroDelta = Quaternion()
    private val accelAttitude = Quaternion()

    @Synchronized
    override fun start(sink: DuoAttitudeSink) {
        val manager = sensorManager ?: return
        if (started || !isAvailable) return
        started = true

        val backgroundThread = HandlerThread("DuoMotionSensor", Process.THREAD_PRIORITY_MORE_FAVORABLE)
        backgroundThread.start()
        val backgroundHandler = Handler(backgroundThread.looper)
        thread = backgroundThread
        handler = backgroundHandler

        val samplingPeriodUs = (1_000_000.0 / samplingHz.coerceIn(10, 400)).toInt()
        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
                    sink.onAngularRate(event.values[0], event.values[1], event.values[2])
                }
                if (consume(event)) {
                    sink.onAttitude(attitude.w, attitude.x, attitude.y, attitude.z)
                }
            }

            // Accuracy changes are handled downstream: the pipeline detects the resulting
            // discontinuity and eases through it, which covers recalibration from any cause.
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int): Unit = Unit
        }
        listener = sensorListener

        resolved.primary?.let {
            manager.registerListener(sensorListener, it, samplingPeriodUs, backgroundHandler)
        }
        resolved.secondary?.let {
            manager.registerListener(sensorListener, it, samplingPeriodUs, backgroundHandler)
        }
        // The gyroscope is registered alongside whatever fusion sensor was chosen, purely
        // so the pipeline can predict forward. It is optional: without it the effect simply
        // runs with the latency the sensor gives it.
        if (resolved.primary?.type != Sensor.TYPE_GYROSCOPE &&
            resolved.secondary?.type != Sensor.TYPE_GYROSCOPE
        ) {
            manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let {
                manager.registerListener(sensorListener, it, samplingPeriodUs, backgroundHandler)
            }
        }
    }

    @Synchronized
    override fun stop() {
        if (!started) return
        started = false
        listener?.let { sensorManager?.unregisterListener(it) }
        listener = null
        // quitSafely lets queued events drain rather than dropping them mid-delivery.
        thread?.quitSafely()
        thread = null
        handler = null
        hasGravity = false
        lastGyroTimestamp = 0L
    }

    /** Folds one sensor event into [attitude]. Returns whether attitude was updated. */
    private fun consume(event: SensorEvent): Boolean = when (event.sensor.type) {
        Sensor.TYPE_ROTATION_VECTOR,
        Sensor.TYPE_GAME_ROTATION_VECTOR,
        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR,
        -> {
            attitude.setFromRotationVector(event.values, event.values.size)
            true
        }

        Sensor.TYPE_ACCELEROMETER -> consumeAccelerometer(event)
        Sensor.TYPE_GYROSCOPE -> consumeGyroscope(event)
        else -> false
    }

    /**
     * Derives attitude from gravity alone.
     *
     * Only the direction of gravity is observable, so heading is arbitrary — which is fine
     * here, because the pipeline works relative to a reference attitude and a consistent
     * arbitrary heading cancels out.
     */
    private fun consumeAccelerometer(event: SensorEvent): Boolean {
        val alpha = if (hasGravity) GRAVITY_SMOOTHING else 1f
        gravity[0] += alpha * (event.values[0] - gravity[0])
        gravity[1] += alpha * (event.values[1] - gravity[1])
        gravity[2] += alpha * (event.values[2] - gravity[2])
        hasGravity = true

        val magnitude = sqrt(
            gravity[0] * gravity[0] + gravity[1] * gravity[1] + gravity[2] * gravity[2],
        )
        if (magnitude < 1e-3f) return false

        shortestArcToWorldUp(gravity[0] / magnitude, gravity[1] / magnitude, gravity[2] / magnitude, accelAttitude)

        return if (resolved.source == DuoMotionSource.AccelerometerGyroscope) {
            // Gravity is slow but drift-free, so it is used only to correct the gyroscope.
            attitude.setSlerp(attitude, accelAttitude, ACCELEROMETER_CORRECTION)
            false
        } else {
            attitude.setFrom(accelAttitude)
            true
        }
    }

    /** Integrates angular velocity, giving the fast response the accelerometer cannot. */
    private fun consumeGyroscope(event: SensorEvent): Boolean {
        val timestamp = event.timestamp
        if (lastGyroTimestamp == 0L) {
            lastGyroTimestamp = timestamp
            return false
        }
        val dt = (timestamp - lastGyroTimestamp) * NANOS_TO_SECONDS
        lastGyroTimestamp = timestamp
        if (dt <= 0f || dt > MAX_GYRO_STEP_SECONDS) return false

        val wx = event.values[0]
        val wy = event.values[1]
        val wz = event.values[2]
        val speed = sqrt(wx * wx + wy * wy + wz * wz)
        if (speed < GYRO_NOISE_FLOOR) return true

        gyroDelta.setFromAxisAngle(wx, wy, wz, speed * dt)
        attitude.setProduct(attitude, gyroDelta).normalize()
        return true
    }

    private companion object {
        const val NANOS_TO_SECONDS = 1e-9f
        const val MAX_GYRO_STEP_SECONDS = 0.1f
        const val GYRO_NOISE_FLOOR = 0.008f
        const val GRAVITY_SMOOTHING = 0.12f
        const val ACCELEROMETER_CORRECTION = 0.02f

        /**
         * Picks the best sensor combination the device can actually provide.
         *
         * The preference order puts the gyroscope-plus-accelerometer fusion first because
         * it is immune to magnetic interference; a magnetometer-based heading visibly
         * wanders near a laptop, a car mount, or a magnetic case.
         */
        fun resolve(manager: SensorManager?, requested: DuoMotionSource): ResolvedSensors {
            if (manager == null || requested == DuoMotionSource.None) {
                return ResolvedSensors(DuoMotionSource.None, null, null)
            }
            if (requested == DuoMotionSource.Touch) {
                return ResolvedSensors(DuoMotionSource.Touch, null, null)
            }

            val order = if (requested == DuoMotionSource.Auto) {
                listOf(
                    DuoMotionSource.GameRotationVector,
                    DuoMotionSource.RotationVector,
                    DuoMotionSource.GeomagneticRotationVector,
                    DuoMotionSource.AccelerometerGyroscope,
                    DuoMotionSource.Accelerometer,
                )
            } else {
                // An explicit request still falls back rather than failing outright.
                listOf(requested, DuoMotionSource.RotationVector, DuoMotionSource.Accelerometer)
            }

            for (candidate in order) {
                val resolved = tryResolve(manager, candidate)
                if (resolved != null) return resolved
            }
            return ResolvedSensors(DuoMotionSource.None, null, null)
        }

        fun tryResolve(manager: SensorManager, source: DuoMotionSource): ResolvedSensors? {
            return when (source) {
                DuoMotionSource.GameRotationVector ->
                    manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                        ?.let { ResolvedSensors(source, it, null) }

                DuoMotionSource.RotationVector ->
                    manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                        ?.let { ResolvedSensors(source, it, null) }

                DuoMotionSource.GeomagneticRotationVector ->
                    manager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
                        ?.let { ResolvedSensors(source, it, null) }

                DuoMotionSource.AccelerometerGyroscope -> {
                    val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                    val gyroscope = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
                    if (accelerometer != null && gyroscope != null) {
                        ResolvedSensors(source, gyroscope, accelerometer)
                    } else {
                        null
                    }
                }

                DuoMotionSource.Accelerometer ->
                    manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                        ?.let { ResolvedSensors(source, it, null) }

                else -> null
            }
        }

        /** Shortest rotation carrying the device-frame up vector onto world up. */
        fun shortestArcToWorldUp(ux: Float, uy: Float, uz: Float, out: Quaternion) {
            // Cross product with (0, 0, 1) reduces to (uy, -ux, 0).
            val dot = uz
            if (dot < -0.999999f) {
                // Pointing straight down: any perpendicular axis gives a valid half turn.
                out.set(0f, 1f, 0f, 0f)
                return
            }
            out.set(1f + dot, uy, -ux, 0f).normalize()
        }
    }
}

/** Which sensors back a given source, and whether the device actually has them. */
private class ResolvedSensors(
    val source: DuoMotionSource,
    val primary: Sensor?,
    val secondary: Sensor?,
)
