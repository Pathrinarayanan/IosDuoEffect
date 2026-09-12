package com.duomotion.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import com.duomotion.core.config.DuoConfig
import com.duomotion.core.config.DuoShineStyle
import com.duomotion.core.effect.DuoLayerEffect
import com.duomotion.core.effect.DuoTransform
import kotlin.math.hypot

/**
 * Draws a specular highlight that slides across the surface as the device moves.
 *
 * This is the difference between a card that shifts position and a card that looks like a
 * physical object catching the light. Movement alone reads as animation; a highlight
 * tracking a fixed light source reads as a material.
 *
 * Works on every supported API level — it is drawn with gradients rather than shaders, so
 * there is no version split and nothing to fall back from.
 *
 * ```
 * Card(modifier = Modifier.duoEffect().duoShine(shape = CardShape))
 * ```
 *
 * @param shape confines the highlight, so it follows a rounded card rather than its
 *   bounding box.
 * @param style which kind of highlight to draw. [DuoShineStyle.Holographic] gives the
 *   angle-shifting iridescence of a foil-stamped surface.
 */
@Composable
public fun Modifier.duoShine(
    config: DuoConfig = LocalDuoConfig.current,
    shape: Shape = RectangleShape,
    style: DuoShineStyle = config.shine.style,
    depth: Float = config.depth.referenceDepth,
    colors: List<Color>? = null,
): Modifier {
    if (style == DuoShineStyle.None) return this

    val scene = LocalDuoMotion.current
    val state = scene ?: rememberDuoMotionState(config)
    val layerEffect = remember { DuoLayerEffect() }
    val transform = remember { DuoTransform() }
    layerEffect.config = config

    val strength = remember(config.depth, depth) {
        config.depth.model.strengthFor(depth, config.depth.referenceDepth)
    }
    val stops = remember(style, colors, config.shine.intensity) {
        colors?.let { list -> List(list.size) { i -> i / (list.size - 1f) to list[i] } }
            ?: stopsFor(style)
    }

    return this.drawWithCache {
        // The brush and the clip path depend only on the layer's size, so they are built
        // once here rather than rebuilt on every frame of movement.
        val diagonal = hypot(size.width, size.height)
        val band = (config.shine.bandWidth * diagonal).coerceAtLeast(1f)
        val brush = Brush.linearGradient(
            colorStops = stops.toTypedArray(),
            start = Offset(-band * 0.5f, 0f),
            end = Offset(band * 0.5f, 0f),
        )
        val clip = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }

        onDrawWithContent {
            drawContent()
            layerEffect.density = density
            val resolved = layerEffect.resolve(state.offset, strength, transform)
            val intensity = resolved.shineIntensity
            if (intensity <= 0.001f) return@onDrawWithContent

            val centerX = size.width * 0.5f + resolved.shineOffsetX * size.width * 0.5f
            val centerY = size.height * 0.5f + resolved.shineOffsetY * size.height * 0.5f

            clipPath(clip) {
                withTransform({
                    translate(centerX, centerY)
                    rotate(resolved.shineAngle, pivot = Offset.Zero)
                }) {
                    // Oversized so the band always covers the layer whatever the angle.
                    drawRect(
                        brush = brush,
                        topLeft = Offset(-diagonal, -diagonal),
                        size = Size(diagonal * 2f, diagonal * 2f),
                        alpha = intensity,
                        blendMode = BlendMode.Plus,
                    )
                }
            }
        }
    }
}

/** Gradient stops for each built-in highlight style. */
private fun stopsFor(style: DuoShineStyle): List<Pair<Float, Color>> = when (style) {
    DuoShineStyle.Specular -> listOf(
        0f to Color.Transparent,
        0.42f to Color.White.copy(alpha = 0.25f),
        0.5f to Color.White,
        0.58f to Color.White.copy(alpha = 0.25f),
        1f to Color.Transparent,
    )

    DuoShineStyle.Sheen -> listOf(
        0f to Color.Transparent,
        0.5f to Color.White.copy(alpha = 0.55f),
        1f to Color.Transparent,
    )

    // Hue sweep rather than a white band, so the colour shifts with the angle the way a
    // diffraction foil does.
    DuoShineStyle.Holographic -> listOf(
        0f to Color.Transparent,
        0.2f to Color(0xFF6EE7F9).copy(alpha = 0.55f),
        0.38f to Color(0xFFB18CFF).copy(alpha = 0.75f),
        0.5f to Color(0xFFFFFFFF),
        0.62f to Color(0xFFFF9ECF).copy(alpha = 0.75f),
        0.8f to Color(0xFFFFE08A).copy(alpha = 0.55f),
        1f to Color.Transparent,
    )

    DuoShineStyle.None -> listOf(0f to Color.Transparent, 1f to Color.Transparent)
}
