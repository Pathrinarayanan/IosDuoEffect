package com.duomotion.core.effect

/**
 * How a property value combines with whatever is already in a [DuoTransform].
 *
 * Mirrors how the underlying graphics properties behave: offsets add up, scale and alpha
 * multiply, and a few are simply set.
 */
public enum class DuoCombine { Additive, Multiplicative, Absolute }

/**
 * Every transform channel DuoMotion can drive.
 *
 * The equivalent of the key paths accepted by `UIInterpolatingMotionEffect`, but restricted
 * to a fixed set so the whole pipeline stays allocation-free and reflection-free.
 */
public enum class DuoProperty(public val combine: DuoCombine) {
    TranslationX(DuoCombine.Additive),
    TranslationY(DuoCombine.Additive),
    TranslationZ(DuoCombine.Additive),

    /** Degrees. Tilts the layer about the horizontal axis. */
    RotationX(DuoCombine.Additive),

    /** Degrees. Tilts the layer about the vertical axis. */
    RotationY(DuoCombine.Additive),

    /** Degrees. Spins the layer in the plane of the screen. */
    RotationZ(DuoCombine.Additive),

    ScaleX(DuoCombine.Multiplicative),
    ScaleY(DuoCombine.Multiplicative),
    Alpha(DuoCombine.Multiplicative),

    /** Distance from the virtual camera; smaller means a stronger perspective. */
    CameraDistance(DuoCombine.Absolute),

    ShadowOffsetX(DuoCombine.Additive),
    ShadowOffsetY(DuoCombine.Additive),
    ShadowRadius(DuoCombine.Additive),

    /** Where the specular band sits, as a fraction of the layer size. */
    ShineOffsetX(DuoCombine.Additive),
    ShineOffsetY(DuoCombine.Additive),

    /** Degrees. Direction of the specular band. */
    ShineAngle(DuoCombine.Additive),
    ShineIntensity(DuoCombine.Additive),
}

/**
 * The output of the effect stage: a flat bag of resolved transform values.
 *
 * Deliberately mutable and reused frame to frame. At 120Hz with several layers on screen,
 * allocating a fresh result object every frame is exactly the kind of steady garbage that
 * produces visible collection pauses in an effect that is supposed to look effortless.
 */
public class DuoTransform {

    public var translationX: Float = 0f
    public var translationY: Float = 0f
    public var translationZ: Float = 0f
    public var rotationX: Float = 0f
    public var rotationY: Float = 0f
    public var rotationZ: Float = 0f
    public var scaleX: Float = 1f
    public var scaleY: Float = 1f
    public var alpha: Float = 1f
    public var cameraDistance: Float = DEFAULT_CAMERA_DISTANCE
    public var shadowOffsetX: Float = 0f
    public var shadowOffsetY: Float = 0f
    public var shadowRadius: Float = 0f
    public var shineOffsetX: Float = 0f
    public var shineOffsetY: Float = 0f
    public var shineAngle: Float = 0f
    public var shineIntensity: Float = 0f

    /** Restores the neutral transform. Call before re-applying an effect group. */
    public fun reset(): DuoTransform {
        translationX = 0f
        translationY = 0f
        translationZ = 0f
        rotationX = 0f
        rotationY = 0f
        rotationZ = 0f
        scaleX = 1f
        scaleY = 1f
        alpha = 1f
        cameraDistance = DEFAULT_CAMERA_DISTANCE
        shadowOffsetX = 0f
        shadowOffsetY = 0f
        shadowRadius = 0f
        shineOffsetX = 0f
        shineOffsetY = 0f
        shineAngle = 0f
        shineIntensity = 0f
        return this
    }

    public fun setFrom(other: DuoTransform): DuoTransform {
        translationX = other.translationX
        translationY = other.translationY
        translationZ = other.translationZ
        rotationX = other.rotationX
        rotationY = other.rotationY
        rotationZ = other.rotationZ
        scaleX = other.scaleX
        scaleY = other.scaleY
        alpha = other.alpha
        cameraDistance = other.cameraDistance
        shadowOffsetX = other.shadowOffsetX
        shadowOffsetY = other.shadowOffsetY
        shadowRadius = other.shadowRadius
        shineOffsetX = other.shineOffsetX
        shineOffsetY = other.shineOffsetY
        shineAngle = other.shineAngle
        shineIntensity = other.shineIntensity
        return this
    }

    /** Applies [value] to [property] using that property's combination rule. */
    public fun apply(property: DuoProperty, value: Float) {
        when (property) {
            DuoProperty.TranslationX -> translationX += value
            DuoProperty.TranslationY -> translationY += value
            DuoProperty.TranslationZ -> translationZ += value
            DuoProperty.RotationX -> rotationX += value
            DuoProperty.RotationY -> rotationY += value
            DuoProperty.RotationZ -> rotationZ += value
            DuoProperty.ScaleX -> scaleX *= value
            DuoProperty.ScaleY -> scaleY *= value
            DuoProperty.Alpha -> alpha *= value
            DuoProperty.CameraDistance -> cameraDistance = value
            DuoProperty.ShadowOffsetX -> shadowOffsetX += value
            DuoProperty.ShadowOffsetY -> shadowOffsetY += value
            DuoProperty.ShadowRadius -> shadowRadius += value
            DuoProperty.ShineOffsetX -> shineOffsetX += value
            DuoProperty.ShineOffsetY -> shineOffsetY += value
            DuoProperty.ShineAngle -> shineAngle += value
            DuoProperty.ShineIntensity -> shineIntensity += value
        }
    }

    public operator fun get(property: DuoProperty): Float = when (property) {
        DuoProperty.TranslationX -> translationX
        DuoProperty.TranslationY -> translationY
        DuoProperty.TranslationZ -> translationZ
        DuoProperty.RotationX -> rotationX
        DuoProperty.RotationY -> rotationY
        DuoProperty.RotationZ -> rotationZ
        DuoProperty.ScaleX -> scaleX
        DuoProperty.ScaleY -> scaleY
        DuoProperty.Alpha -> alpha
        DuoProperty.CameraDistance -> cameraDistance
        DuoProperty.ShadowOffsetX -> shadowOffsetX
        DuoProperty.ShadowOffsetY -> shadowOffsetY
        DuoProperty.ShadowRadius -> shadowRadius
        DuoProperty.ShineOffsetX -> shineOffsetX
        DuoProperty.ShineOffsetY -> shineOffsetY
        DuoProperty.ShineAngle -> shineAngle
        DuoProperty.ShineIntensity -> shineIntensity
    }

    public companion object {
        /** Matches Compose's `DefaultCameraDistance`, so a neutral transform is a no-op. */
        public const val DEFAULT_CAMERA_DISTANCE: Float = 8f
    }
}
