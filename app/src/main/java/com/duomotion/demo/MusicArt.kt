package com.duomotion.demo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

@Composable
fun AlbumArt(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    val coverId = remember(context) {
        @Suppress("DiscouragedApi")
        runCatching {
            context.resources.getIdentifier("album_cover", "drawable", context.packageName)
        }.getOrDefault(0)
    }

    if (coverId != 0) {
        Image(
            painter = painterResource(coverId),
            contentDescription = "Album cover",
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = modifier.fillMaxSize(),
        )
        return
    }

    val crowd = remember { buildCrowd() }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFFFDFDFC), Color(0xFFEFEFEC), Color(0xFFE3E4E2)),
                ),
            )
            drawCrowd(crowd)
            drawPlinth()
            drawHeroFigure()
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            androidx.compose.material3.Text(
                text = "THALAPATHY",
                color = MusicPalette.DenimDeep.copy(alpha = 0.75f),
                fontSize = 10.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.SemiBold,
            )
            androidx.compose.material3.Text(
                text = "JANA",
                color = MusicPalette.DenimDeep,
                fontSize = 44.sp,
                lineHeight = 40.sp,
                letterSpacing = (-1).sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center,
            )
            androidx.compose.material3.Text(
                text = "NAYAGAN",
                color = MusicPalette.DenimDeep,
                fontSize = 44.sp,
                lineHeight = 44.sp,
                letterSpacing = (-1).sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private class CrowdFigure(
    val x: Float,
    val y: Float,
    val scale: Float,
    val tone: Float,
    val armsUp: Boolean,
)

private fun buildCrowd(): List<CrowdFigure> {
    val random = Random(2026)
    val figures = mutableListOf<CrowdFigure>()
    val bands = 9
    for (band in 0 until bands) {
        val depth = band / (bands - 1f)
        val perRow = (26 - band * 2).coerceAtLeast(8)
        repeat(perRow) { index ->
            val jitter = (random.nextFloat() - 0.5f) * 0.03f
            figures += CrowdFigure(
                x = (index + 0.5f) / perRow + jitter,
                y = 0.24f + depth * 0.52f + (random.nextFloat() - 0.5f) * 0.02f,
                scale = 0.4f + depth * 0.85f,
                tone = 0.55f + (1f - depth) * 0.3f + random.nextFloat() * 0.1f,
                armsUp = random.nextFloat() < 0.35f,
            )
        }
    }
    return figures.sortedBy { it.y }
}

private fun DrawScope.drawCrowd(figures: List<CrowdFigure>) {
    val unit = size.minDimension * 0.036f
    figures.forEach { figure ->
        val cx = figure.x * size.width
        val cy = figure.y * size.height
        val s = unit * figure.scale
        val body = Color(0xFF7C8BA0).copy(alpha = 0.16f + (1f - figure.tone) * 0.5f)

        drawCircle(color = body, radius = s * 0.42f, center = Offset(cx, cy - s * 0.9f))
        drawRoundRect(
            color = body,
            topLeft = Offset(cx - s * 0.52f, cy - s * 0.45f),
            size = Size(s * 1.04f, s * 1.5f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.36f),
        )
        if (figure.armsUp) {
            drawRoundRect(
                color = body,
                topLeft = Offset(cx - s * 0.86f, cy - s * 1.3f),
                size = Size(s * 0.26f, s * 0.95f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.13f),
            )
            drawRoundRect(
                color = body,
                topLeft = Offset(cx + s * 0.6f, cy - s * 1.3f),
                size = Size(s * 0.26f, s * 0.95f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.13f),
            )
        }
    }
}

private fun DrawScope.drawPlinth() {
    val top = size.height * 0.845f
    drawPath(
        path = Path().apply {
            moveTo(size.width * 0.12f, top)
            lineTo(size.width * 0.88f, top)
            lineTo(size.width * 0.97f, size.height)
            lineTo(size.width * 0.03f, size.height)
            close()
        },
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFD9DDE0), Color(0xFFB9C2C8)),
            startY = top,
            endY = size.height,
        ),
    )
}

private fun DrawScope.drawHeroFigure() {
    val baseY = size.height * 0.855f
    val height = size.height * 0.42f
    val cx = size.width * 0.42f
    val unit = height / 8f

    val denim = Color(0xFF3C5E80)
    val trouser = Color(0xFF2C3440)
    val skin = Color(0xFF9A7357)

    drawRoundRect(
        color = trouser,
        topLeft = Offset(cx - unit * 1.05f, baseY - unit * 3.4f),
        size = Size(unit * 0.85f, unit * 3.4f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(unit * 0.3f),
    )
    drawRoundRect(
        color = trouser,
        topLeft = Offset(cx + unit * 0.2f, baseY - unit * 3.4f),
        size = Size(unit * 0.85f, unit * 3.4f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(unit * 0.3f),
    )

    drawRoundRect(
        color = denim,
        topLeft = Offset(cx - unit * 1.25f, baseY - unit * 6.4f),
        size = Size(unit * 2.5f, unit * 3.3f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(unit * 0.55f),
    )

    drawPath(
        path = Path().apply {
            moveTo(cx + unit * 1.0f, baseY - unit * 6.1f)
            lineTo(cx + unit * 2.5f, baseY - unit * 7.9f)
            lineTo(cx + unit * 2.95f, baseY - unit * 7.5f)
            lineTo(cx + unit * 1.45f, baseY - unit * 5.6f)
            close()
        },
        color = denim,
    )
    drawCircle(color = skin, radius = unit * 0.3f, center = Offset(cx + unit * 2.75f, baseY - unit * 7.75f))

    drawRoundRect(
        color = denim,
        topLeft = Offset(cx - unit * 1.85f, baseY - unit * 6.2f),
        size = Size(unit * 0.62f, unit * 2.6f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(unit * 0.31f),
    )

    drawCircle(color = skin, radius = unit * 0.72f, center = Offset(cx, baseY - unit * 7.15f))
    drawPath(
        path = Path().apply {
            moveTo(cx - unit * 0.75f, baseY - unit * 7.5f)
            quadraticTo(cx, baseY - unit * 8.35f, cx + unit * 0.75f, baseY - unit * 7.5f)
            quadraticTo(cx, baseY - unit * 7.85f, cx - unit * 0.75f, baseY - unit * 7.5f)
            close()
        },
        color = Color(0xFF23282F),
    )
    drawRoundRect(
        color = Color(0xFF1B1F26),
        topLeft = Offset(cx - unit * 0.62f, baseY - unit * 7.35f),
        size = Size(unit * 1.24f, unit * 0.34f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(unit * 0.14f),
    )
}
