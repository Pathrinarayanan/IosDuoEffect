package com.duomotion.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import kotlin.math.sin
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duomotion.compose.duoFold
import com.duomotion.compose.isDuoFoldSupported
import com.duomotion.compose.rememberDuoMotionState
import com.duomotion.core.config.DuoConfig
import com.duomotion.core.config.DuoFoldConfig
import kotlin.math.roundToInt

/**
 * The folding-glass effect over a realistic screen.
 *
 * The content is deliberately ordinary — a header, a hero card, a list — because the whole
 * illusion depends on recognising it as a normal interface that has stopped moving with
 * the device.
 */
@Composable
fun FoldScreen(modifier: Modifier = Modifier) {
    var drive by remember { mutableStateOf(FoldDrive.Auto) }
    var manualTilt by remember { mutableFloatStateOf(24f) }
    var autoTilt by remember { mutableFloatStateOf(0f) }
    var eyeDistance by remember { mutableFloatStateOf(450f) }
    var blurSpread by remember { mutableFloatStateOf(0.12f) }
    var darkening by remember { mutableFloatStateOf(0.015f) }

    val config = DuoConfig(
        fold = DuoFoldConfig(
            eyeDistanceMillimetres = eyeDistance,
            blurSpread = blurSpread,
            darkening = darkening,
        ),
    )
    val state = rememberDuoMotionState(config)

    // A slow sweep so the effect reads immediately, without needing a hand on the device.
    LaunchedEffect(drive) {
        if (drive != FoldDrive.Auto) return@LaunchedEffect
        val startNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - startNanos) / 1_000_000_000.0
            autoTilt = (sin(seconds * AUTO_SWEEP_RATE) * AUTO_SWEEP_DEGREES).toFloat()
        }
    }

    val drivenTilt = when (drive) {
        FoldDrive.Sensor -> null
        FoldDrive.Manual -> manualTilt
        FoldDrive.Auto -> autoTilt
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .duoFold(config = config, tiltDegrees = drivenTilt),
        ) {
            FoldedContent()
        }

        FoldControls(
            drive = drive,
            onDriveChange = { drive = it },
            manualTilt = manualTilt,
            onManualTiltChange = { manualTilt = it },
            shownTilt = drivenTilt ?: state.tiltDegreesX,
            eyeDistance = eyeDistance,
            onEyeDistanceChange = { eyeDistance = it },
            blurSpread = blurSpread,
            onBlurSpreadChange = { blurSpread = it },
            darkening = darkening,
            onDarkeningChange = { darkening = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 96.dp),
        )
    }
}

/** An everyday interface, drawn entirely in Compose so the layer captures cleanly. */
@Composable
private fun FoldedContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF14152B), Color(0xFF08090F))))
            .statusBarsPadding()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Good evening", color = DemoPalette.Muted, fontSize = 13.sp)
                Text(
                    "Library",
                    color = DemoPalette.Paper,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(DemoPalette.Cyan, DemoPalette.Violet))),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        listOf(DemoPalette.Violet, Color(0xFF2C3BAF), DemoPalette.Cyan),
                    ),
                ),
        ) {
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(20.dp),
            ) {
                Text("FEATURED", color = Color.White.copy(0.75f), fontSize = 11.sp, letterSpacing = 2.sp)
                Text(
                    "Nocturne in E flat",
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Text(
            "Recently played",
            color = DemoPalette.Paper,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )

        listOf(
            Triple("Weightless", "Marconi Union", DemoPalette.Rose),
            Triple("Avril 14th", "Aphex Twin", DemoPalette.Gold),
            Triple("An Ending", "Brian Eno", DemoPalette.Cyan),
            Triple("Clair de Lune", "Debussy", DemoPalette.Violet),
        ).forEach { (title, artist, accent) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.85f)),
                )
                Column {
                    Text(title, color = DemoPalette.Paper, fontSize = 15.sp)
                    Text(artist, color = DemoPalette.Muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun FoldControls(
    drive: FoldDrive,
    onDriveChange: (FoldDrive) -> Unit,
    manualTilt: Float,
    onManualTiltChange: (Float) -> Unit,
    shownTilt: Float,
    eyeDistance: Float,
    onEyeDistanceChange: (Float) -> Unit,
    blurSpread: Float,
    onBlurSpreadChange: (Float) -> Unit,
    darkening: Float,
    onDarkeningChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isDuoFoldSupported) {
                    "tilt ${shownTilt.roundToInt()}°"
                } else {
                    "needs Android 13+"
                },
                color = DemoPalette.Cyan,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FoldDrive.entries.forEach { option ->
                    FilterChip(
                        selected = option == drive,
                        onClick = { onDriveChange(option) },
                        label = { Text(option.name.lowercase(), fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            labelColor = DemoPalette.Muted,
                            selectedContainerColor = DemoPalette.Violet,
                            selectedLabelColor = DemoPalette.Paper,
                        ),
                    )
                }
            }
        }
        if (drive == FoldDrive.Manual) {
            FoldSlider("angle", manualTilt, -45f, 45f, onManualTiltChange)
        }
        FoldSlider("eye distance", eyeDistance, 150f, 900f, onEyeDistanceChange)
        FoldSlider("blur spread", blurSpread, 0f, 0.6f, onBlurSpreadChange)
        FoldSlider("darkening", darkening, 0f, 0.06f, onDarkeningChange)
    }
}

@Composable
private fun FoldSlider(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    onChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            label,
            color = DemoPalette.Muted,
            fontSize = 11.sp,
            modifier = Modifier.width(84.dp),
        )
        Slider(
            value = value.coerceIn(min, max),
            onValueChange = onChange,
            valueRange = min..max,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = DemoPalette.Cyan,
                activeTrackColor = DemoPalette.Violet,
                inactiveTrackColor = DemoPalette.Indigo,
            ),
        )
    }
}

/** Degrees either side of flat that the auto sweep travels. */
private const val AUTO_SWEEP_DEGREES = 32.0

/** Radians per second of the auto sweep — slow enough to read the geometry. */
private const val AUTO_SWEEP_RATE = 0.9
