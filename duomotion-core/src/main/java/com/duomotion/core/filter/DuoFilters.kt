package com.duomotion.core.filter

import com.duomotion.core.math.DuoMath
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A single-axis smoother. Implementations are stateful and are stepped once per displayed
 * frame with the real frame delta, never on the sensor callback — that is what keeps the
 * motion frame-paced and free of the stutter you get from feeding irregular sensor
 * timestamps straight into the UI.
 */
public interface DuoSmoother {
    /** Advances the filter toward [target] by [dt] seconds and returns the new value. */
    public fun filter(target: Float, dt: Float): Float

    /** Jumps immediately to [value], discarding any velocity. */
    public fun reset(value: Float = 0f)

    /** Current output without advancing time. */
    public val value: Float

    /** Current rate of change, in units per second. */
    public val velocity: Float
}

/**
 * First-order exponential low-pass. Cheap, but it trades jitter against lag on a fixed
 * curve — [OneEuroFilter] is preferred for sensor input.
 */
public class LowPassFilter(
    /** Cutoff frequency in Hz. Lower is smoother and laggier. */
    public var cutoffHz: Float = 2f,
) : DuoSmoother {

    private var initialized = false
    private var current = 0f
    private var lastVelocity = 0f

    override val value: Float get() = current
    override val velocity: Float get() = lastVelocity

    override fun reset(value: Float) {
        current = value
        lastVelocity = 0f
        initialized = true
    }

    override fun filter(target: Float, dt: Float): Float {
        if (!initialized || dt <= 0f) {
            reset(target)
            return current
        }
        val alpha = alphaFor(cutoffHz, dt)
        val next = current + alpha * (target - current)
        lastVelocity = (next - current) / dt
        current = next
        return current
    }

    internal companion object {
        /** Standard exponential-smoothing coefficient for a given cutoff and timestep. */
        fun alphaFor(cutoffHz: Float, dt: Float): Float {
            if (cutoffHz <= 0f) return 0f
            val tau = 1f / (DuoMath.TWO_PI * cutoffHz)
            return 1f / (1f + tau / dt)
        }
    }
}

/**
 * The 1€ filter (Casiez, Roussel & Vogel, 2012).
 *
 * Its cutoff adapts to how fast the signal is moving: heavy smoothing while the device is
 * still (which is where sensor noise is visible as jitter) and light smoothing during a
 * deliberate tilt (where lag would be visible instead). A fixed low-pass cannot do both.
 */
public class OneEuroFilter(
    /** Cutoff in Hz at zero speed. Lower kills more resting jitter. */
    public var minCutoffHz: Float = 1.2f,
    /** How aggressively the cutoff opens up with speed. Higher is more responsive. */
    public var beta: Float = 0.6f,
    /** Cutoff in Hz applied to the derivative estimate itself. */
    public var derivativeCutoffHz: Float = 1f,
) : DuoSmoother {

    private var initialized = false
    private var current = 0f
    private var lastRaw = 0f
    private var smoothedDerivative = 0f

    override val value: Float get() = current
    override val velocity: Float get() = smoothedDerivative

    override fun reset(value: Float) {
        current = value
        lastRaw = value
        smoothedDerivative = 0f
        initialized = true
    }

    override fun filter(target: Float, dt: Float): Float {
        if (!initialized || dt <= 0f) {
            reset(target)
            return current
        }
        val rawDerivative = (target - lastRaw) / dt
        val dAlpha = LowPassFilter.alphaFor(derivativeCutoffHz, dt)
        smoothedDerivative += dAlpha * (rawDerivative - smoothedDerivative)

        val cutoff = minCutoffHz + beta * abs(smoothedDerivative)
        val alpha = LowPassFilter.alphaFor(cutoff, dt)
        current += alpha * (target - current)

        lastRaw = target
        return current
    }
}

/**
 * A damped harmonic oscillator integrated in **closed form**, so it stays exact and
 * unconditionally stable at any timestep — an explicit Euler spring blows up on a dropped
 * frame, which is precisely when you would notice.
 *
 * Parameterised the way SwiftUI does it: [response] is roughly the time to reach the
 * target and [dampingRatio] controls bounce, which is far easier to reason about than raw
 * stiffness and damping coefficients.
 */
public class SpringFilter(
    response: Float = DEFAULT_RESPONSE,
    dampingRatio: Float = DEFAULT_DAMPING_RATIO,
    /**
     * Longest step the spring will integrate, in seconds. Caps the catch-up after the UI
     * stalls so the layer eases in rather than snapping.
     */
    public var maxStepSeconds: Float = 0.064f,
) : DuoSmoother {

    /** Approximate time in seconds to settle at the target. */
    public var response: Float = response
        set(newValue) {
            field = newValue.coerceAtLeast(MIN_RESPONSE)
            omega = DuoMath.TWO_PI / field
        }

    /** `1` is critically damped (no overshoot); below `1` bounces, above `1` is sluggish. */
    public var dampingRatio: Float = dampingRatio
        set(newValue) {
            field = newValue.coerceAtLeast(0f)
        }

    private var omega: Float = DuoMath.TWO_PI / response.coerceAtLeast(MIN_RESPONSE)
    private var current = 0f
    private var currentVelocity = 0f

    override val value: Float get() = current
    override val velocity: Float get() = currentVelocity

    /** Undamped natural frequency in rad/s, derived from [response]. */
    public val naturalFrequency: Float get() = omega

    override fun reset(value: Float) {
        current = value
        currentVelocity = 0f
    }

    override fun filter(target: Float, dt: Float): Float {
        if (dt <= 0f) return current
        val step = if (dt > maxStepSeconds) maxStepSeconds else dt
        val w = omega
        val zeta = dampingRatio
        val d0 = current - target
        val v0 = currentVelocity

        when {
            zeta < 1f - CRITICAL_EPSILON -> {
                val wd = w * sqrt(1f - zeta * zeta)
                val decay = exp(-zeta * w * step)
                val a = d0
                val b = (v0 + zeta * w * d0) / wd
                val c = cos(wd * step)
                val s = sin(wd * step)
                val d = decay * (a * c + b * s)
                currentVelocity = decay * ((b * wd - zeta * w * a) * c - (a * wd + zeta * w * b) * s)
                current = target + d
            }

            zeta > 1f + CRITICAL_EPSILON -> {
                val s = w * sqrt(zeta * zeta - 1f)
                val r1 = -zeta * w + s
                val r2 = -zeta * w - s
                val c1 = (v0 - d0 * r2) / (r1 - r2)
                val c2 = d0 - c1
                val e1 = exp(r1 * step)
                val e2 = exp(r2 * step)
                current = target + c1 * e1 + c2 * e2
                currentVelocity = c1 * r1 * e1 + c2 * r2 * e2
            }

            else -> {
                // Critically damped: the fastest approach that never overshoots.
                val decay = exp(-w * step)
                val a = d0
                val b = v0 + w * d0
                val d = (a + b * step) * decay
                currentVelocity = (b - w * (a + b * step)) * decay
                current = target + d
            }
        }
        return current
    }

    public companion object {
        public const val DEFAULT_RESPONSE: Float = 0.28f
        public const val DEFAULT_DAMPING_RATIO: Float = 1f
        private const val MIN_RESPONSE = 0.01f
        private const val CRITICAL_EPSILON = 1e-4f
    }
}

/**
 * The smoothing chain applied to one axis: adaptive noise rejection, then a spring for the
 * settle. Either stage can be switched off independently.
 */
public class DuoAxisSmoother(
    public val oneEuro: OneEuroFilter = OneEuroFilter(),
    public val spring: SpringFilter = SpringFilter(),
) {
    public var oneEuroEnabled: Boolean = true
    public var springEnabled: Boolean = true

    /** Latest smoothed output. */
    public var value: Float = 0f
        private set

    /** Latest rate of change in units per second, taken from whichever stage is last. */
    public var velocity: Float = 0f
        private set

    public fun reset(value: Float = 0f) {
        oneEuro.reset(value)
        spring.reset(value)
        this.value = value
        velocity = 0f
    }

    public fun update(rawTarget: Float, dt: Float): Float {
        val denoised = if (oneEuroEnabled) oneEuro.filter(rawTarget, dt) else rawTarget
        value = if (springEnabled) spring.filter(denoised, dt) else denoised
        velocity = if (springEnabled) spring.velocity else oneEuro.velocity
        return value
    }
}
