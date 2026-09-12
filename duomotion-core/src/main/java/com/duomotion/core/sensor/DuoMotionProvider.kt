package com.duomotion.core.sensor

import com.duomotion.core.motion.DuoMotionSource

/** Receives device motion. Called on the provider's own thread, never the main one. */
public interface DuoAttitudeSink {

    /** A new orientation, as a unit quaternion. */
    public fun onAttitude(w: Float, x: Float, y: Float, z: Float)

    /**
     * A new angular velocity in device axes, rad/s.
     *
     * Used to extrapolate the tilt a few milliseconds ahead. Between sensor latency and
     * the display pipeline, what you see is always slightly behind where the device
     * actually is; predicting forward closes most of that gap and is the difference
     * between the effect feeling attached to the device and feeling dragged behind it.
     */
    public fun onAngularRate(x: Float, y: Float, z: Float) {}
}

/**
 * A source of device attitude.
 *
 * Implement this to feed DuoMotion from something other than the device sensors — a
 * recorded trace, a remote device, or a test harness.
 */
public interface DuoMotionProvider {

    /** The source actually in use, which may differ from what was requested. */
    public val source: DuoMotionSource

    /** Whether this provider can deliver attitude on this device. */
    public val isAvailable: Boolean

    /** Begins delivering motion to [sink]. Safe to call when already started. */
    public fun start(sink: DuoAttitudeSink)

    /** Stops delivery and releases any underlying resources. */
    public fun stop()
}

/**
 * A provider that produces nothing.
 *
 * Used when a device has no usable sensor. Everything downstream keeps working and simply
 * stays neutral, so the wrapped UI renders exactly as it would without DuoMotion.
 */
public object DuoNoOpMotionProvider : DuoMotionProvider {
    override val source: DuoMotionSource = DuoMotionSource.None
    override val isAvailable: Boolean = false
    override fun start(sink: DuoAttitudeSink): Unit = Unit
    override fun stop(): Unit = Unit
}
