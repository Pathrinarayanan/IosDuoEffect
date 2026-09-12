package com.duomotion.core.math

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign

/**
 * Small, allocation-free scalar helpers shared by the motion pipeline.
 *
 * Everything here is a pure function on primitives so it can be unit tested on the JVM
 * without an Android device.
 */
public object DuoMath {

    public const val DEG_TO_RAD: Float = (Math.PI / 180.0).toFloat()
    public const val RAD_TO_DEG: Float = (180.0 / Math.PI).toFloat()
    public const val TWO_PI: Float = (2.0 * Math.PI).toFloat()

    public fun clamp(value: Float, min: Float, max: Float): Float =
        if (value < min) min else if (value > max) max else value

    /** Clamps to the symmetric unit range used for viewer offsets. */
    public fun clampUnit(value: Float): Float = clamp(value, -1f, 1f)

    public fun lerp(start: Float, stop: Float, fraction: Float): Float =
        start + (stop - start) * fraction

    /** Hermite ease between [edge0] and [edge1]; returns 0..1. */
    public fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge0 == edge1) return if (x < edge0) 0f else 1f
        val t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * Soft saturation. Identity while `|u| <= knee`, then eases asymptotically toward ±1
     * without ever hard-clipping.
     *
     * This is what stops the effect from visibly "hitting a wall" at maximum tilt — the
     * curve is C1 continuous at the knee (slope is exactly 1 on both sides), so there is
     * no perceptible kink as the motion saturates.
     *
     * @param knee fraction of the range that stays perfectly linear, in `(0, 1]`.
     *             `1f` disables the knee and hard-clamps instead.
     */
    public fun softKnee(u: Float, knee: Float): Float {
        if (knee >= 1f) return clampUnit(u)
        val k = clamp(knee, 0f, 1f)
        val a = abs(u)
        if (a <= k) return u
        val span = 1f - k
        val eased = k + span * (1f - exp(-(a - k) / span))
        return sign(u) * eased
    }

    /**
     * Removes noise around neutral without introducing a step: values inside [threshold]
     * collapse to zero and everything beyond is rescaled back over the full range, so the
     * output stays continuous.
     */
    public fun deadband(u: Float, threshold: Float): Float {
        if (threshold <= 0f) return u
        val t = clamp(threshold, 0f, 0.99f)
        val a = abs(u)
        if (a <= t) return 0f
        return sign(u) * ((a - t) / (1f - t))
    }

    /**
     * Rotates a 2D vector by a multiple of 90°, used to keep tilt axes consistent with the
     * user's view when the display rotates. Avoids trig entirely.
     *
     * @param quarterTurns 0, 1, 2 or 3 — matching `Surface.ROTATION_0/90/180/270`.
     * @return the rotated x if [wantX], otherwise the rotated y.
     */
    public fun rotateQuarterTurn(x: Float, y: Float, quarterTurns: Int, wantX: Boolean): Float =
        when (((quarterTurns % 4) + 4) % 4) {
            0 -> if (wantX) x else y
            1 -> if (wantX) -y else x
            2 -> if (wantX) -x else -y
            else -> if (wantX) y else -x
        }
}
