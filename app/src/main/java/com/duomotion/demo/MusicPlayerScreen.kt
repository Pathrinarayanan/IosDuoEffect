package com.duomotion.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import kotlin.math.sin

/**
 * A light-theme music player under the folding-glass effect.
 *
 * Light is the harder case and the better demonstration: on a dark interface the fold's
 * shading hides in the background, whereas here the shadow across the far side of the
 * glass is plainly visible, and the whole thing has to hold together as a real screen.
 */
@Composable
fun MusicPlayerScreen(modifier: Modifier = Modifier) {
    var drive by remember { mutableStateOf(FoldDrive.Auto) }
    var manualTilt by remember { mutableFloatStateOf(22f) }
    var autoTilt by remember { mutableFloatStateOf(0f) }
    var progress by remember { mutableFloatStateOf(0.34f) }

    val config = remember {
        DuoConfig(
            fold = DuoFoldConfig(
                eyeDistanceMillimetres = 480f,
                blurSpread = 0.1f,
                darkening = 0.013f,
                maxBlurRadiusPx = 22f,
                // Warm paper rather than black, so the space past the fold reads as the
                // page continuing rather than as a hole in the screen.
                voidColorRgb = MusicPalette.VoidRgb,
            ),
        )
    }
    val state = rememberDuoMotionState(config)

    LaunchedEffect(drive) {
        if (drive != FoldDrive.Auto) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - start) / 1_000_000_000.0
            autoTilt = (sin(seconds * 0.85) * 30.0).toFloat()
        }
    }

    // A slowly advancing playhead, so the screen looks alive rather than posed.
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            progress = (((now - start) / 1_000_000_000.0 / TRACK_SECONDS) % 1.0).toFloat()
        }
    }

    val tilt = when (drive) {
        FoldDrive.Sensor -> null
        FoldDrive.Manual -> manualTilt
        FoldDrive.Auto -> autoTilt
    }

    Box(modifier = modifier.fillMaxSize().background(Color(MusicPalette.VoidRgb or (0xFF shl 24)))) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .duoFold(config = config, tiltDegrees = tilt),
        ) {
            PlayerContent(progress = progress)
        }

        DriveBar(
            drive = drive,
            onDriveChange = { drive = it },
            manualTilt = manualTilt,
            onManualTiltChange = { manualTilt = it },
            shownTilt = tilt ?: state.tiltDegreesX,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun PlayerContent(progress: Float) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(MusicPalette.Paper, Color(0xFFF3ECE3))),
            )
            .statusBarsPadding()
            .padding(horizontal = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(46.dp))

        Text(
            text = "NOW PLAYING",
            color = MusicPalette.Subtle,
            fontSize = 11.sp,
            letterSpacing = 3.sp,
            fontWeight = FontWeight.Medium,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(POSTER_ASPECT)
                .shadow(26.dp, RoundedCornerShape(26.dp), clip = false)
                .clip(RoundedCornerShape(26.dp)),
        ) {
            AlbumArt()
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "Jana Nayagan",
                color = MusicPalette.Ink,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            )
            Text(
                text = "Anirudh Ravichander · Title Track",
                color = MusicPalette.Subtle,
                fontSize = 14.sp,
            )
        }

        Scrubber(progress = progress)
        TransportRow()
        UpNext()
    }
}

@Composable
private fun Scrubber(progress: Float) {
    val elapsed = (TRACK_SECONDS * progress).roundToInt()
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(MusicPalette.Hairline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(MusicPalette.Denim, MusicPalette.Signal),
                        ),
                    ),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TimeLabel(elapsed)
            TimeLabel(TRACK_SECONDS.toInt() - elapsed, prefix = "-")
        }
    }
}

@Composable
private fun TimeLabel(seconds: Int, prefix: String = "") {
    val safe = seconds.coerceAtLeast(0)
    Text(
        text = "$prefix${safe / 60}:${(safe % 60).toString().padStart(2, '0')}",
        color = MusicPalette.Subtle,
        fontSize = 12.sp,
        fontFamily = FontFamily.Monospace,
    )
}

@Composable
private fun TransportRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphButton(Glyph.Shuffle, size = 44.dp)
        GlyphButton(Glyph.Previous, size = 52.dp)
        Box(
            modifier = Modifier
                .size(70.dp)
                .shadow(14.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(MusicPalette.DenimDeep, MusicPalette.Signal)),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Glyph.Pause.Draw(color = Color.White, size = 26.dp)
        }
        GlyphButton(Glyph.Next, size = 52.dp)
        GlyphButton(Glyph.Repeat, size = 44.dp)
    }
}

@Composable
private fun GlyphButton(glyph: Glyph, size: androidx.compose.ui.unit.Dp) {
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        glyph.Draw(color = MusicPalette.Ink.copy(alpha = 0.78f), size = size * 0.46f)
    }
}

@Composable
private fun UpNext() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Up next",
            color = MusicPalette.Ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        listOf(
            Triple("Vettaiyan Theme", "3:58", MusicPalette.Denim),
            Triple("Pathala Pathala", "4:12", MusicPalette.DenimDeep),
        ).forEach { (title, duration, accent) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MusicPalette.Surface)
                    .clickable {}
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(listOf(accent, MusicPalette.Signal)),
                        ),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = MusicPalette.Ink, fontSize = 14.sp)
                    Text("Anirudh Ravichander", color = MusicPalette.Subtle, fontSize = 12.sp)
                }
                Text(
                    duration,
                    color = MusicPalette.Subtle,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun DriveBar(
    drive: FoldDrive,
    onDriveChange: (FoldDrive) -> Unit,
    manualTilt: Float,
    onManualTiltChange: (Float) -> Unit,
    shownTilt: Float,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MusicPalette.Surface.copy(alpha = 0.9f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (isDuoFoldSupported) "${shownTilt.roundToInt()}°" else "needs 13+",
            color = MusicPalette.Signal,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(52.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            FoldDrive.entries.forEach { option ->
                FilterChip(
                    selected = option == drive,
                    onClick = { onDriveChange(option) },
                    label = { Text(option.name.lowercase(), fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = MusicPalette.Subtle,
                        selectedContainerColor = MusicPalette.DenimDeep,
                        selectedLabelColor = Color.White,
                    ),
                )
            }
        }
    }
    if (drive == FoldDrive.Manual) {
        Box(modifier = Modifier.fillMaxWidth().padding(top = 52.dp)) {
            androidx.compose.material3.Slider(
                value = manualTilt.coerceIn(-45f, 45f),
                onValueChange = onManualTiltChange,
                valueRange = -45f..45f,
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = MusicPalette.Signal,
                    activeTrackColor = MusicPalette.DenimDeep,
                    inactiveTrackColor = MusicPalette.Hairline,
                ),
            )
        }
    }
}

private const val TRACK_SECONDS = 268.0

/** Width over height of the cover slot — near a one-sheet, so posters are barely cropped. */
private const val POSTER_ASPECT = 0.78f
