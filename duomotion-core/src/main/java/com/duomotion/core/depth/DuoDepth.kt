package com.duomotion.core.depth

import com.duomotion.core.math.DuoMath
import kotlin.math.pow

/**
 * Maps a layer's depth onto a movement strength multiplier, where `1.0` is the strength of
 * a layer sitting at the reference depth.
 */
public sealed interface DuoDepthCurve {

    /** Strength for [depth], given the depth that should come out at `1.0`. */
    public fun strengthFor(depth: Float, referenceDepth: Float): Float

    /** Strength rises in direct proportion to depth. */
    public data object Linear : DuoDepthCurve {
        override fun strengthFor(depth: Float, referenceDepth: Float): Float =
            if (referenceDepth == 0f) depth else depth / referenceDepth
    }

    /** Strength rises as `depth^exponent`; above `1` the front layers pull away faster. */
    public data class Power(val exponent: Float = 1.3f) : DuoDepthCurve {
        override fun strengthFor(depth: Float, referenceDepth: Float): Float {
            if (referenceDepth <= 0f) return depth
            val ratio = depth / referenceDepth
            if (ratio <= 0f) return 0f
            return ratio.toDouble().pow(exponent.toDouble()).toFloat()
        }
    }

    /** Strength rises geometrically, giving a pronounced separation between layers. */
    public data class Exponential(val base: Float = 1.5f) : DuoDepthCurve {
        override fun strengthFor(depth: Float, referenceDepth: Float): Float {
            val normalized = base.toDouble().pow((depth - referenceDepth).toDouble()).toFloat()
            return normalized
        }
    }

    /**
     * Piecewise-linear strength through a set of hand-placed control points, extrapolating
     * linearly beyond the ends.
     *
     * The most direct way to dial in a look: place the points where they look right on a
     * real device rather than searching for a formula that happens to pass through them.
     */
    public class Table(
        private val depths: FloatArray,
        private val strengths: FloatArray,
    ) : DuoDepthCurve {

        init {
            require(depths.size == strengths.size && depths.size >= 2) {
                "A depth table needs at least two matching depth/strength pairs"
            }
        }

        override fun strengthFor(depth: Float, referenceDepth: Float): Float {
            if (depth <= depths.first()) return extrapolate(depth, 0, 1)
            if (depth >= depths.last()) return extrapolate(depth, depths.size - 2, depths.size - 1)
            for (i in 0 until depths.size - 1) {
                if (depth <= depths[i + 1]) {
                    val span = depths[i + 1] - depths[i]
                    val t = if (span == 0f) 0f else (depth - depths[i]) / span
                    return DuoMath.lerp(strengths[i], strengths[i + 1], t)
                }
            }
            return strengths.last()
        }

        private fun extrapolate(depth: Float, i: Int, j: Int): Float {
            val span = depths[j] - depths[i]
            if (span == 0f) return strengths[i]
            val t = (depth - depths[i]) / span
            return strengths[i] + (strengths[j] - strengths[i]) * t
        }

        public companion object {
            /** The tuned default: a background that barely drifts up to a foreground that leads. */
            public val Default: Table = Table(
                depths = floatArrayOf(0f, 1f, 3f, 6f),
                strengths = floatArrayOf(0.2f, 0.5f, 1f, 1.8f),
            )
        }
    }

    /** Arbitrary mapping. Must be pure and allocation-free. */
    public class Custom(public val transform: (depth: Float, referenceDepth: Float) -> Float) :
        DuoDepthCurve {
        override fun strengthFor(depth: Float, referenceDepth: Float): Float =
            transform(depth, referenceDepth)
    }
}

/** How per-layer movement strength is derived from depth. */
public sealed interface DuoDepthModel {

    /** Strength for [depth], normalized so [referenceDepth] yields `1.0`. */
    public fun strengthFor(depth: Float, referenceDepth: Float): Float

    /**
     * Strength comes straight from a [DuoDepthCurve].
     *
     * This is the UIKit-equivalent model: every layer moves the same way, just by
     * different amounts. Choose it when you want literal parity with iOS behaviour.
     */
    public data class Multiplier(
        val curve: DuoDepthCurve = DuoDepthCurve.Table.Default,
    ) : DuoDepthModel {
        override fun strengthFor(depth: Float, referenceDepth: Float): Float =
            curve.strengthFor(depth, referenceDepth)
    }

    /**
     * Strength comes from projecting each layer through a real pinhole camera.
     *
     * Layers are placed at `z = (depth - focalDepth) * zSpacingDp` and their apparent shift
     * is computed for a viewer at [viewerDistanceDp]. Because the projection is physically
     * correct, near layers separate from far ones the way real objects do, and layers
     * behind [focalDepth] counter-move instead of merely lagging — which is what reads as
     * genuine depth rather than as things sliding at different speeds.
     *
     * Defaults are chosen to land close to [DuoDepthCurve.Table.Default] so the two models
     * are interchangeable without re-tuning everything else.
     */
    public data class Camera(
        val zSpacingDp: Float = 40f,
        val viewerDistanceDp: Float = 900f,
        val focalDepth: Float = -1f,
    ) : DuoDepthModel {

        override fun strengthFor(depth: Float, referenceDepth: Float): Float {
            val reference = rawStrength(referenceDepth)
            if (reference == 0f) return 0f
            return rawStrength(depth) / reference
        }

        private fun rawStrength(depth: Float): Float {
            val z = (depth - focalDepth) * zSpacingDp
            // Keep the layer well clear of the camera; at z == viewerDistance the
            // projection diverges and the layer would fly off screen.
            val limit = viewerDistanceDp * 0.9f
            val clamped = DuoMath.clamp(z, -limit, limit)
            return clamped / (viewerDistanceDp - clamped)
        }
    }
}
