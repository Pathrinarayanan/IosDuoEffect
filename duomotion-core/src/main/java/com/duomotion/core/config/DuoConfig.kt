package com.duomotion.core.config

import com.duomotion.core.depth.DuoDepthCurve
import com.duomotion.core.depth.DuoDepthModel
import com.duomotion.core.effect.DuoTransform
import com.duomotion.core.motion.DuoMotionSource
import com.duomotion.core.motion.DuoOrientationMode
import com.duomotion.core.motion.DuoReferenceMode
import com.duomotion.core.motion.DuoTiltResponse

/**
 * How sensor input is acquired and turned into a viewer offset.
 *
 * Every default here was chosen to feel right on a handset held in one hand at a normal
 * reading distance; they are all overridable because "right" depends on what you are
 * animating.
 */
public data class DuoSensorConfig(
    /** Which sensor to use. [DuoMotionSource.Auto] picks the best one available. */
    public val source: DuoMotionSource = DuoMotionSource.Auto,

    /**
     * Requested sensor rate in Hz.
     *
     * Above roughly 100Hz costs battery for no visible benefit, since the pipeline
     * resamples to the display refresh rate regardless.
     */
    public val samplingHz: Int = 100,

    /** How the neutral resting attitude is chosen and maintained. */
    public val referenceMode: DuoReferenceMode = DuoReferenceMode.Adaptive(),

    /**
     * Left/right tilt, in degrees, that maps to full offset.
     *
     * Exact under [DuoTiltResponse.Linear] and [DuoTiltResponse.Angular]. Under the
     * default soft knee the output eases toward the limit instead of arriving at it, so
     * this angle reads as "where the effect is essentially at full travel".
     */
    public val maxTiltXDegrees: Float = 20f,

    /**
     * Forward/back tilt, in degrees, that reaches full offset.
     *
     * Smaller than the horizontal range on purpose: the wrist pitches much less freely
     * than it rolls, so an equal range would make vertical motion feel unreachable.
     */
    public val maxTiltYDegrees: Float = 14f,

    /** Shaping applied as the tilt approaches its limit. */
    public val tiltResponse: DuoTiltResponse = DuoTiltResponse.SoftKnee(),

    /** Flips the horizontal response. */
    public val invertX: Boolean = false,

    /** Flips the vertical response. */
    public val invertY: Boolean = false,

    /** How tilt axes follow the display as it rotates. */
    public val orientationMode: DuoOrientationMode = DuoOrientationMode.FollowDisplay,

    /**
     * Offsets below this magnitude collapse to zero, so a device sitting still on a desk
     * is perfectly still on screen. Rescaled beyond the threshold, so nothing steps.
     */
    public val deadband: Float = 0.012f,

    /** Re-capture the neutral attitude when the UI becomes visible again. */
    public val recenterOnResume: Boolean = true,

    /**
     * Attitude jumps larger than this are treated as sensor recalibration rather than real
     * movement, and are eased out over [recalibrationBlendSeconds] instead of snapping.
     */
    public val recalibrationAngleDegrees: Float = 25f,

    /** How long to absorb a recalibration jump. */
    public val recalibrationBlendSeconds: Float = 0.4f,

    /**
     * How far ahead to extrapolate the tilt using the gyroscope, in seconds.
     *
     * Sensor delivery plus the display pipeline means what you see is always a little
     * behind where the device actually is. Predicting forward closes most of that gap, and
     * is the difference between the effect feeling attached to the device and feeling
     * dragged along behind it. Set to `0` to disable.
     */
    public val predictionSeconds: Float = 0.04f,

    /**
     * Angular rate, rad/s, below which the device counts as still.
     *
     * Neutral is only allowed to drift while the device is under this. Without the gate, a
     * slow deliberate tilt gets quietly absorbed as if it were drift, and the effect fades
     * out mid-gesture.
     */
    public val stillnessThresholdRadPerSecond: Float = 0.15f,
)

/**
 * The folding-glass effect.
 *
 * Models the screen as a sheet of frosted glass hinged along one edge, with the interface
 * itself lying on a fixed plane behind it. Tilting swings the glass open, and every pixel
 * is traced from the viewer's eye through the glass to the plane — so the content stays
 * put in space while the glass moves over it, picking up scatter and shadow in proportion
 * to how far the two have separated.
 */
public data class DuoFoldConfig(
    /**
     * Distance from the viewer's eye to the untilted screen, in millimetres.
     *
     * Larger values flatten the perspective: less sideways stretch and less cropping at
     * the far edge. It does not affect the blur or darkening, which follow the glass-to-
     * plane gap alone.
     */
    public val eyeDistanceMillimetres: Float = 450f,

    /**
     * Display density in pixels per millimetre. `0` resolves it from the real panel, which
     * is what keeps the effect physically consistent across devices.
     */
    public val pixelsPerMillimetre: Float = 0f,

    /** Blur radius gained per pixel of glass-to-plane separation. */
    public val blurSpread: Float = 0.12f,

    /**
     * Light lost per pixel of blur radius.
     *
     * Authored against a 6 px/mm reference panel and renormalised to the real display, so
     * a dense screen does not crush to black several times too fast.
     */
    public val darkening: Float = 0.015f,

    /** Largest tilt the fold opens to, in degrees. Beyond about 45 the model breaks down. */
    public val maxTiltDegrees: Float = 45f,

    /** Which edge the glass is hinged on. */
    public val hinge: DuoFoldHinge = DuoFoldHinge.Vertical,

    /** Highest number of blur samples per pixel. Lower trades grain for speed. */
    public val maxBlurTaps: Int = 32,

    /**
     * Largest blur radius in pixels, however far the glass has opened.
     *
     * The sample count per pixel is fixed, so an uncapped radius spreads the same taps
     * ever more thinly and the image dissolves into sampling noise rather than looking
     * frosted. Capping it keeps the sample density honest at wide angles.
     */
    public val maxBlurRadiusPx: Float = 24f,

    /** Most light the glass may absorb, as a fraction. Stops wide folds going pure black. */
    public val maxDarken: Float = 0.55f,

    /**
     * Colour shown where the ray misses the interface entirely — the space beyond the
     * folded edge.
     *
     * Packed as `0xRRGGBB`. Black is right for a dark interface; on a light one it reads as
     * a hole punched in the screen, so set it to something near your background.
     */
    public val voidColorRgb: Int = 0x000000,
)

/** The axis the folding glass pivots about. */
public enum class DuoFoldHinge {
    /**
     * A vertical hinge on the left or right edge, chosen from the tilt direction. Matches
     * how a book-style foldable opens.
     */
    Vertical,

    /** A horizontal hinge on the top or bottom edge, driven by forward/back tilt. */
    Horizontal,
}

/** How raw tilt is filtered before it reaches the screen. */
public data class DuoSmoothingConfig(
    /** Adaptive noise rejection. Leave on unless you are feeding synthetic motion. */
    public val oneEuroEnabled: Boolean = true,

    /** 1€ filter cutoff at rest, in Hz. Lower removes more resting jitter. */
    public val minCutoffHz: Float = 1.2f,

    /** How much the 1€ cutoff opens with speed. Higher tracks fast tilts more closely. */
    public val beta: Float = 0.6f,

    /** 1€ filter cutoff for its internal speed estimate, in Hz. */
    public val derivativeCutoffHz: Float = 1f,

    /** The spring that gives the motion its settle. */
    public val springEnabled: Boolean = true,

    /** Approximate seconds for the UI to catch up with the device. */
    public val response: Float = 0.28f,

    /** `1` settles without bounce; lower overshoots, higher feels heavy. */
    public val dampingRatio: Float = 1f,

    /** Largest step the spring will integrate, capping catch-up after a stall. */
    public val maxStepSeconds: Float = 0.064f,

    /**
     * Stop requesting frames once the motion has settled, and resume on the next real
     * movement. Costs nothing visually and keeps an idle screen genuinely idle.
     */
    public val pauseWhenStill: Boolean = true,

    /** Offset change below which motion counts as settled. */
    public val idleOffsetEpsilon: Float = 0.0004f,

    /** Velocity below which motion counts as settled, in offset units per second. */
    public val idleVelocityEpsilon: Float = 0.002f,

    /** Consecutive settled frames required before pausing. */
    public val idleFramesBeforePause: Int = 12,
)

/** Which transform channels the effect drives, and how far each one travels. */
public data class DuoTransformConfig(
    /** Slide layers with the tilt. The core of the parallax. */
    public val enableParallax: Boolean = true,

    /** Tilt layers in 3D. Subtle by design; large values look like a spinning card. */
    public val enableRotation: Boolean = true,

    /** Apply camera distance so rotation reads as perspective rather than a flat skew. */
    public val enablePerspective: Boolean = true,

    /** Breathe layers slightly toward and away from the viewer. */
    public val enableScale: Boolean = false,

    /** Fade layers slightly at the extremes. */
    public val enableAlpha: Boolean = false,

    /** Swing the drop shadow opposite the tilt, as a real light source would. */
    public val enableShadow: Boolean = true,

    /** Largest parallax travel at full offset, in dp, for a reference-depth layer. */
    public val maxTranslationDp: Float = 14f,

    /**
     * Largest 3D rotation at full offset, in degrees.
     *
     * Kept small deliberately. Past roughly 10 degrees the eye stops reading perspective
     * and starts reading "the screen is rotating", which is the failure mode this whole
     * design is built to avoid.
     */
    public val maxRotationDegrees: Float = 6f,

    /** Largest scale change at full offset, as a fraction. `0.03` means up to 3%. */
    public val maxScale: Float = 0.03f,

    /** Largest alpha reduction at full offset. */
    public val maxAlphaDelta: Float = 0.12f,

    /**
     * Camera distance in dp. Smaller exaggerates perspective; the platform default of 8
     * is far too aggressive for a full screen.
     */
    public val cameraDistance: Float = 14f,

    /** Largest shadow displacement at full offset, in dp. */
    public val maxShadowShiftDp: Float = 10f,

    /**
     * Scale layers up just enough that parallax never drags their edges into view.
     *
     * Without this the background visibly detaches from the edge of the screen at full
     * tilt, which is the single most common way a parallax effect gives itself away.
     */
    public val autoBleed: Boolean = true,

    /** Extra bleed beyond what travel requires, as a fraction of layer size. */
    public val bleedExtraFraction: Float = 0f,
)

/** How depth maps onto movement strength. */
public data class DuoDepthConfig(
    /** Projection model. [DuoDepthModel.Camera] gives true perspective separation. */
    public val model: DuoDepthModel = DuoDepthModel.Camera(),

    /** The depth whose strength is exactly `1.0`. */
    public val referenceDepth: Float = 3f,
) {
    /** Convenience for the UIKit-style model driven by a hand-tuned curve. */
    public constructor(curve: DuoDepthCurve, referenceDepth: Float = 3f) :
        this(DuoDepthModel.Multiplier(curve), referenceDepth)
}

/** Visual style of the tilt-tracking specular highlight. */
public enum class DuoShineStyle {
    /** A single soft white band, as on a glossy printed surface. */
    Specular,

    /** A broad, low-contrast sheen across the whole layer. */
    Sheen,

    /** Multi-hue iridescence that shifts colour with angle, as on a foil-stamped card. */
    Holographic,

    /** Draw nothing; drive the shine channels and render them yourself. */
    None,
}

/** The moving highlight that sells a surface as glossy. */
public data class DuoShineConfig(
    public val style: DuoShineStyle = DuoShineStyle.Specular,

    /** Peak opacity of the highlight at its brightest. */
    public val intensity: Float = 0.35f,

    /** Width of the band as a fraction of the layer's diagonal. */
    public val bandWidth: Float = 0.55f,

    /** How far the highlight travels across the layer, as a fraction of its size. */
    public val travel: Float = 0.85f,

    /** Rotate the band with the tilt direction as well as sliding it. */
    public val angleTracksTilt: Boolean = true,

    /** Base angle of the band in degrees when the device is neutral. */
    public val baseAngleDegrees: Float = 115f,

    /** Fade the highlight out toward the layer's edges. */
    public val edgeFalloff: Float = 0.25f,
)

/** Tilt-reactive glass: a refracting, specular-rimmed surface. */
public data class DuoGlassConfig(
    /** How far the layer's own content is displaced near the rim, in dp. */
    public val refractionDp: Float = 12f,

    /** Brightness of the specular rim highlight. */
    public val specularIntensity: Float = 0.5f,

    /** Width of the refracting bevel as a fraction of the layer's smaller side. */
    public val rimWidth: Float = 0.14f,

    /** Colour separation across the bevel, in dp. Zero disables it. */
    public val dispersionDp: Float = 2.5f,

    /** Background blur behind the glass, in dp. */
    public val blurRadiusDp: Float = 18f,

    /**
     * Fall back to the gradient-based specular below API 33, where programmable shaders
     * are unavailable. Turning this off renders nothing on those devices instead.
     */
    public val fallbackToShine: Boolean = true,
)

/** Motion-sensitivity behaviour. */
public data class DuoAccessibilityConfig(
    /**
     * Honour the system animation setting.
     *
     * Android has no direct equivalent of iOS's Reduce Motion, so this reads the animator
     * duration scale that "Remove animations" sets to zero — the closest signal the
     * platform offers that the user does not want things moving on their own.
     */
    public val respectSystemReduceMotion: Boolean = true,

    /**
     * Intensity to fall back to when reduced motion is requested. `0` disables the effect
     * entirely; a small value keeps a hint of depth without perceptible movement.
     */
    public val reducedIntensity: Float = 0f,
)

/**
 * Everything DuoMotion can be told to do.
 *
 * The common cases need none of it — `DuoEffect { }` uses [Default], and a single
 * [intensity] argument covers most of the rest. The grouped sub-configurations are there
 * for when you are tuning a specific surface and need to reach one exact knob.
 */
public data class DuoConfig(
    /** Master switch. When false the wrapped content renders completely untouched. */
    public val enabled: Boolean = true,

    /**
     * Overall strength multiplier applied to every channel.
     *
     * The one knob to reach for first: `0.5f` for a restrained product page, `1.5f` for a
     * hero banner that should show off.
     */
    public val intensity: Float = 1f,

    public val sensor: DuoSensorConfig = DuoSensorConfig(),
    public val smoothing: DuoSmoothingConfig = DuoSmoothingConfig(),
    public val transform: DuoTransformConfig = DuoTransformConfig(),
    public val depth: DuoDepthConfig = DuoDepthConfig(),
    public val shine: DuoShineConfig = DuoShineConfig(),
    public val glass: DuoGlassConfig = DuoGlassConfig(),
    public val fold: DuoFoldConfig = DuoFoldConfig(),
    public val accessibility: DuoAccessibilityConfig = DuoAccessibilityConfig(),
) {
    public companion object {
        /** Balanced settings suitable for a whole screen. */
        public val Default: DuoConfig = DuoConfig()

        /** Barely-there movement, for dense or text-heavy content. */
        public val Subtle: DuoConfig = DuoConfig(
            intensity = 0.45f,
            transform = DuoTransformConfig(
                maxTranslationDp = 8f,
                maxRotationDegrees = 3f,
                enableShadow = false,
            ),
        )

        /** Pronounced depth for a hero card or single focal object. */
        public val Pronounced: DuoConfig = DuoConfig(
            intensity = 1.4f,
            transform = DuoTransformConfig(
                maxTranslationDp = 22f,
                maxRotationDegrees = 9f,
                enableScale = true,
                cameraDistance = 11f,
            ),
        )

        /**
         * Tuned for a tilt-reactive card: strong specular, tight travel, a shadow that
         * swings with the light.
         */
        public val Card: DuoConfig = DuoConfig(
            intensity = 1.1f,
            transform = DuoTransformConfig(
                maxTranslationDp = 10f,
                maxRotationDegrees = 8f,
                enableScale = true,
                maxScale = 0.02f,
                cameraDistance = 12f,
                maxShadowShiftDp = 14f,
            ),
            shine = DuoShineConfig(intensity = 0.42f),
        )
    }
}

/** The default camera distance a transform starts from, exposed for interop. */
public const val DUO_DEFAULT_CAMERA_DISTANCE: Float = DuoTransform.DEFAULT_CAMERA_DISTANCE
