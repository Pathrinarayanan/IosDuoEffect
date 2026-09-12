package com.duomotion.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duomotion.compose.DuoScene
import com.duomotion.compose.rememberDuoMotionState
import com.duomotion.core.config.DuoConfig
import com.duomotion.core.config.DuoDepthConfig
import com.duomotion.core.config.DuoSensorConfig
import com.duomotion.core.config.DuoShineConfig
import com.duomotion.core.config.DuoShineStyle
import com.duomotion.core.config.DuoSmoothingConfig
import com.duomotion.core.config.DuoTransformConfig
import com.duomotion.core.depth.DuoDepthCurve
import com.duomotion.core.depth.DuoDepthModel
import com.duomotion.core.motion.DuoReferenceMode
import com.duomotion.core.motion.DuoTiltResponse
import kotlin.math.roundToInt

/**
 * Live control over every parameter, with the scene reacting as the sliders move.
 *
 * Tuning motion is not something that can be reasoned out on paper — the numbers only mean
 * anything once a hand is moving a real device. This screen exists so that loop takes
 * seconds rather than a rebuild.
 */
@Composable
fun TunerScreen(modifier: Modifier = Modifier) {
    var config by remember { mutableStateOf(DuoConfig.Default) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DemoPalette.Ink, DemoPalette.Void))),
    ) {
        TunerPreview(config = config, modifier = Modifier.fillMaxWidth().height(260.dp))
        TunerControls(
            config = config,
            onConfigChange = { config = it },
            modifier = Modifier.weight(1f),
        )
    }
}

/** The scene under test, plus a readout of what the pipeline is actually producing. */
@Composable
private fun TunerPreview(config: DuoConfig, modifier: Modifier = Modifier) {
    val state = rememberDuoMotionState(config)
    Box(modifier = modifier) {
        DuoScene(modifier = Modifier.fillMaxSize(), config = config) {
            DuoLayer(depth = 0f, bleed = true) { StarField(modifier = Modifier.fillMaxSize(), count = 60) }
            DuoLayer(depth = 1f) { GlowOrb(diameter = 220.dp, alpha = 0.45f) }
            DuoLayer(depth = 4f) { Gem(size = 120.dp) }
            DuoLayer(depth = 8f, bleed = true) { Bokeh(modifier = Modifier.fillMaxSize(), count = 9) }
        }
        Readout(
            state = state,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        )
    }
}

@Composable
private fun Readout(
    state: com.duomotion.compose.DuoMotionState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(DemoPalette.Void.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        // Reading the offset here does recompose this block on every frame. That is the
        // whole point of a diagnostic panel, and it is exactly what the effect modifiers
        // avoid doing.
        MonoLine("offset  ${fmt(state.offset.x)}  ${fmt(state.offset.y)}")
        MonoLine("raw     ${fmt(state.rawOffset.x)}  ${fmt(state.rawOffset.y)}")
        MonoLine("source  ${state.resolvedSource}")
        MonoLine("status  ${state.status}   ${state.frameRate.roundToInt()}fps")
    }
}

@Composable
private fun MonoLine(text: String) {
    Text(
        text = text,
        color = DemoPalette.Cyan,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        lineHeight = 15.sp,
    )
}

private fun fmt(value: Float): String {
    val rounded = (value * 100).roundToInt() / 100f
    return (if (rounded >= 0) "+" else "") + rounded.toString().padEnd(5, '0').take(5)
}

@Composable
private fun TunerControls(
    config: DuoConfig,
    onConfigChange: (DuoConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { SectionTitle("Overall") }
        item {
            Tune("intensity", config.intensity, 0f, 2.5f) {
                onConfigChange(config.copy(intensity = it))
            }
        }
        item {
            Toggle("enabled", config.enabled) { onConfigChange(config.copy(enabled = it)) }
        }

        item { SectionTitle("Sensor") }
        item {
            Tune("max tilt X", config.sensor.maxTiltXDegrees, 3f, 60f, "°") {
                onConfigChange(config.withSensor { copy(maxTiltXDegrees = it) })
            }
        }
        item {
            Tune("max tilt Y", config.sensor.maxTiltYDegrees, 3f, 60f, "°") {
                onConfigChange(config.withSensor { copy(maxTiltYDegrees = it) })
            }
        }
        item {
            Tune("dead band", config.sensor.deadband, 0f, 0.1f) {
                onConfigChange(config.withSensor { copy(deadband = it) })
            }
        }
        item {
            Toggle("invert X", config.sensor.invertX) {
                onConfigChange(config.withSensor { copy(invertX = it) })
            }
        }
        item {
            Toggle("invert Y", config.sensor.invertY) {
                onConfigChange(config.withSensor { copy(invertY = it) })
            }
        }
        item {
            ChipRow(
                label = "tilt response",
                options = listOf("soft knee", "angular", "linear"),
                selected = when (config.sensor.tiltResponse) {
                    is DuoTiltResponse.SoftKnee -> 0
                    DuoTiltResponse.Angular -> 1
                    else -> 2
                },
            ) { index ->
                val response = when (index) {
                    0 -> DuoTiltResponse.SoftKnee()
                    1 -> DuoTiltResponse.Angular
                    else -> DuoTiltResponse.Linear
                }
                onConfigChange(config.withSensor { copy(tiltResponse = response) })
            }
        }
        item {
            ChipRow(
                label = "neutral",
                options = listOf("adaptive", "fixed", "auto", "manual"),
                selected = when (config.sensor.referenceMode) {
                    is DuoReferenceMode.Adaptive -> 0
                    DuoReferenceMode.Fixed -> 1
                    is DuoReferenceMode.AutoRecenter -> 2
                    DuoReferenceMode.Manual -> 3
                },
            ) { index ->
                val mode = when (index) {
                    0 -> DuoReferenceMode.Adaptive()
                    1 -> DuoReferenceMode.Fixed
                    2 -> DuoReferenceMode.AutoRecenter()
                    else -> DuoReferenceMode.Manual
                }
                onConfigChange(config.withSensor { copy(referenceMode = mode) })
            }
        }

        item { SectionTitle("Smoothing") }
        item {
            Tune("spring response", config.smoothing.response, 0.05f, 1.2f, "s") {
                onConfigChange(config.withSmoothing { copy(response = it) })
            }
        }
        item {
            Tune("damping ratio", config.smoothing.dampingRatio, 0.2f, 2.5f) {
                onConfigChange(config.withSmoothing { copy(dampingRatio = it) })
            }
        }
        item {
            Tune("noise cutoff", config.smoothing.minCutoffHz, 0.2f, 6f, "Hz") {
                onConfigChange(config.withSmoothing { copy(minCutoffHz = it) })
            }
        }
        item {
            Tune("tracking beta", config.smoothing.beta, 0f, 4f) {
                onConfigChange(config.withSmoothing { copy(beta = it) })
            }
        }
        item {
            Toggle("adaptive filter", config.smoothing.oneEuroEnabled) {
                onConfigChange(config.withSmoothing { copy(oneEuroEnabled = it) })
            }
        }
        item {
            Toggle("spring", config.smoothing.springEnabled) {
                onConfigChange(config.withSmoothing { copy(springEnabled = it) })
            }
        }
        item {
            Toggle("pause when still", config.smoothing.pauseWhenStill) {
                onConfigChange(config.withSmoothing { copy(pauseWhenStill = it) })
            }
        }

        item { SectionTitle("Transform") }
        item {
            Tune("translation", config.transform.maxTranslationDp, 0f, 60f, "dp") {
                onConfigChange(config.withTransform { copy(maxTranslationDp = it) })
            }
        }
        item {
            Tune("rotation", config.transform.maxRotationDegrees, 0f, 25f, "°") {
                onConfigChange(config.withTransform { copy(maxRotationDegrees = it) })
            }
        }
        item {
            Tune("camera distance", config.transform.cameraDistance, 3f, 40f) {
                onConfigChange(config.withTransform { copy(cameraDistance = it) })
            }
        }
        item {
            Tune("scale", config.transform.maxScale, 0f, 0.2f) {
                onConfigChange(config.withTransform { copy(maxScale = it) })
            }
        }
        item {
            Tune("shadow shift", config.transform.maxShadowShiftDp, 0f, 40f, "dp") {
                onConfigChange(config.withTransform { copy(maxShadowShiftDp = it) })
            }
        }
        item {
            Toggle("parallax", config.transform.enableParallax) {
                onConfigChange(config.withTransform { copy(enableParallax = it) })
            }
        }
        item {
            Toggle("rotation", config.transform.enableRotation) {
                onConfigChange(config.withTransform { copy(enableRotation = it) })
            }
        }
        item {
            Toggle("perspective", config.transform.enablePerspective) {
                onConfigChange(config.withTransform { copy(enablePerspective = it) })
            }
        }
        item {
            Toggle("scale", config.transform.enableScale) {
                onConfigChange(config.withTransform { copy(enableScale = it) })
            }
        }
        item {
            Toggle("alpha", config.transform.enableAlpha) {
                onConfigChange(config.withTransform { copy(enableAlpha = it) })
            }
        }
        item {
            Toggle("edge bleed", config.transform.autoBleed) {
                onConfigChange(config.withTransform { copy(autoBleed = it) })
            }
        }

        item { SectionTitle("Depth") }
        item {
            ChipRow(
                label = "model",
                options = listOf("camera", "curve table"),
                selected = if (config.depth.model is DuoDepthModel.Camera) 0 else 1,
            ) { index ->
                val model = if (index == 0) {
                    DuoDepthModel.Camera()
                } else {
                    DuoDepthModel.Multiplier(DuoDepthCurve.Table.Default)
                }
                onConfigChange(config.copy(depth = config.depth.copy(model = model)))
            }
        }
        item {
            Tune("reference depth", config.depth.referenceDepth, 0.5f, 8f) {
                onConfigChange(config.copy(depth = DuoDepthConfig(config.depth.model, it)))
            }
        }

        item { SectionTitle("Shine") }
        item {
            ChipRow(
                label = "style",
                options = listOf("specular", "sheen", "holographic", "off"),
                selected = when (config.shine.style) {
                    DuoShineStyle.Specular -> 0
                    DuoShineStyle.Sheen -> 1
                    DuoShineStyle.Holographic -> 2
                    DuoShineStyle.None -> 3
                },
            ) { index ->
                val style = DuoShineStyle.entries[index]
                onConfigChange(config.withShine { copy(style = style) })
            }
        }
        item {
            Tune("shine intensity", config.shine.intensity, 0f, 1f) {
                onConfigChange(config.withShine { copy(intensity = it) })
            }
        }
        item {
            Tune("band width", config.shine.bandWidth, 0.1f, 1.5f) {
                onConfigChange(config.withShine { copy(bandWidth = it) })
            }
        }
        item { Box(Modifier.height(24.dp)) }
    }
}

private inline fun DuoConfig.withSensor(block: DuoSensorConfig.() -> DuoSensorConfig) =
    copy(sensor = sensor.block())

private inline fun DuoConfig.withSmoothing(block: DuoSmoothingConfig.() -> DuoSmoothingConfig) =
    copy(smoothing = smoothing.block())

private inline fun DuoConfig.withTransform(block: DuoTransformConfig.() -> DuoTransformConfig) =
    copy(transform = transform.block())

private inline fun DuoConfig.withShine(block: DuoShineConfig.() -> DuoShineConfig) =
    copy(shine = shine.block())

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        color = DemoPalette.Gold,
        fontSize = 11.sp,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
    )
}

@Composable
private fun Tune(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    unit: String = "",
    onChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, color = DemoPalette.Muted, fontSize = 13.sp)
            Text(
                text = "${(value * 1000).roundToInt() / 1000f}$unit",
                color = DemoPalette.Paper,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        Slider(
            value = value.coerceIn(min, max),
            onValueChange = onChange,
            valueRange = min..max,
            colors = SliderDefaults.colors(
                thumbColor = DemoPalette.Cyan,
                activeTrackColor = DemoPalette.Violet,
                inactiveTrackColor = DemoPalette.Indigo,
            ),
        )
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = DemoPalette.Muted, fontSize = 13.sp)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DemoPalette.Paper,
                checkedTrackColor = DemoPalette.Violet,
            ),
        )
    }
}

@Composable
private fun ChipRow(
    label: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(label, color = DemoPalette.Muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { index, option ->
                FilterChip(
                    selected = index == selected,
                    onClick = { onSelect(index) },
                    label = { Text(option, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = DemoPalette.Muted,
                        selectedContainerColor = DemoPalette.Violet,
                        selectedLabelColor = DemoPalette.Paper,
                    ),
                )
            }
        }
    }
}
