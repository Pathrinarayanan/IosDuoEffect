package com.duomotion.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.duomotion.core.config.DuoConfig
import com.duomotion.core.effect.DuoMotionEffect

/**
 * A stack of layers that share one motion source and move in relation to each other.
 *
 * ```
 * DuoScene {
 *     DuoLayer(depth = 0) { Background() }
 *     DuoLayer(depth = 3) { ProductImage() }
 *     DuoLayer(depth = 6) { Highlight() }
 * }
 * ```
 *
 * Layers are drawn in declaration order, so later ones sit in front. Higher depth means a
 * stronger response, which is what separates the layers visually and produces the sense of
 * real distance between them.
 */
@Composable
public fun DuoScene(
    modifier: Modifier = Modifier,
    config: DuoConfig = LocalDuoConfig.current,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable DuoSceneScope.() -> Unit,
) {
    val state = rememberDuoMotionState(config)
    CompositionLocalProvider(
        LocalDuoMotion provides state,
        LocalDuoConfig provides config,
    ) {
        Box(modifier = modifier, contentAlignment = contentAlignment) {
            DuoSceneScopeImpl(this, config).content()
        }
    }
}

/** Receiver for [DuoScene] content, exposing [DuoLayer] and the usual [BoxScope] tools. */
public interface DuoSceneScope : BoxScope {

    /**
     * One layer of the scene.
     *
     * @param depth how far forward this layer sits. The reference depth, `3` by default,
     *   moves at the configured travel; lower recedes, higher leads.
     * @param bleed scale the layer up so parallax cannot drag its edges into view. Defaults
     *   to the scene configuration, and matters most for full-bleed backgrounds.
     */
    @Composable
    public fun DuoLayer(
        depth: Float,
        modifier: Modifier = Modifier,
        intensity: Float = 1f,
        bleed: Boolean? = null,
        effects: List<DuoMotionEffect> = emptyList(),
        content: @Composable BoxScope.() -> Unit,
    )
}

private class DuoSceneScopeImpl(
    private val boxScope: BoxScope,
    private val sceneConfig: DuoConfig,
) : DuoSceneScope, BoxScope by boxScope {

    @Composable
    override fun DuoLayer(
        depth: Float,
        modifier: Modifier,
        intensity: Float,
        bleed: Boolean?,
        effects: List<DuoMotionEffect>,
        content: @Composable BoxScope.() -> Unit,
    ) {
        Box(
            modifier = modifier.duoEffect(
                config = sceneConfig,
                intensity = intensity,
                depth = depth,
                bleed = bleed,
                effects = effects,
            ),
            content = content,
        )
    }
}
