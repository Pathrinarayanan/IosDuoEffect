package com.duomotion.core.math

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign

public object DuoMath {

    public const val DEG_TO_RAD: Float = (Math.PI / 180.0).toFloat()
    public const val RAD_TO_DEG: Float = (180.0 / Math.PI).toFloat()
    public const val TWO_PI: Float = (2.0 * Math.PI).toFloat()

    public fun clamp(value: Float, min: Float, max: Float): Float =
        if (value < min) min else if (value > max) max else value

    public fun clampUnit(value: Float): Float = clamp(value, -1f, 1f)

    public fun lerp(start: Float, stop: Float, fraction: Float): Float =
        start + (stop - start) * fraction

    public fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge0 == edge1) return if (x < edge0) 0f else 1f
        val t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f)
        return t * t * (3f - 2f * t)
    }

    public fun softKnee(u: Float, knee: Float): Float {
        if (knee >= 1f) return clampUnit(u)
        val k = clamp(knee, 0f, 1f)
        val a = abs(u)
        if (a <= k) return u
        val span = 1f - k
        val eased = k + span * (1f - exp(-(a - k) / span))
        return sign(u) * eased
    }

    public fun deadband(u: Float, threshold: Float): Float {
        if (threshold <= 0f) return u
        val t = clamp(threshold, 0f, 0.99f)
        val a = abs(u)
        if (a <= t) return 0f
        return sign(u) * ((a - t) / (1f - t))
    }

    public fun rotateQuarterTurn(x: Float, y: Float, quarterTurns: Int, wantX: Boolean): Float =
        when (((quarterTurns % 4) + 4) % 4) {
            0 -> if (wantX) x else y
            1 -> if (wantX) -y else x
            2 -> if (wantX) -x else -y
            else -> if (wantX) y else -x
        }
}
