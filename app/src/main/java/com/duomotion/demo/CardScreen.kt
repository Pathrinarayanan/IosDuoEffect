package com.duomotion.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duomotion.compose.duoEffect
import com.duomotion.compose.duoShine
import com.duomotion.core.config.DuoConfig
import com.duomotion.core.config.DuoShineConfig
import com.duomotion.core.config.DuoShineStyle
import com.duomotion.core.config.DuoTransformConfig

/**
 * A single tilt-reactive card, the Wallet-style case.
 *
 * Everything here comes from two modifiers on one Box: `duoEffect` turns it in space and
 * `duoShine` moves the light across it.
 */
@Composable
fun CardScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DemoPalette.Ink, DemoPalette.Void))),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .aspectRatio(1.586f)
                .duoEffect(config = CardConfig)
                .clip(CardShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF23133F), Color(0xFF0E1B4A), Color(0xFF141133)),
                    ),
                )
                .duoShine(config = CardConfig, shape = CardShape),
        ) {
            CardFace()
        }
    }
}

@Composable
private fun CardFace() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(DemoPalette.Gold, DemoPalette.Rose))),
            )
            Spacer(Modifier.size(12.dp))
            Text(
                text = "DUOMOTION",
                color = DemoPalette.Paper.copy(alpha = 0.92f),
                fontSize = 13.sp,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "4829  1174  0093  2210",
                color = DemoPalette.Paper,
                fontSize = 19.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Light,
            )
            Text(
                text = "MOTION SDK",
                color = DemoPalette.Muted,
                fontSize = 11.sp,
                letterSpacing = 2.sp,
            )
        }
    }
}

private val CardShape = RoundedCornerShape(22.dp)

/**
 * Tighter travel and a stronger turn than the full-screen preset: a card is a small, held
 * object, so it should feel like it is being turned in the hand rather than sliding.
 */
private val CardConfig = DuoConfig(
    intensity = 1f,
    transform = DuoTransformConfig(
        maxTranslationDp = 8f,
        maxRotationDegrees = 10f,
        cameraDistance = 10f,
        enableScale = true,
        maxScale = 0.025f,
        maxShadowShiftDp = 14f,
    ),
    shine = DuoShineConfig(
        style = DuoShineStyle.Holographic,
        intensity = 0.5f,
        bandWidth = 0.5f,
        travel = 0.9f,
    ),
)
