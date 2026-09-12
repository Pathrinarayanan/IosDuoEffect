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
import com.duomotion.core.motion.DuoViewerOffset
import com.duomotion.core.platform.DuoAccessibility
import com.duomotion.core.platform.DuoDisplay
import com.duomotion.core.sensor.DuoAttitudeSink
import com.duomotion.core.sensor.DuoSensorHub
import kotlinx.coroutines.channels.Channel

/**
 * Holds the live motion for a screen, a scene, or a single component.
 *
 * The offset is exposed through snapshot state that is only ever read inside a
 * `graphicsLayer` block. Compose then treats a change as a draw-phase invalidation, so
 * moving the device repaints without recomposing or re-measuring anything — which is the
 * difference between an effect that is free and one that shows up in a profile.
 */
@Stable
public class DuoMotionState internal constructor(
    config: DuoConfig,
) : DuoAttitudeSink {
    internal val pipeline: DuoMotionPipeline = DuoMotionPipeline(config)

    private val offsetXState = mutableFloatStateOf(0f)
    private val offsetYState = mutableFloatStateOf(0f)

    /** Why the effect is or is not currently running. */
    public var status: DuoMotionStatus by mutableStateOf(DuoMotionStatus.Paused)
        internal set

    /** The sensor actually selected on this device. */
    public var resolvedSource: DuoMotionSource by mutableStateOf(DuoMotionSource.None)
        internal set

    /** Frames per second of the driving loop. Updated about once a second, for diagnostics. */
    public var frameRate: Float by mutableStateOf(0f)
        internal set

    /**
     * The current viewer offset.
     *
     * Reading `x` or `y` registers a snapshot read, so do it inside a `graphicsLayer` or
     * `draw` block rather than in composition, or every movement will recompose.
     */
    public val offset: DuoViewerOffset = object : DuoViewerOffset {
        override val x: Float get() = offsetXState.floatValue
        override val y: Float get() = offsetYState.floatValue
    }

    /** Unsmoothed horizontal tilt, for tuning displays. Also a snapshot read. */
    public val rawOffset: DuoViewerOffset = object : DuoViewerOffset {
        override val x: Float get() = rawXState.floatValue
        override val y: Float get() = rawYState.floatValue
    }

    private val rawXState = mutableFloatStateOf(0f)
    private val rawYState = mutableFloatStateOf(0f)
    private val tiltXState = mutableFloatStateOf(0f)
    private val tiltYState = mutableFloatStateOf(0f)

    /**
     * Smoothed left/right tilt in degrees, signed. A snapshot read, like [offset].
     *
     * Effects that model real geometry — the fold, most obviously — need the actual angle
     * rather than a normalized offset, because the physics depends on how far the surface
     * really moved.
     */
    public val tiltDegreesX: Float get() = tiltXState.floatValue

    /** Smoothed forward/back tilt in degrees, signed. */
    public val tiltDegreesY: Float get() = tiltYState.floatValue

    /** Live configuration. Assigning a new value takes effect on the next frame. */
    public var config: DuoConfig = config
        set(value) {
            field = value
            pipeline.config = value
        }

    // Conflated: only the fact that something moved matters, never how many times.
    private val wakeSignal = Channel<Unit>(Channel.CONFLATED)
    private val lastWakeAttitude = Quaternion()
    private var hasWakeAttitude = false
    private val incomingAttitude = Quaternion()

    /** Makes however the device is being held right now the new neutral. */
    public fun recenter(): Unit = pipeline.recenter()

    override fun onAttitude(w: Float, x: Float, y: Float, z: Float) {
        pipeline.submitAttitude(w, x, y, z)
        // Only wake a paused frame loop for movement large enough to be worth a frame.
        // Sensors keep reporting at full rate while the device is perfectly still.
        synchronized(incomingAttitude) {
            incomingAttitude.set(w, x, y, z)
            val moved = !hasWakeAttitude || lastWakeAttitude.angleTo(incomingAttitude) > WAKE_THRESHOLD_RADIANS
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
        offsetXState.floatValue = pipeline.offset.x
        offsetYState.floatValue = pipeline.offset.y
        rawXState.floatValue = pipeline.rawX
        rawYState.floatValue = pipeline.rawY
        tiltXState.floatValue = pipeline.tiltDegreesX
        tiltYState.floatValue = pipeline.tiltDegreesY
        return moving
    }

    internal fun resetMotion() {
        pipeline.reset()
        offsetXState.floatValue = 0f
        offsetYState.floatValue = 0f
        rawXState.floatValue = 0f
        rawYState.floatValue = 0f
        tiltXState.floatValue = 0f
        tiltYState.floatValue = 0f
        hasWakeAttitude = false
    }

    private companion object {
        /** About a tenth of a degree: below this, nothing on screen would move. */
        const val WAKE_THRESHOLD_RADIANS = 0.0017f
    }
}

/**
 * Creates a motion state bound to the current lifecycle.
 *
 * Sensors start when the UI becomes visible and stop when it does not, so a backgrounded
 * screen costs nothing. Most callers never touch this directly — [DuoEffect] and
 * [DuoScene] set one up for you.
 */
@Composable
public fun rememberDuoMotionState(config: DuoConfig = DuoConfig.Default): DuoMotionState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember { DuoMotionState(config) }

    // Re-read on every composition so a live config change reaches the pipeline.
    state.config = config

    val reduceMotion = rememberReduceMotionEnabled(config.accessibility.respectSystemReduceMotion)
    val effectiveEnabled = config.enabled &&
        (!reduceMotion || config.accessibility.reducedIntensity > 0f)

    LaunchedEffect(state, effectiveEnabled, config.sensor.source, config.sensor.samplingHz) {
        if (!effectiveEnabled) {
            state.status = if (reduceMotion) DuoMotionStatus.ReducedMotion else DuoMotionStatus.Disabled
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
                // No usable sensor. Everything downstream stays neutral and the wrapped
                // content renders exactly as it would without DuoMotion.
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

/**
 * Drives the pipeline once per displayed frame.
 *
 * Stepping on the frame callback rather than on sensor delivery is what keeps the motion
 * smooth: the filters advance by exactly the time the display is about to present, at
 * whatever rate the panel actually runs.
 */
private suspend fun runFrameLoop(state: DuoMotionState, context: Context) {
    var lastFrameNanos = 0L
    var framesThisSecond = 0
    var secondStartNanos = 0L

    while (true) {
        val now = withFrameNanos { it }
        val dt = if (lastFrameNanos == 0L) {
            DEFAULT_FRAME_SECONDS
        } else {
            (now - lastFrameNanos) * NANOS_TO_SECONDS
        }
        lastFrameNanos = now

        val moving = state.advance(dt, DuoDisplay.quarterTurns(context))

        framesThisSecond++
        if (secondStartNanos == 0L) secondStartNanos = now
        if (now - secondStartNanos >= 1_000_000_000L) {
            state.frameRate = framesThisSecond * 1_000_000_000f / (now - secondStartNanos)
            framesThisSecond = 0
            secondStartNanos = now
        }

        if (!moving && state.config.smoothing.pauseWhenStill) {
            // Settled. Stop asking for frames entirely until the device is moved again.
            state.awaitMotion()
            lastFrameNanos = 0L
            secondStartNanos = 0L
            framesThisSecond = 0
        }
    }
}

/** Tracks the system animation setting, updating live when the user changes it. */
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
