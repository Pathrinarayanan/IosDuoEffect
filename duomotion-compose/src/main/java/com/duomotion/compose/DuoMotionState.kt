package com.duomotion.compose

import android.content.Context
import android.database.ContentObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.duomotion.core.config.DuoConfig
import com.duomotion.core.math.Quaternion
import com.duomotion.core.motion.DuoMotionPipeline
import com.duomotion.core.motion.DuoMotionSource
import com.duomotion.core.motion.DuoMotionStatus
import com.duomotion.core.platform.DuoAccessibility
import com.duomotion.core.platform.DuoDisplay
import com.duomotion.core.sensor.DuoAttitudeSink
import com.duomotion.core.sensor.DuoSensorHub
import kotlinx.coroutines.channels.Channel

@Stable
class DuoMotionState internal constructor(
    config: DuoConfig,
) : DuoAttitudeSink {

    internal val pipeline: DuoMotionPipeline = DuoMotionPipeline(config)

    var status: DuoMotionStatus by mutableStateOf(DuoMotionStatus.Paused)
        internal set

    var resolvedSource: DuoMotionSource by mutableStateOf(DuoMotionSource.None)
        internal set

    private val tiltXState = mutableFloatStateOf(0f)
    private val tiltYState = mutableFloatStateOf(0f)

    val tiltDegreesX: Float get() = tiltXState.floatValue
    val tiltDegreesY: Float get() = tiltYState.floatValue

    var config: DuoConfig = config
        set(value) {
            field = value
            pipeline.config = value
        }

    private val wakeSignal = Channel<Unit>(Channel.CONFLATED)
    private val lastWakeAttitude = Quaternion()
    private var hasWakeAttitude = false
    private val incomingAttitude = Quaternion()

    fun recenter() = pipeline.recenter()

    override fun onAttitude(w: Float, x: Float, y: Float, z: Float) {
        pipeline.submitAttitude(w, x, y, z)
        synchronized(incomingAttitude) {
            incomingAttitude.set(w, x, y, z)
            val moved = !hasWakeAttitude ||
                lastWakeAttitude.angleTo(incomingAttitude) > WAKE_THRESHOLD_RADIANS
            if (moved) {
                lastWakeAttitude.setFrom(incomingAttitude)
                hasWakeAttitude = true
                wakeSignal.trySend(Unit)
            }
        }
    }

    override fun onAngularRate(x: Float, y: Float, z: Float) {
        pipeline.submitAngularRate(x, y, z)
    }

    internal suspend fun awaitMotion() {
        wakeSignal.receive()
    }

    internal fun advance(dtSeconds: Float, quarterTurns: Int): Boolean {
        val moving = pipeline.advance(dtSeconds, quarterTurns)
        tiltXState.floatValue = pipeline.tiltDegreesX
        tiltYState.floatValue = pipeline.tiltDegreesY
        return moving
    }

    internal fun resetMotion() {
        pipeline.reset()
        tiltXState.floatValue = 0f
        tiltYState.floatValue = 0f
        hasWakeAttitude = false
    }

    private companion object {
        const val WAKE_THRESHOLD_RADIANS = 0.0017f
    }
}

@Composable
fun rememberDuoMotionState(config: DuoConfig = DuoConfig.Default): DuoMotionState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember { DuoMotionState(config) }
    state.config = config

    val reduceMotion = rememberReduceMotionEnabled(config.accessibility.respectSystemReduceMotion)
    val effectiveEnabled = config.enabled &&
        (!reduceMotion || config.accessibility.reducedIntensity > 0f)

    LaunchedEffect(state, effectiveEnabled, config.sensor.source, config.sensor.samplingHz) {
        if (!effectiveEnabled) {
            state.status =
                if (reduceMotion) DuoMotionStatus.ReducedMotion else DuoMotionStatus.Disabled
            state.resetMotion()
            return@LaunchedEffect
        }

        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val token = DuoSensorHub.acquire(
                context = context,
                source = config.sensor.source,
                samplingHz = config.sensor.samplingHz,
                sink = state,
            )
            state.resolvedSource = token.resolvedSource
            if (!token.isAvailable) {
                state.status = DuoMotionStatus.Unsupported
                state.resetMotion()
                DuoSensorHub.release(token)
                return@repeatOnLifecycle
            }

            state.status = DuoMotionStatus.Active
            if (config.sensor.recenterOnResume) state.resetMotion()

            try {
                runFrameLoop(state, context)
            } finally {
                DuoSensorHub.release(token)
                state.status = DuoMotionStatus.Paused
            }
        }
    }
    return state
}

private suspend fun runFrameLoop(state: DuoMotionState, context: Context) {
    var lastFrameNanos = 0L

    while (true) {
        val now = withFrameNanos { it }
        val dt = if (lastFrameNanos == 0L) {
            DEFAULT_FRAME_SECONDS
        } else {
            (now - lastFrameNanos) * NANOS_TO_SECONDS
        }
        lastFrameNanos = now

        val moving = state.advance(dt, DuoDisplay.quarterTurns(context))

        if (!moving && state.config.smoothing.pauseWhenStill) {
            state.awaitMotion()
            lastFrameNanos = 0L
        }
    }
}

@Composable
private fun rememberReduceMotionEnabled(respect: Boolean): Boolean {
    if (!respect) return false
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(DuoAccessibility.isReduceMotionEnabled(context)) }

    DisposableEffect(context) {
        val resolver = context.applicationContext.contentResolver
        val uri = DuoAccessibility.reduceMotionSettingUri()
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                enabled = DuoAccessibility.isReduceMotionEnabled(context)
            }
        }
        if (uri != null) {
            runCatching { resolver.registerContentObserver(uri, false, observer) }
        }
        onDispose { runCatching { resolver.unregisterContentObserver(observer) } }
    }
    return enabled
}

private const val NANOS_TO_SECONDS = 1e-9f
private const val DEFAULT_FRAME_SECONDS = 1f / 60f
