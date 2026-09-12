package com.duomotion.compose

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.duomotion.core.config.DuoConfig
import com.duomotion.core.config.DuoFoldHinge
import kotlin.math.abs

/**
 * Folding-glass effect. Needs API 33+ (no-op below that).
 * Content must be Compose-drawn — AndroidView / video won't be captured.
 *
 * ```
 * Box(Modifier = Modifier.duoFold()) { HomeScreen() }
 * ```
 */
@Composable
fun Modifier.duoFold(
    config: DuoConfig = DuoConfig.Default,
    tiltDegrees: Float? = null,
    state: DuoMotionState = rememberDuoMotionState(config),
): Modifier {
    if (!isDuoFoldSupported) return this

    val context = LocalContext.current
    val fold = config.fold

    val shader = remember {
        runCatching {
            RuntimeShader(
                context.resources.openRawResource(R.raw.duo_fold)
                    .bufferedReader()
                    .use { it.readText() },
            )
        }.onFailure { Log.e(TAG, "duo_fold.agsl compile failed", it) }.getOrNull()
    } ?: return this

    val pixelsPerMm = remember(fold.pixelsPerMillimetre) {
        if (fold.pixelsPerMillimetre > 0f) {
            fold.pixelsPerMillimetre
        } else {
            val xdpi = context.resources.displayMetrics.xdpi
            if (xdpi.isFinite() && xdpi > 0f) xdpi / MM_PER_INCH else REFERENCE_PX_PER_MM
        }
    }

    return this.graphicsLayer {
        val tilt = tiltDegrees ?: when (fold.hinge) {
            DuoFoldHinge.Vertical -> state.tiltDegreesX
            DuoFoldHinge.Horizontal -> state.tiltDegreesY
        }
        val clamped = tilt.coerceIn(-fold.maxTiltDegrees, fold.maxTiltDegrees)

        if (size.width <= 1f || size.height <= 1f || abs(clamped) < MIN_VISIBLE_DEGREES) {
            renderEffect = null
            return@graphicsLayer
        }

        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("tiltDegrees", clamped)
        shader.setFloatUniform("eyeDistancePx", fold.eyeDistanceMillimetres * pixelsPerMm)
        shader.setFloatUniform("hingeSide", if (clamped >= 0f) 1f else -1f)
        shader.setFloatUniform("blurSpread", fold.blurSpread)
        shader.setFloatUniform(
            "darkening",
            fold.darkening * REFERENCE_PX_PER_MM / pixelsPerMm,
        )
        shader.setFloatUniform("maxTaps", fold.maxBlurTaps.coerceIn(4, 32).toFloat())
        shader.setFloatUniform("maxBlurRadius", fold.maxBlurRadiusPx.coerceAtLeast(0f))
        shader.setFloatUniform("maxDarken", fold.maxDarken.coerceIn(0f, 1f))
        val void = fold.voidColorRgb
        shader.setFloatUniform(
            "voidColor",
            ((void shr 16) and 0xFF) / 255f,
            ((void shr 8) and 0xFF) / 255f,
            (void and 0xFF) / 255f,
        )
        shader.setFloatUniform(
            "verticalHinge",
            if (fold.hinge == DuoFoldHinge.Vertical) 1f else 0f,
        )

        renderEffect = runCatching {
            RenderEffect.createRuntimeShaderEffect(shader, CONTENT_UNIFORM).asComposeRenderEffect()
        }.onFailure { Log.e(TAG, "render effect failed", it) }.getOrNull()
        clip = true
    }
}

val isDuoFoldSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

private const val TAG = "DuoFold"
private const val CONTENT_UNIFORM = "content"
private const val MM_PER_INCH = 25.4f
private const val REFERENCE_PX_PER_MM = 6f
private const val MIN_VISIBLE_DEGREES = 0.05f
