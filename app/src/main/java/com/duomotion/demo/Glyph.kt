package com.duomotion.demo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/**
 * Transport icons drawn as vector paths.
 *
 * Hand-drawn rather than pulled from an icon dependency so the demo carries no assets and
 * nothing pixelates when the fold magnifies the near edge of the glass.
 */
enum class Glyph {
    Shuffle, Previous, Pause, Next, Repeat;

    @Composable
    fun Draw(color: Color, size: Dp) {
        Canvas(modifier = Modifier.size(size)) {
            when (this@Glyph) {
                Shuffle -> drawShuffle(color)
                Previous -> drawSkip(color, forward = false)
                Pause -> drawPause(color)
                Next -> drawSkip(color, forward = true)
                Repeat -> drawRepeat(color)
            }
        }
    }
}

private fun DrawScope.strokeStyle() = Stroke(
    width = size.minDimension * 0.11f,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round,
)

private fun DrawScope.drawPause(color: Color) {
    val barWidth = size.width * 0.22f
    val gap = size.width * 0.16f
    val height = size.height * 0.86f
    val top = (size.height - height) / 2f
    val centreX = size.width / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(centreX - gap / 2f - barWidth, top),
        size = androidx.compose.ui.geometry.Size(barWidth, height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth * 0.4f),
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(centreX + gap / 2f, top),
        size = androidx.compose.ui.geometry.Size(barWidth, height),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth * 0.4f),
    )
}

private fun DrawScope.drawSkip(color: Color, forward: Boolean) {
    val w = size.width
    val h = size.height
    val triangle = Path().apply {
        if (forward) {
            moveTo(w * 0.12f, h * 0.1f)
            lineTo(w * 0.68f, h * 0.5f)
            lineTo(w * 0.12f, h * 0.9f)
        } else {
            moveTo(w * 0.88f, h * 0.1f)
            lineTo(w * 0.32f, h * 0.5f)
            lineTo(w * 0.88f, h * 0.9f)
        }
        close()
    }
    drawPath(triangle, color)
    val barX = if (forward) w * 0.78f else w * 0.14f
    drawRoundRect(
        color = color,
        topLeft = Offset(barX, h * 0.1f),
        size = androidx.compose.ui.geometry.Size(w * 0.1f, h * 0.8f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.05f),
    )
}

private fun DrawScope.drawShuffle(color: Color) {
    val w = size.width
    val h = size.height
    val style = strokeStyle()
    drawPath(
        Path().apply {
            moveTo(w * 0.08f, h * 0.26f)
            lineTo(w * 0.3f, h * 0.26f)
            lineTo(w * 0.74f, h * 0.74f)
            lineTo(w * 0.92f, h * 0.74f)
        },
        color, style = style,
    )
    drawPath(
        Path().apply {
            moveTo(w * 0.08f, h * 0.74f)
            lineTo(w * 0.3f, h * 0.74f)
            lineTo(w * 0.44f, h * 0.58f)
        },
        color, style = style,
    )
    drawPath(
        Path().apply {
            moveTo(w * 0.62f, h * 0.38f)
            lineTo(w * 0.74f, h * 0.26f)
            lineTo(w * 0.92f, h * 0.26f)
        },
        color, style = style,
    )
    arrowHead(color, Offset(w * 0.92f, h * 0.26f), w * 0.14f)
    arrowHead(color, Offset(w * 0.92f, h * 0.74f), w * 0.14f)
}

private fun DrawScope.drawRepeat(color: Color) {
    val w = size.width
    val h = size.height
    val style = strokeStyle()
    drawPath(
        Path().apply {
            moveTo(w * 0.24f, h * 0.26f)
            lineTo(w * 0.82f, h * 0.26f)
            quadraticTo(w * 0.96f, h * 0.26f, w * 0.96f, h * 0.44f)
            lineTo(w * 0.96f, h * 0.5f)
        },
        color, style = style,
    )
    drawPath(
        Path().apply {
            moveTo(w * 0.76f, h * 0.74f)
            lineTo(w * 0.18f, h * 0.74f)
            quadraticTo(w * 0.04f, h * 0.74f, w * 0.04f, h * 0.56f)
            lineTo(w * 0.04f, h * 0.5f)
        },
        color, style = style,
    )
    arrowHead(color, Offset(w * 0.24f, h * 0.26f), w * 0.14f, pointLeft = true)
    arrowHead(color, Offset(w * 0.76f, h * 0.74f), w * 0.14f)
}

/** A small chevron at [tip], used as the head of the shuffle and repeat arrows. */
private fun DrawScope.arrowHead(
    color: Color,
    tip: Offset,
    length: Float,
    pointLeft: Boolean = false,
) {
    val direction = if (pointLeft) -1f else 1f
    drawPath(
        Path().apply {
            moveTo(tip.x - direction * length, tip.y - length * 0.72f)
            lineTo(tip.x, tip.y)
            lineTo(tip.x - direction * length, tip.y + length * 0.72f)
        },
        color,
        style = strokeStyle(),
    )
}
