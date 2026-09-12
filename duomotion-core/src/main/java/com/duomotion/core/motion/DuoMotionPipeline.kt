package com.duomotion.core.motion

import com.duomotion.core.config.DuoConfig
import com.duomotion.core.filter.DuoAxisSmoother
import com.duomotion.core.math.DuoMath
import com.duomotion.core.math.Quaternion
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * The whole motion stage: attitude in, smoothed tilt out.
 *
 * Deliberately split across two threads. Sensor callbacks land on a background thread and
 * do nothing but hand over the latest sample; all the filtering happens in [advance],
 * which the UI calls once per frame with the real frame delta. Sensors deliver at their
 * own irregular rate and displays refresh at theirs, and feeding one straight into the
 * other is what makes naive implementations look like they are stuttering.
 *
 * Smoothing is applied to the tilt **angles**, and the normalized [offset] is derived from
 * the smoothed angles rather than filtered separately — so every effect reading from this
 * pipeline, whether it wants degrees or a `-1..1` offset, is looking at the same motion.
 *
 * Contains no Android types, so every behaviour here is testable on the JVM.
 */
public class DuoMotionPipeline(config: DuoConfig = DuoConfig.Default) {

    public var config: DuoConfig = config
        set(value) {
            field = value
            normalizer.config = value.sensor
            applySmoothingConfig()
        }

    private val normalizer = DuoMotionNormalizer(config.sensor)
    private val smootherX = DuoAxisSmoother()
    private val smootherY = DuoAxisSmoother()

    // Handed across the sensor/UI thread boundary. The critical section copies a handful
    // of floats, which is cheaper and far easier to reason about than a lock-free swap.
    private val incomingLock = Any()
    private val incoming = Quaternion()
    private var hasIncoming = false
    private var rateX = 0f
    private var rateY = 0f
    private var rateZ = 0f

    private val working = Quaternion()
    private val previousRaw = Quaternion()
    private val reference = Quaternion()
    private val relative = Quaternion()
    private val scratch = Quaternion()

    private var hasAttitude = false
    private var recalibrationBlendRemaining = 0f
    private var saturatedSeconds = 0f
    private var recentering = false
    private var idleFrames = 0

    private val output = MutableViewerOffset()

    /** The current smoothed viewer offset, in `-1..1`. Overwritten in place each frame. */
    public val offset: DuoViewerOffset get() = output

    /** Smoothed left/right tilt in degrees, signed. Positive tips the right edge away. */
    public var tiltDegreesX: Float = 0f
        private set

    /** Smoothed forward/back tilt in degrees, signed. */
    public var tiltDegreesY: Float = 0f
        private set

    /** Raw horizontal tilt before smoothing, in `-1..1`. Exposed for diagnostics. */
    public var rawX: Float = 0f
        private set

    /** Raw vertical tilt before smoothing, in `-1..1`. Exposed for diagnostics. */
    public var rawY: Float = 0f
        private set

    /** Magnitude of the latest angular rate, rad/s. Zero without a gyroscope. */
    public var angularSpeed: Float = 0f
        private set

    /** True once at least one attitude sample has arrived. */
    public val hasSignal: Boolean get() = hasAttitude

    init {
        applySmoothingConfig()
    }

    /**
     * Publishes a new device attitude. Safe to call from a sensor thread; never blocks for
     * more than a four-float copy and never allocates.
     */
    public fun submitAttitude(w: Float, x: Float, y: Float, z: Float) {
        synchronized(incomingLock) {
            incoming.set(w, x, y, z).normalize()
            hasIncoming = true
        }
    }

    /** Publishes a new device attitude from a rotation-vector sensor payload. */
    public fun submitRotationVector(values: FloatArray, size: Int = values.size) {
        synchronized(incomingLock) {
            incoming.setFromRotationVector(values, size)
            hasIncoming = true
        }
    }

    /** Publishes angular velocity in device axes, rad/s. Optional; drives prediction. */
    public fun submitAngularRate(x: Float, y: Float, z: Float) {
        synchronized(incomingLock) {
            rateX = x
            rateY = y
            rateZ = z
        }
    }

    /**
     * Advances the filters by [dtSeconds] and recomputes the outputs.
     *
     * @param displayQuarterTurns display rotation as 0..3, read fresh each frame so an
     *   orientation change is picked up without anything having to be re-created.
     * @return whether motion is still in progress. When this returns false and
     *   `pauseWhenStill` is on, the caller can stop requesting frames until
     *   [hasPendingMotion] goes true again.
     */
    public fun advance(dtSeconds: Float, displayQuarterTurns: Int): Boolean {
        val hadNewSample = drainIncoming(dtSeconds)
        if (!hasAttitude) {
            output.set(0f, 0f)
            return false
        }

        updateReference(dtSeconds)

        relative.setRelative(reference, working)

        // Remap into the user's frame before measuring, so "horizontal" means horizontal
        // from where they are sitting, whichever way the display is rotated.
        val turns = normalizer.effectiveQuarterTurns(displayQuarterTurns)
        val normalX = relative.screenNormalX()
        val normalY = relative.screenNormalY()
        val normalZ = relative.screenNormalZ()
        val viewX = DuoMath.rotateQuarterTurn(normalX, normalY, turns, wantX = true)
        val viewY = DuoMath.rotateQuarterTurn(normalX, normalY, turns, wantX = false)

        // atan2 against the normal's own z keeps this correct past 90 degrees, where a
        // plain arcsine would fold back on itself.
        var angleX = atan2(viewX, normalZ)
        var angleY = atan2(viewY, normalZ)

        val prediction = config.sensor.predictionSeconds
        if (prediction > 0f) {
            val rawRateX: Float
            val rawRateY: Float
            synchronized(incomingLock) {
                rawRateX = rateX
                rawRateY = rateY
            }
            // Rotating about the device's Y axis tips the normal toward +X, and about X
            // toward -Y; remap the rate the same way the normal was remapped.
            val viewRateX = DuoMath.rotateQuarterTurn(rawRateX, rawRateY, turns, wantX = true)
            val viewRateY = DuoMath.rotateQuarterTurn(rawRateX, rawRateY, turns, wantX = false)
            angleX += viewRateY * prediction
            angleY -= viewRateX * prediction
        }

        val smoothedAngleX = smootherX.update(angleX, dtSeconds)
        val smoothedAngleY = smootherY.update(angleY, dtSeconds)

        tiltDegreesX = smoothedAngleX * DuoMath.RAD_TO_DEG
        tiltDegreesY = smoothedAngleY * DuoMath.RAD_TO_DEG

        rawX = normalizer.shapeAngle(angleX, config.sensor.maxTiltXDegrees)
        rawY = normalizer.shapeAngle(angleY, config.sensor.maxTiltYDegrees)

        val previousX = output.x
        val previousY = output.y
        val normalized = normalizer.normalizeAngles(smoothedAngleX, smoothedAngleY)
        val x = normalized.x
        val y = normalized.y
        output.set(x, y)

        trackSaturation(dtSeconds)

        val smoothing = config.smoothing
        if (!smoothing.pauseWhenStill) return true

        val settled = abs(x - previousX) < smoothing.idleOffsetEpsilon &&
            abs(y - previousY) < smoothing.idleOffsetEpsilon &&
            abs(smootherX.velocity) < smoothing.idleVelocityEpsilon &&
            abs(smootherY.velocity) < smoothing.idleVelocityEpsilon
        idleFrames = if (settled && !hadNewSample) idleFrames + 1 else 0
        return idleFrames < smoothing.idleFramesBeforePause
    }

    /** True when a sample is waiting, so a paused frame loop knows to start up again. */
    public val hasPendingMotion: Boolean
        get() = synchronized(incomingLock) { hasIncoming }

    /** Makes however the device is being held right now the new neutral. */
    public fun recenter() {
        if (!hasAttitude) return
        reference.setFrom(working)
        saturatedSeconds = 0f
        recentering = false
    }

    /** Clears all filter state and drops the reference attitude. */
    public fun reset() {
        synchronized(incomingLock) { hasIncoming = false }
        hasAttitude = false
        recalibrationBlendRemaining = 0f
        saturatedSeconds = 0f
        recentering = false
        idleFrames = 0
        rawX = 0f
        rawY = 0f
        tiltDegreesX = 0f
        tiltDegreesY = 0f
        smootherX.reset(0f)
        smootherY.reset(0f)
        output.set(0f, 0f)
        reference.setIdentity()
        working.setIdentity()
    }

    /** Pulls the latest sensor sample into [working], absorbing any recalibration jump. */
    private fun drainIncoming(dtSeconds: Float): Boolean {
        var received = false
        synchronized(incomingLock) {
            angularSpeed = sqrt(rateX * rateX + rateY * rateY + rateZ * rateZ)
            if (hasIncoming) {
                scratch.setFrom(incoming)
                hasIncoming = false
                received = true
            }
        }
        if (!received) return false

        if (!hasAttitude) {
            working.setFrom(scratch)
            previousRaw.setFrom(scratch)
            reference.setFrom(scratch)
            hasAttitude = true
            smootherX.reset(0f)
            smootherY.reset(0f)
            return true
        }

        // A jump this large in a single frame is not something a wrist can do; it is the
        // fusion algorithm recalibrating. Easing through it hides what would otherwise be
        // a very visible lurch.
        val jump = previousRaw.angleTo(scratch)
        if (jump > config.sensor.recalibrationAngleDegrees * DuoMath.DEG_TO_RAD) {
            recalibrationBlendRemaining = config.sensor.recalibrationBlendSeconds
        }
        previousRaw.setFrom(scratch)

        if (recalibrationBlendRemaining > 0f && dtSeconds > 0f) {
            val t = DuoMath.clamp(dtSeconds / recalibrationBlendRemaining, 0f, 1f)
            working.setSlerp(working, scratch, t)
            recalibrationBlendRemaining -= dtSeconds
        } else {
            working.setFrom(scratch)
            recalibrationBlendRemaining = 0f
        }
        return true
    }

    private fun updateReference(dtSeconds: Float) {
        if (dtSeconds <= 0f) return
        when (val mode = config.sensor.referenceMode) {
            DuoReferenceMode.Fixed, DuoReferenceMode.Manual -> Unit

            is DuoReferenceMode.Adaptive -> {
                // Only wash out drift while the device is nearly still. Without the gate a
                // slow deliberate tilt is absorbed as if it were drift, and the effect
                // quietly fades out in the middle of the gesture.
                if (isStill()) driftReference(dtSeconds, mode.timeConstantSeconds)
            }

            is DuoReferenceMode.AutoRecenter -> {
                // Latched on purpose. Drifting only while the offset is still pinned would
                // stop the moment it dropped below the threshold, parking the UI right at
                // the edge of its travel instead of returning it to neutral.
                if (!recentering && saturatedSeconds >= mode.holdSeconds) recentering = true
                if (recentering) {
                    driftReference(dtSeconds, mode.timeConstantSeconds)
                    if (abs(rawX) < RECENTER_RELEASE && abs(rawY) < RECENTER_RELEASE) {
                        recentering = false
                        saturatedSeconds = 0f
                    }
                }
            }
        }
    }

    /** Whether the device is moving slowly enough for neutral to be allowed to drift. */
    private fun isStill(): Boolean {
        val threshold = config.sensor.stillnessThresholdRadPerSecond
        // With no gyroscope there is no stillness signal, so fall back to always drifting.
        return threshold <= 0f || angularSpeed == 0f || angularSpeed < threshold
    }

    /** Eases neutral toward the current attitude with an exponential time constant. */
    private fun driftReference(dtSeconds: Float, timeConstantSeconds: Float) {
        if (timeConstantSeconds <= 0f) {
            reference.setFrom(working)
            return
        }
        val t = 1f - exp(-dtSeconds / timeConstantSeconds)
        reference.setSlerp(reference, working, t)
    }

    private fun trackSaturation(dtSeconds: Float) {
        val pinned = abs(rawX) >= SATURATION_THRESHOLD || abs(rawY) >= SATURATION_THRESHOLD
        saturatedSeconds = if (pinned) saturatedSeconds + dtSeconds else 0f
    }

    private fun applySmoothingConfig() {
        val smoothing = config.smoothing
        for (smoother in arrayOf(smootherX, smootherY)) {
            smoother.oneEuroEnabled = smoothing.oneEuroEnabled
            smoother.springEnabled = smoothing.springEnabled
            smoother.oneEuro.minCutoffHz = smoothing.minCutoffHz
            smoother.oneEuro.beta = smoothing.beta
            smoother.oneEuro.derivativeCutoffHz = smoothing.derivativeCutoffHz
            smoother.spring.response = smoothing.response
            smoother.spring.dampingRatio = smoothing.dampingRatio
            smoother.spring.maxStepSeconds = smoothing.maxStepSeconds
        }
    }

    private companion object {
        /** How close to the limit counts as pinned, for auto-recenter. */
        const val SATURATION_THRESHOLD = 0.97f

        /** How close to neutral auto-recentering must get before it lets go again. */
        const val RECENTER_RELEASE = 0.05f
    }
}
