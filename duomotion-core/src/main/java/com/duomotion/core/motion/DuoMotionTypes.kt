package com.duomotion.core.motion

/**
 * Which sensor strategy to drive the effect from.
 *
 * [Auto] is almost always right: it picks the best sensor the device actually has and
 * falls back down the list, ending at [None] rather than failing.
 */
public enum class DuoMotionSource {
    /** Pick the best available sensor at runtime. */
    Auto,

    /**
     * `TYPE_GAME_ROTATION_VECTOR` — gyroscope and accelerometer only.
     *
     * The closest analogue to Core Motion's attitude on iOS, and the preferred source:
     * leaving the magnetometer out means nothing wobbles when the user is near a speaker,
     * a car dashboard, or a magnetic case.
     */
    GameRotationVector,

    /** `TYPE_ROTATION_VECTOR` — adds the magnetometer. Stable heading, but magnet-sensitive. */
    RotationVector,

    /** `TYPE_GEOMAGNETIC_ROTATION_VECTOR` — low power, no gyroscope, noticeably coarser. */
    GeomagneticRotationVector,

    /** Complementary filter over raw accelerometer and gyroscope, for devices with no fusion. */
    AccelerometerGyroscope,

    /** Accelerometer only. Last resort: heavily filtered and cannot sense fast rotation. */
    Accelerometer,

    /** Drag to simulate tilt. Handy on emulators and for tuning without moving the device. */
    Touch,

    /** No input. The effect stays neutral and the wrapped UI renders untouched. */
    None,
}

/** How the tilt angle is mapped onto the `-1..1` viewer offset. */
public sealed interface DuoTiltResponse {

    /** Proportional to the sine of the tilt angle, then hard-clamped. */
    public data object Linear : DuoTiltResponse

    /** Proportional to the tilt angle itself, then hard-clamped. */
    public data object Angular : DuoTiltResponse

    /**
     * Linear up to [knee], then easing asymptotically toward the limit.
     *
     * The default, because a hard clamp makes the effect visibly stop dead at maximum
     * tilt, which instantly breaks the illusion of a physical surface.
     *
     * @param knee fraction of the range that stays perfectly linear, in `(0, 1]`.
     */
    public data class SoftKnee(val knee: Float = 0.7f) : DuoTiltResponse

    /** Arbitrary shaping of the normalized offset. Must be pure and allocation-free. */
    public class Custom(public val transform: (Float) -> Float) : DuoTiltResponse
}

/** How the neutral "resting" attitude is chosen and maintained. */
public sealed interface DuoReferenceMode {

    /** Captured once when motion starts and never moved. Purely absolute tilt. */
    public data object Fixed : DuoReferenceMode

    /**
     * Continuously eases the neutral attitude toward however the device is currently being
     * held.
     *
     * The default. Without it, a user reading in bed with the phone tilted back sits
     * permanently pinned at maximum offset, and the effect stops responding at all.
     *
     * @param timeConstantSeconds how quickly neutral follows. Long enough that a deliberate
     *   tilt is not swallowed before the user sees it.
     */
    public data class Adaptive(val timeConstantSeconds: Float = 12f) : DuoReferenceMode

    /**
     * Holds neutral still during normal use, and only re-centers after the offset has been
     * pinned at the limit continuously for [holdSeconds].
     */
    public data class AutoRecenter(
        val holdSeconds: Float = 1.5f,
        val timeConstantSeconds: Float = 1.5f,
    ) : DuoReferenceMode

    /** Neutral only ever moves when the app calls `recenter()`. */
    public data object Manual : DuoReferenceMode
}

/** How tilt axes are mapped onto screen axes as the display rotates. */
public enum class DuoOrientationMode {
    /**
     * Track the current display rotation so a tilt always moves the UI the same way from
     * the user's point of view, in any orientation.
     */
    FollowDisplay,

    /** Always interpret axes as if the device were upright. */
    LockPortrait,

    /** Always interpret axes as if the device were rotated a quarter turn. */
    LockLandscape,

    /** Use raw device axes with no remapping. */
    Raw,
}

/** Why the effect is or is not currently running. Surfaced for diagnostics and demos. */
public enum class DuoMotionStatus {
    /** Sensors are registered and the effect is live. */
    Active,

    /** Temporarily stopped because the UI is not visible. */
    Paused,

    /** Turned off through configuration. */
    Disabled,

    /** Turned off because the system's animation setting asks for reduced motion. */
    ReducedMotion,

    /** No usable sensor on this device; the wrapped UI renders unchanged. */
    Unsupported,
}
