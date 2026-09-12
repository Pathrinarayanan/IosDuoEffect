package com.duomotion.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duomotion.compose.DuoScene
import com.duomotion.compose.duoShine
import com.duomotion.core.config.DuoConfig
import com.duomotion.core.config.DuoDepthConfig
import com.duomotion.core.config.DuoShineConfig
import com.duomotion.core.config.DuoTransformConfig
import com.duomotion.core.depth.DuoDepthModel

/**
 * The layered scene: six elements at six depths, driven by one motion source.
 *
 * The point of the arrangement is that no single element does anything dramatic. The depth
 * comes from the differences between them — the star field barely drifting while the motes
 * in front lead, and the gem turning between the two.
 */
@Composable
fun ShowcaseScreen(modifier: Modifier = Modifier) {
    DuoScene(
        modifier = modifier.fillMaxSize(),
        config = ShowcaseConfig,
    ) {
        // Furthest back, and bled outward so tilting never drags its edge into frame.
        DuoLayer(depth = 0f, bleed = true) {
            StarField(modifier = Modifier.fillMaxSize())
        }

        DuoLayer(depth = 1f) {
            GlowOrb(color = DemoPalette.Violet, diameter = 360.dp, alpha = 0.5f)
        }

        DuoLayer(depth = 2f, modifier = Modifier.padding(bottom = 210.dp)) {
            GlowOrb(color = DemoPalette.Cyan, diameter = 220.dp, alpha = 0.32f)
        }

        DuoLayer(depth = 4f) {
            Gem(size = 200.dp)
        }

        // The highlight rides in front of the gem and leads it slightly, so the light
        // looks like it belongs to the room rather than to the object.
        DuoLayer(depth = 6f) {
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .duoShine(config = ShowcaseConfig, shape = CircleShape, depth = 6f),
            )
        }

        DuoLayer(depth = 2.5f, modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 96.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "DuoMotion",
                    color = DemoPalette.Paper,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 6.sp,
                )
                Text(
                    text = "Tilt your phone",
                    color = DemoPalette.Muted,
                    fontSize = 14.sp,
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        DuoLayer(depth = 8f, bleed = true) {
            Bokeh(modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * A wide depth range so the difference between front and back layers is unmistakable, with
 * the rotation kept small — past a few degrees the eye stops reading perspective and starts
 * reading "the screen is rotating".
 */
private val ShowcaseConfig = DuoConfig(
    intensity = 1f,
    transform = DuoTransformConfig(
        maxTranslationDp = 16f,
        maxRotationDegrees = 5f,
        cameraDistance = 16f,
        enableScale = true,
        maxScale = 0.02f,
    ),
    depth = DuoDepthConfig(model = DuoDepthModel.Camera(), referenceDepth = 3f),
    shine = DuoShineConfig(intensity = 0.4f, bandWidth = 0.7f, travel = 0.7f),
)
