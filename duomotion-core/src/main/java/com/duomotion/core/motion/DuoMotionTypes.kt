package com.duomotion.core.motion

enum class DuoMotionSource {
    Auto,
    GameRotationVector,
    RotationVector,
    GeomagneticRotationVector,
    AccelerometerGyroscope,
    Accelerometer,
    Touch,
    None,
}

sealed interface DuoTiltResponse {
    data object Linear : DuoTiltResponse
    data object Angular : DuoTiltResponse
    data class SoftKnee(val knee: Float = 0.7f) : DuoTiltResponse
    class Custom(val transform: (Float) -> Float) : DuoTiltResponse
}

sealed interface DuoReferenceMode {
    data object Fixed : DuoReferenceMode
    data class Adaptive(val timeConstantSeconds: Float = 12f) : DuoReferenceMode
    data class AutoRecenter(
        val holdSeconds: Float = 1.5f,
        val timeConstantSeconds: Float = 1.5f,
    ) : DuoReferenceMode
    data object Manual : DuoReferenceMode
}

enum class DuoOrientationMode {
    FollowDisplay,
    LockPortrait,
    LockLandscape,
    Raw,
}

enum class DuoMotionStatus {
    Active,
    Paused,
    Disabled,
    ReducedMotion,
    Unsupported,
}
