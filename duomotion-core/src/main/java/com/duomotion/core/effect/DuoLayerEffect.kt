package com.duomotion.core.effect

import com.duomotion.core.config.DuoConfig
import com.duomotion.core.config.DuoShineStyle
import com.duomotion.core.motion.DuoViewerOffset

/**
 * Turns a viewer offset into the concrete transform for one layer.
 *
 * The built-in channels are computed directly rather than assembled from
 * [DuoInterpolatingEffect] objects. They are all simple linear maps, and evaluating them
 * inline keeps the per-frame cost to a handful of multiplications with no indirection and
 * no allocation — this runs for every layer on every frame.
 *
 * [customEffects] is the extension point: anything expressed as a [DuoMotionEffect],
 * including the UIKit-style interpolating effects, is applied on top of the built-ins.
 */
public class DuoLayerEffect(
    config: DuoConfig = DuoConfig.Default,
    density: Float = 1f,
) {

    public var config: DuoConfig = config
    public var density: Float = density

    /** Extra effects layered over the configured ones. Applied in order. */
    public var customEffects: List<DuoMotionEffect> = emptyList()

    /**
     * Computes the transform for a layer of the given depth strength.
     *
     * @param depthStrength multiplier from the depth model, where `1.0` is the reference
     *   depth. Scales the channels that should separate with depth; the channels that
     *   describe the viewing angle itself stay uniform across layers, because in a real
     *   scene every object is seen from the same direction.
     */
    public fun resolve(
        offset: DuoViewerOffset,
        depthStrength: Float,
        out: DuoTransform,
    ): DuoTransform {
        out.reset()
        if (!config.enabled) return out

        val transform = config.transform
        val intensity = config.intensity
        val x = offset.x
        val y = offset.y
        val magnitude = offset.magnitude

        if (transform.enableParallax) {
            val travel = transform.maxTranslationDp * density * intensity * depthStrength
            out.translationX = x * travel
            out.translationY = y * travel
        }

        if (transform.enableRotation) {
            // A negative maxRotationDegrees flips the direction, for surfaces that should
            // lean away from the viewer rather than toward them.
            val degrees = transform.maxRotationDegrees * intensity
            out.rotationY = x * degrees
            out.rotationX = -y * degrees
        }

        if (transform.enablePerspective) {
            out.cameraDistance = transform.cameraDistance
        }

        if (transform.enableScale) {
            val scale = 1f + magnitude * transform.maxScale * intensity
            out.scaleX = scale
            out.scaleY = scale
        }

        if (transform.enableAlpha) {
            out.alpha = 1f - magnitude * transform.maxAlphaDelta * intensity
        }

        if (transform.enableShadow) {
            // The shadow swings opposite the tilt, as it would under a fixed light.
            val shift = transform.maxShadowShiftDp * density * intensity * depthStrength
            out.shadowOffsetX = -x * shift
            out.shadowOffsetY = -y * shift
            out.shadowRadius = magnitude * shift * SHADOW_SPREAD
        }

        val shine = config.shine
        if (shine.style != DuoShineStyle.None) {
            out.shineOffsetX = x * shine.travel
            out.shineOffsetY = y * shine.travel
            out.shineAngle = shine.baseAngleDegrees +
                if (shine.angleTracksTilt) y * SHINE_ANGLE_SWING else 0f
            // Brightest when the surface is square to the viewer, as a real gloss is.
            out.shineIntensity = shine.intensity * intensity * (1f - magnitude * shine.edgeFalloff)
        }

        val extras = customEffects
        for (i in extras.indices) {
            extras[i].applyTo(offset, out)
        }
        return out
    }

    private companion object {
        /** How much the shadow softens as the surface tilts away. */
        const val SHADOW_SPREAD = 0.5f

        /** Degrees the specular band swings as the device pitches. */
        const val SHINE_ANGLE_SWING = 22f
    }
}
