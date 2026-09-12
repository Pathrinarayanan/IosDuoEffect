package com.duomotion.core.filter

import com.duomotion.core.math.DuoMath
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

public interface DuoSmoother {
    
    public fun filter(target: Float, dt: Float): Float

    public fun reset(value: Float = 0f)

    public val value: Float

    public val velocity: Float
}

public class LowPassFilter(
    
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
        
        fun alphaFor(cutoffHz: Float, dt: Float): Float {
            if (cutoffHz <= 0f) return 0f
            val tau = 1f / (DuoMath.TWO_PI * cutoffHz)
            return 1f / (1f + tau / dt)
        }
    }
}

public class OneEuroFilter(
    
    public var minCutoffHz: Float = 1.2f,
    
    public var beta: Float = 0.6f,
    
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

public class SpringFilter(
    response: Float = DEFAULT_RESPONSE,
    dampingRatio: Float = DEFAULT_DAMPING_RATIO,
    
    public var maxStepSeconds: Float = 0.064f,
) : DuoSmoother {

    public var response: Float = response
        set(newValue) {
            field = newValue.coerceAtLeast(MIN_RESPONSE)
            omega = DuoMath.TWO_PI / field
        }

    public var dampingRatio: Float = dampingRatio
        set(newValue) {
            field = newValue.coerceAtLeast(0f)
        }

    private var omega: Float = DuoMath.TWO_PI / response.coerceAtLeast(MIN_RESPONSE)
    private var current = 0f
    private var currentVelocity = 0f

    override val value: Float get() = current
    override val velocity: Float get() = currentVelocity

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

public class DuoAxisSmoother(
    public val oneEuro: OneEuroFilter = OneEuroFilter(),
    public val spring: SpringFilter = SpringFilter(),
) {
    public var oneEuroEnabled: Boolean = true
    public var springEnabled: Boolean = true

    public var value: Float = 0f
        private set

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
