package com.duomotion.core.effect

import com.duomotion.core.motion.DuoViewerOffset

/**
 * Which tilt axis an effect reads.
 *
 * [Horizontal] follows left/right tilt, [Vertical] follows forward/back tilt, and
 * [Radial] follows the total distance from neutral regardless of direction — useful for
 * things like a glow that should respond to any movement.
 */
public enum class DuoAxis { Horizontal, Vertical, Radial }

/**
 * Maps a viewer offset onto transform values.
 *
 * This is the Android counterpart of `UIMotionEffect`: given how far the viewer has
 * apparently moved, produce the property changes that sell the illusion. Implement it
 * directly for effects the built-ins do not cover.
 *
 * Implementations run once per layer per frame, so they must not allocate.
 */
public fun interface DuoMotionEffect {
    /** Accumulates this effect's contribution for [offset] into [out]. */
    public fun applyTo(offset: DuoViewerOffset, out: DuoTransform)
}

/**
 * Interpolates one property linearly between [minimumRelativeValue] at offset `-1` and
 * [maximumRelativeValue] at offset `+1`.
 *
 * A direct port of `UIInterpolatingMotionEffect`, including its convention that offset `0`
 * lands exactly halfway between the two bounds.
 */
public class DuoInterpolatingEffect(
    public val property: DuoProperty,
    public val axis: DuoAxis,
    public val minimumRelativeValue: Float,
    public val maximumRelativeValue: Float,
    /**
     * Optional shaping applied to the `-1..1` offset before interpolation, for effects that
     * should ramp non-linearly. Must be pure and allocation-free.
     */
    public val curve: ((Float) -> Float)? = null,
) : DuoMotionEffect {

    override fun applyTo(offset: DuoViewerOffset, out: DuoTransform) {
        val raw = when (axis) {
            DuoAxis.Horizontal -> offset.x
            DuoAxis.Vertical -> offset.y
            DuoAxis.Radial -> offset.magnitude
        }
        val shaped = curve?.invoke(raw) ?: raw
        val t = (shaped + 1f) * 0.5f
        val value = minimumRelativeValue + (maximumRelativeValue - minimumRelativeValue) * t
        out.apply(property, value)
    }
}

/**
 * Applies several effects in order, equivalent to `UIMotionEffectGroup`.
 *
 * Order matters only for [DuoCombine.Absolute] properties, where the last write wins.
 */
public class DuoEffectGroup(
    public val effects: List<DuoMotionEffect>,
) : DuoMotionEffect {

    public constructor(vararg effects: DuoMotionEffect) : this(effects.toList())

    override fun applyTo(offset: DuoViewerOffset, out: DuoTransform) {
        // Indexed loop: a for-each over a List allocates an iterator on every frame.
        for (i in effects.indices) {
            effects[i].applyTo(offset, out)
        }
    }
}

/** Scales another effect's contribution, used to apply per-layer depth strength. */
public class DuoScaledEffect(
    public val delegate: DuoMotionEffect,
    public var scale: Float,
) : DuoMotionEffect {

    private val scratch = DuoTransform()

    override fun applyTo(offset: DuoViewerOffset, out: DuoTransform) {
        scratch.reset()
        delegate.applyTo(offset, scratch)
        for (property in ALL_PROPERTIES) {
            val value = scratch[property]
            when (property.combine) {
                DuoCombine.Additive -> out.apply(property, value * scale)
                // Scaling a factor means easing it back toward the identity, not toward zero.
                DuoCombine.Multiplicative -> out.apply(property, 1f + (value - 1f) * scale)
                DuoCombine.Absolute -> out.apply(property, value)
            }
        }
    }

    private companion object {
        val ALL_PROPERTIES: Array<DuoProperty> = DuoProperty.entries.toTypedArray()
    }
}
