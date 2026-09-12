package com.duomotion.core.motion

import com.duomotion.core.math.DuoMath
import kotlin.math.sqrt

/**
 * How far the viewer appears to have moved relative to the screen, normalized so that `-1`
 * and `+1` are the configured maximum tilt in each direction and `0` is neutral.
 *
 * The same abstraction UIKit hands to a `UIMotionEffect`: effects work in these
 * device-independent units and never see raw sensor values, so the identical effect
 * definition behaves the same on any handset.
 */
public interface DuoViewerOffset {

    /** Horizontal offset in `-1..1`. Negative is a leftward tilt. */
    public val x: Float

    /** Vertical offset in `-1..1`. Negative is a backward tilt. */
    public val y: Float

    /** Distance from neutral in `0..1`, for effects that ignore direction. */
    public val magnitude: Float
        get() = DuoMath.clamp(sqrt(x * x + y * y), 0f, 1f)

    public companion object {
        /** The neutral offset, with the device at its reference attitude. */
        public val Zero: DuoViewerOffset = ImmutableViewerOffset(0f, 0f)

        /** Creates a fixed offset. Useful for previews and tests. */
        public fun of(x: Float, y: Float): DuoViewerOffset = ImmutableViewerOffset(x, y)
    }
}

private class ImmutableViewerOffset(override val x: Float, override val y: Float) : DuoViewerOffset

/**
 * The pipeline's reusable offset instance.
 *
 * Internal because it is overwritten in place every frame; callers that need to keep a
 * value past the current frame should copy the two floats out.
 */
internal class MutableViewerOffset : DuoViewerOffset {
    override var x: Float = 0f
    override var y: Float = 0f

    fun set(x: Float, y: Float) {
        this.x = x
        this.y = y
    }
}
