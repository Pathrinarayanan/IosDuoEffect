package com.duomotion.core.motion

import com.duomotion.core.config.DuoSensorConfig
import com.duomotion.core.math.DuoMath
import kotlin.math.asin
import kotlin.math.sin

public class DuoMotionNormalizer(
    public var config: DuoSensorConfig = DuoSensorConfig(),
) {

    private val result = MutableViewerOffset()

    public fun effectiveQuarterTurns(displayQuarterTurns: Int): Int =
        when (config.orientationMode) {
            DuoOrientationMode.FollowDisplay -> displayQuarterTurns
            DuoOrientationMode.LockPortrait -> 0
            DuoOrientationMode.LockLandscape -> 1
            DuoOrientationMode.Raw -> 0
        }

    public fun normalize(
        normalX: Float,
        normalY: Float,
        displayQuarterTurns: Int,
    ): DuoViewerOffset {
        val turns = effectiveQuarterTurns(displayQuarterTurns)
        val viewX = DuoMath.rotateQuarterTurn(normalX, normalY, turns, wantX = true)
        val viewY = DuoMath.rotateQuarterTurn(normalX, normalY, turns, wantX = false)
        return finish(
            shapeAngle(asin(DuoMath.clampUnit(viewX)), config.maxTiltXDegrees),
            shapeAngle(asin(DuoMath.clampUnit(viewY)), config.maxTiltYDegrees),
        )
    }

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
