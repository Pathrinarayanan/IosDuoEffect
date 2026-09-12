package com.duomotion.compose

import androidx.compose.ui.graphics.GraphicsLayerScope
import com.duomotion.core.effect.DuoTransform
import kotlin.math.abs
import kotlin.math.max

/** Copies a resolved transform onto a graphics layer. */
internal fun GraphicsLayerScope.applyDuoTransform(transform: DuoTransform, bleedScale: Float) {
    translationX = transform.translationX
    translationY = transform.translationY
    rotationX = transform.rotationX
    rotationY = transform.rotationY
    rotationZ = transform.rotationZ
    scaleX = transform.scaleX * bleedScale
    scaleY = transform.scaleY * bleedScale
    alpha = transform.alpha
    cameraDistance = transform.cameraDistance
}

/**
 * How much a layer must be scaled up so parallax never drags its edges into view.
 *
 * A background that travels 14dp needs to be 14dp oversized on each side, or the gap
 * appears at the screen edge the moment the device tilts — the single most common way a
 * parallax effect gives itself away.
 */
internal fun bleedScaleFor(
    widthPx: Float,
    heightPx: Float,
    maxTravelXPx: Float,
    maxTravelYPx: Float,
    extraFraction: Float,
): Float {
    if (widthPx <= 0f || heightPx <= 0f) return 1f
    val horizontal = 1f + 2f * abs(maxTravelXPx) / widthPx
    val vertical = 1f + 2f * abs(maxTravelYPx) / heightPx
    return max(horizontal, vertical) + extraFraction
}
