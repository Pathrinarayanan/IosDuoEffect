package com.duomotion.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.duomotion.core.config.DuoConfig
import com.duomotion.core.effect.DuoLayerEffect
import com.duomotion.core.effect.DuoMotionEffect
import com.duomotion.core.effect.DuoTransform

/**
 * Gives the wrapped content depth that responds to how the device is being held.
 *
 * The everyday entry point. Wrap anything — a screen, a card, an image — and it starts
 * moving; nothing inside needs to change.
 *
 * ```
 * DuoEffect {
 *     ProductPage()
 * }
 * ```
 *
 * Sensors are acquired when the content becomes visible and released when it does not, and
 * a device with no usable sensor renders the content exactly as it would without this
 * wrapper.
 *
 * @param intensity quick strength multiplier over [config]. Start here before reaching for
 *   anything else.
 * @param depth where this content sits in the scene, when nested inside a [DuoScene].
 * @param bleed scale the content up so its edges cannot be dragged into view. Off by
 *   default because this usually wraps a component rather than a full-bleed background.
 */
@Composable
public fun DuoEffect(
    modifier: Modifier = Modifier,
    config: DuoConfig = LocalDuoConfig.current,
    intensity: Float = 1f,
    depth: Float = config.depth.referenceDepth,
    bleed: Boolean = false,
    effects: List<DuoMotionEffect> = emptyList(),
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.duoEffect(
            config = config,
            intensity = intensity,
            depth = depth,
            bleed = bleed,
            effects = effects,
        ),
    ) {
        content()
    }
}

/**
 * Applies the motion effect to a single component.
 *
 * ```
 * Image(
 *     painter = painterResource(R.drawable.hero),
 *     contentDescription = null,
 *     modifier = Modifier.duoEffect(),
 * )
 * ```
 *
 * Prefer this when one element should move; prefer [DuoEffect] or [DuoScene] when a group
 * of elements should move together or in relation to each other.
 */
@Composable
public fun Modifier.duoEffect(
    config: DuoConfig = LocalDuoConfig.current,
    intensity: Float = 1f,
    depth: Float = config.depth.referenceDepth,
    bleed: Boolean? = null,
    effects: List<DuoMotionEffect> = emptyList(),
): Modifier {
    // Join the enclosing scene when there is one, so every layer shares a single sensor
    // subscription and a single spring, and therefore moves in lockstep.
    val scene = LocalDuoMotion.current
    val effective = remember(config, intensity) {
        if (intensity == 1f) config else config.copy(intensity = config.intensity * intensity)
    }
    val state = scene ?: rememberDuoMotionState(effective)

    val layerEffect = remember { DuoLayerEffect() }
    val transform = remember { DuoTransform() }

    layerEffect.config = effective
    layerEffect.customEffects = effects

    val strength = remember(effective.depth, depth) {
        effective.depth.model.strengthFor(depth, effective.depth.referenceDepth)
    }
    val shouldBleed = bleed ?: effective.transform.autoBleed

    return this.graphicsLayer {
        // Everything below reads snapshot state, and reading it here rather than in
        // composition keeps a moving device from recomposing anything at all.
        layerEffect.density = density
        val resolved = layerEffect.resolve(state.offset, strength, transform)

        val bleedScale = if (shouldBleed) {
            val travel = effective.transform.maxTranslationDp * density *
                effective.intensity * strength
            bleedScaleFor(
                widthPx = size.width,
                heightPx = size.height,
                maxTravelXPx = travel,
                maxTravelYPx = travel,
                extraFraction = effective.transform.bleedExtraFraction,
            )
        } else {
            1f
        }
        applyDuoTransform(resolved, bleedScale)
    }
}
