package com.duomotion.demo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Every visual in this demo is generated.
 *
 * Nothing here loads an image, so the effect can be judged on its own terms rather than on
 * how nice a supplied photograph happens to look.
 */

/** The deep field the scene sits in. */
@Composable
fun StarField(modifier: Modifier = Modifier, seed: Int = 9, count: Int = 90) {
    val points = remember(seed, count) {
        val random = Random(seed)
        List(count) {
            Triple(random.nextFloat(), random.nextFloat(), random.nextFloat())
        }
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            Brush.radialGradient(
                colors = listOf(DemoPalette.DeepNavy, DemoPalette.Void),
                center = Offset(size.width * 0.5f, size.height * 0.35f),
                radius = size.maxDimension * 0.9f,
            ),
        )
        points.forEach { (fx, fy, magnitude) ->
            val radius = 0.6f + magnitude * 1.9f
            drawCircle(
                color = Color.White.copy(alpha = 0.12f + magnitude * 0.5f),
                radius = radius,
                center = Offset(fx * size.width, fy * size.height),
            )
        }
    }
}

/** A soft coloured bloom, used to give the foreground something to separate from. */
@Composable
fun GlowOrb(
    modifier: Modifier = Modifier,
    color: Color = DemoPalette.Violet,
    diameter: Dp = 320.dp,
    alpha: Float = 0.55f,
) {
    Canvas(modifier = modifier.size(diameter)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
                center = center,
                radius = size.minDimension * 0.5f,
            ),
        )
    }
}

/**
 * A faceted gem.
 *
 * Faceted on purpose: flat panels that catch light at different angles are what make a
 * rotation read as a solid object turning rather than a picture being skewed.
 */
@Composable
fun Gem(modifier: Modifier = Modifier, size: Dp = 180.dp) {
    Box(modifier = modifier.size(size)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension * 0.46f
            val center = this.center
            val crown = this.size.minDimension * 0.16f

            drawGemBody(center, radius, crown)
            drawGemFacets(center, radius, crown)

            // Table highlight, the brightest plane on a real cut stone.
            drawPath(
                path = polygonPath(center.copy(y = center.y - crown), radius * 0.52f, 8, PI.toFloat() / 8f),
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.85f), DemoPalette.Cyan.copy(alpha = 0.35f)),
                    start = Offset(center.x - radius, center.y - radius),
                    end = Offset(center.x + radius, center.y + radius),
                ),
            )
        }
    }
}

private fun DrawScope.drawGemBody(center: Offset, radius: Float, crown: Float) {
    val crownCenter = center.copy(y = center.y - crown)
    drawPath(
        path = polygonPath(crownCenter, radius, 8, PI.toFloat() / 8f),
        brush = Brush.linearGradient(
            colors = listOf(DemoPalette.Cyan, DemoPalette.Violet, DemoPalette.Rose),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius),
        ),
    )
    // Pavilion: the tapered underside.
    val pavilion = Path().apply {
        val tip = Offset(center.x, center.y + radius * 1.05f)
        val left = Offset(center.x - radius * 0.92f, crownCenter.y + radius * 0.38f)
        val right = Offset(center.x + radius * 0.92f, crownCenter.y + radius * 0.38f)
        moveTo(left.x, left.y)
        lineTo(right.x, right.y)
        lineTo(tip.x, tip.y)
        close()
    }
    drawPath(
        path = pavilion,
        brush = Brush.verticalGradient(
            colors = listOf(DemoPalette.Violet.copy(alpha = 0.95f), DemoPalette.Indigo),
            startY = center.y,
            endY = center.y + radius * 1.05f,
        ),
    )
}

private fun DrawScope.drawGemFacets(center: Offset, radius: Float, crown: Float) {
    val crownCenter = center.copy(y = center.y - crown)
    repeat(8) { index ->
        rotate(degrees = index * 45f, pivot = crownCenter) {
            drawPath(
                path = Path().apply {
                    moveTo(crownCenter.x, crownCenter.y)
                    lineTo(crownCenter.x - radius * 0.42f, crownCenter.y - radius * 0.86f)
                    lineTo(crownCenter.x + radius * 0.42f, crownCenter.y - radius * 0.86f)
                    close()
                },
                color = Color.White.copy(alpha = if (index % 2 == 0) 0.16f else 0.05f),
                style = Fill,
            )
        }
    }
    drawPath(
        path = polygonPath(crownCenter, radius, 8, PI.toFloat() / 8f),
        color = Color.White.copy(alpha = 0.35f),
        style = Stroke(width = 1.4f),
    )
}

/** Regular polygon path, used for the gem's table and girdle. */
private fun polygonPath(center: Offset, radius: Float, sides: Int, rotation: Float): Path =
    Path().apply {
        repeat(sides) { i ->
            val angle = rotation + i * 2f * PI.toFloat() / sides
            val x = center.x + radius * cos(angle)
            val y = center.y + radius * sin(angle)
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

/** Drifting motes that sit in front of everything and lead the parallax. */
@Composable
fun Bokeh(modifier: Modifier = Modifier, seed: Int = 4, count: Int = 14) {
    val motes = remember(seed, count) {
        val random = Random(seed)
        List(count) {
            Mote(
                x = random.nextFloat(),
                y = random.nextFloat(),
                radius = 3f + random.nextFloat() * 13f,
                alpha = 0.08f + random.nextFloat() * 0.22f,
                color = listOf(DemoPalette.Cyan, DemoPalette.Rose, DemoPalette.Gold)[random.nextInt(3)],
            )
        }
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        motes.forEach { mote ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(mote.color.copy(alpha = mote.alpha), Color.Transparent),
                    center = Offset(mote.x * size.width, mote.y * size.height),
                    radius = mote.radius * 3f,
                ),
                radius = mote.radius * 3f,
                center = Offset(mote.x * size.width, mote.y * size.height),
            )
        }
    }
}

private data class Mote(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val color: Color,
)

/** Size helper so callers can keep using [Size] without importing the geometry package. */
internal fun squareOf(side: Float): Size = Size(side, side)
