package com.duomotion.core.config

import com.duomotion.core.motion.DuoMotionSource
import com.duomotion.core.motion.DuoOrientationMode
import com.duomotion.core.motion.DuoReferenceMode
import com.duomotion.core.motion.DuoTiltResponse

data class DuoSensorConfig(
    val source: DuoMotionSource = DuoMotionSource.Auto,
    val samplingHz: Int = 100,
    val referenceMode: DuoReferenceMode = DuoReferenceMode.Adaptive(),
    val maxTiltXDegrees: Float = 20f,
    val maxTiltYDegrees: Float = 14f,
    val tiltResponse: DuoTiltResponse = DuoTiltResponse.SoftKnee(),
    val invertX: Boolean = false,
    val invertY: Boolean = false,
    val orientationMode: DuoOrientationMode = DuoOrientationMode.FollowDisplay,
    val deadband: Float = 0.012f,
    val recenterOnResume: Boolean = true,
    val recalibrationAngleDegrees: Float = 25f,
    val recalibrationBlendSeconds: Float = 0.4f,
    val predictionSeconds: Float = 0.04f,
    val stillnessThresholdRadPerSecond: Float = 0.15f,
)

data class DuoFoldConfig(
    val eyeDistanceMillimetres: Float = 450f,
    /** 0 = use the real display density. */
    val pixelsPerMillimetre: Float = 0f,
    val blurSpread: Float = 0.12f,
    val darkening: Float = 0.015f,
    val maxTiltDegrees: Float = 45f,
    val hinge: DuoFoldHinge = DuoFoldHinge.Vertical,
    val maxBlurTaps: Int = 32,
    val maxBlurRadiusPx: Float = 24f,
    val maxDarken: Float = 0.55f,
    /** Space past the fold edge, packed `0xRRGGBB`. Match your background on light UIs. */
    val voidColorRgb: Int = 0x000000,
)

enum class DuoFoldHinge {
    Vertical,
    Horizontal,
}

data class DuoSmoothingConfig(
    val oneEuroEnabled: Boolean = true,
    val minCutoffHz: Float = 1.2f,
    val beta: Float = 0.6f,
    val derivativeCutoffHz: Float = 1f,
    val springEnabled: Boolean = true,
    val response: Float = 0.28f,
    val dampingRatio: Float = 1f,
    val maxStepSeconds: Float = 0.064f,
    val pauseWhenStill: Boolean = true,
    val idleOffsetEpsilon: Float = 0.0004f,
    val idleVelocityEpsilon: Float = 0.002f,
    val idleFramesBeforePause: Int = 12,
)

data class DuoAccessibilityConfig(
    val respectSystemReduceMotion: Boolean = true,
    val reducedIntensity: Float = 0f,
)

data class DuoConfig(
    val enabled: Boolean = true,
    val sensor: DuoSensorConfig = DuoSensorConfig(),
    val smoothing: DuoSmoothingConfig = DuoSmoothingConfig(),
    val fold: DuoFoldConfig = DuoFoldConfig(),
    val accessibility: DuoAccessibilityConfig = DuoAccessibilityConfig(),
) {
    companion object {
        val Default: DuoConfig = DuoConfig()
    }
}
