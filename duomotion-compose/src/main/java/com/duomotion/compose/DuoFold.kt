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
 * Folds the wrapped content as though you were looking at it through a hinged sheet of
 * frosted glass.
 *
 * The interface stays on a fixed plane in space while the screen swings open around one
 * edge. Every pixel is traced from your eye, through the glass, onto that plane — so the
 * content does not move with the device, the glass moves over it, blurring and darkening
 * wherever the two have pulled apart.
 *
 * ```
 * Box(modifier = Modifier.duoFold()) {
 *     HomeScreen()
 * }
 * ```
 *
 * Everything inside must be Compose-drawn — text, images, canvas — because the subtree is
 * rasterised into a layer and handed to the shader as a texture. An `AndroidView` or a
 * video surface will not be captured.
 *
 * Requires programmable shaders, so this is a no-op below API 33 and the content renders
 * normally. Check [isDuoFoldSupported] if you want to offer something else there.
 *
 * @param tiltDegrees overrides the live sensor tilt. Useful for a slider, a scripted
 *   opening animation, or an emulator with no rotation sensor.
 */
@Composable
public fun Modifier.duoFold(
    config: DuoConfig = LocalDuoConfig.current,
    tiltDegrees: Float? = null,
): Modifier {
    if (!isDuoFoldSupported) return this

    val context = LocalContext.current
    val scene = LocalDuoMotion.current
    val state = scene ?: rememberDuoMotionState(config)
    val fold = config.fold

    // Compiling AGSL costs real time, so the shader is built once and only its uniforms
    // change per frame. Rebuilding it every frame, as is often done, puts a compile on the
    // critical path of the thing you are trying to keep smooth.
    val shader = remember {
        runCatching {
            RuntimeShader(
                context.resources.openRawResource(R.raw.duo_fold)
                    .bufferedReader()
                    .use { it.readText() },
            )
        }.onFailure { Log.e(TAG, "duo_fold.agsl failed to compile", it) }.getOrNull()
    } ?: return this

    // The reference density the darkening curve was authored against. Blur radius is
    // measured in real device pixels, so without this a dense panel darkens several times
    // too fast and crushes to black.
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
        // The hinge follows the tilt direction rather than being pinned to one edge, so
        // the fold opens away from whichever way you turned the device.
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

/** Whether this device can render [duoFold]. Programmable shaders arrived in API 33. */
public val isDuoFoldSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

private const val TAG = "DuoFold"
private const val CONTENT_UNIFORM = "content"
private const val MM_PER_INCH = 25.4f

/** Density the darkening curve was authored against, matching the original panels. */
private const val REFERENCE_PX_PER_MM = 6f

/** Below this the fold is sub-pixel, so the shader is skipped entirely. */
private const val MIN_VISIBLE_DEGREES = 0.05f
