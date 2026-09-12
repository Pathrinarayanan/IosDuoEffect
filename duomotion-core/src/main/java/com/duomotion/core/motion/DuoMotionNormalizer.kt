package com.duomotion.core.motion

import com.duomotion.core.config.DuoSensorConfig
import com.duomotion.core.math.DuoMath
import kotlin.math.asin
import kotlin.math.sin

/**
 * Turns the device's tilt into a device-independent viewer offset.
 *
 * Kept free of any Android dependency so the whole mapping — orientation handling,
 * saturation, dead band — can be exercised on the JVM.
 */
public class DuoMotionNormalizer(
    public var config: DuoSensorConfig = DuoSensorConfig(),
) {

    private val result = MutableViewerOffset()

    /**
     * How many quarter turns to apply for a given display rotation, after the configured
     * orientation mode has had its say. One source of truth, so the pipeline and the
     * normalizer can never disagree about which way is up.
     */
    public fun effectiveQuarterTurns(displayQuarterTurns: Int): Int =
        when (config.orientationMode) {
            DuoOrientationMode.FollowDisplay -> displayQuarterTurns
            DuoOrientationMode.LockPortrait -> 0
            DuoOrientationMode.LockLandscape -> 1
            DuoOrientationMode.Raw -> 0
        }

    /**
     * @param normalX horizontal component of the rotated screen normal, i.e. `sin(tilt)`.
     * @param normalY vertical component of the rotated screen normal.
     * @param displayQuarterTurns current display rotation as 0..3, from `Display.getRotation()`.
     * @return the shared offset instance, overwritten on every call.
     */
    public fun normalize(
        normalX: Float,
        normalY: Float,
        displayQuarterTurns: Int,
    ): DuoViewerOffset {
        // Remap to the user's frame first. The horizontal and vertical tilt ranges differ,
        // so which physical axis counts as "horizontal" has to be settled before scaling.
        val turns = effectiveQuarterTurns(displayQuarterTurns)
        val viewX = DuoMath.rotateQuarterTurn(normalX, normalY, turns, wantX = true)
        val viewY = DuoMath.rotateQuarterTurn(normalX, normalY, turns, wantX = false)
        return finish(
            shapeAngle(asin(DuoMath.clampUnit(viewX)), config.maxTiltXDegrees),
            shapeAngle(asin(DuoMath.clampUnit(viewY)), config.maxTiltYDegrees),
        )
    }

    /**
     * Same mapping, for callers that have already remapped the axes and hold signed tilt
     * angles in radians rather than normal components.
     */
    public fun normalizeAngles(angleXRadians: Float, angleYRadians: Float): DuoViewerOffset =
        finish(
            shapeAngle(angleXRadians, config.maxTiltXDegrees),
            shapeAngle(angleYRadians, config.maxTiltYDegrees),
        )

    private fun finish(shapedX: Float, shapedY: Float): DuoViewerOffset {
        var x = DuoMath.deadband(shapedX, config.deadband)
        var y = DuoMath.deadband(shapedY, config.deadband)
        if (config.invertX) x = -x
        if (config.invertY) y = -y
        result.set(DuoMath.clampUnit(x), DuoMath.clampUnit(y))
        return result
    }

    /** Maps a signed tilt angle onto `-1..1` according to the configured response. */
    public fun shapeAngle(angleRadians: Float, maxTiltDegrees: Float): Float {
        val maxDegrees = maxTiltDegrees.coerceAtLeast(MIN_TILT_DEGREES)
        val fraction = angleRadians / (maxDegrees * DuoMath.DEG_TO_RAD)
        return when (val response = config.tiltResponse) {
            DuoTiltResponse.Linear -> {
                val limit = sin(maxDegrees * DuoMath.DEG_TO_RAD)
                DuoMath.clampUnit(sin(angleRadians) / limit)
            }

            DuoTiltResponse.Angular -> DuoMath.clampUnit(fraction)

            is DuoTiltResponse.SoftKnee -> DuoMath.softKnee(fraction, response.knee)

            is DuoTiltResponse.Custom -> response.transform(fraction)
        }
    }

    private companion object {
        const val MIN_TILT_DEGREES = 0.5f
    }
}
