package com.duomotion.core.motion

import com.duomotion.core.config.DuoConfig
import com.duomotion.core.filter.DuoAxisSmoother
import com.duomotion.core.math.DuoMath
import com.duomotion.core.math.Quaternion
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.sqrt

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

    public val offset: DuoViewerOffset get() = output

    public var tiltDegreesX: Float = 0f
        private set

    public var tiltDegreesY: Float = 0f
        private set

    public var rawX: Float = 0f
        private set

    public var rawY: Float = 0f
        private set

    public var angularSpeed: Float = 0f
        private set

    public val hasSignal: Boolean get() = hasAttitude

    init {
        applySmoothingConfig()
    }

    public fun submitAttitude(w: Float, x: Float, y: Float, z: Float) {
        synchronized(incomingLock) {
            incoming.set(w, x, y, z).normalize()
            hasIncoming = true
        }
    }

    public fun submitRotationVector(values: FloatArray, size: Int = values.size) {
        synchronized(incomingLock) {
            incoming.setFromRotationVector(values, size)
            hasIncoming = true
        }
    }

    public fun submitAngularRate(x: Float, y: Float, z: Float) {
        synchronized(incomingLock) {
            rateX = x
            rateY = y
            rateZ = z
        }
    }

    public fun advance(dtSeconds: Float, displayQuarterTurns: Int): Boolean {
        val hadNewSample = drainIncoming(dtSeconds)
        if (!hasAttitude) {
            output.set(0f, 0f)
            return false
        }

        updateReference(dtSeconds)

        relative.setRelative(reference, working)

        val turns = normalizer.effectiveQuarterTurns(displayQuarterTurns)
        val normalX = relative.screenNormalX()
        val normalY = relative.screenNormalY()
        val normalZ = relative.screenNormalZ()
        val viewX = DuoMath.rotateQuarterTurn(normalX, normalY, turns, wantX = true)
        val viewY = DuoMath.rotateQuarterTurn(normalX, normalY, turns, wantX = false)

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

    public val hasPendingMotion: Boolean
        get() = synchronized(incomingLock) { hasIncoming }

    public fun recenter() {
        if (!hasAttitude) return
        reference.setFrom(working)
        saturatedSeconds = 0f
        recentering = false
    }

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
                if (isStill()) driftReference(dtSeconds, mode.timeConstantSeconds)
            }

            is DuoReferenceMode.AutoRecenter -> {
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

    private fun isStill(): Boolean {
        val threshold = config.sensor.stillnessThresholdRadPerSecond
        return threshold <= 0f || angularSpeed == 0f || angularSpeed < threshold
    }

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
        
        const val SATURATION_THRESHOLD = 0.97f

        const val RECENTER_RELEASE = 0.05f
    }
}
