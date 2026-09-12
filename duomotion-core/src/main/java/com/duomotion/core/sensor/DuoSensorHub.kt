package com.duomotion.core.sensor

import android.content.Context
import com.duomotion.core.motion.DuoMotionSource
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Shares one sensor registration across every effect in the process.
 *
 * A screen can easily hold a scene plus several independently wrapped components. Each
 * registering its own listener would mean several copies of the same 100Hz stream and
 * several wake-ups per sample, for identical data. Subscribers are reference counted, and
 * the sensors are released as soon as the last one goes away.
 */
public object DuoSensorHub {

    private class Registration(
        val provider: DuoMotionProvider,
        val sinks: CopyOnWriteArrayList<DuoAttitudeSink> = CopyOnWriteArrayList(),
    )

    private val lock = Any()
    private val registrations = HashMap<Key, Registration>()

    private data class Key(val source: DuoMotionSource, val samplingHz: Int)

    /**
     * Starts delivering attitude to [sink], starting the sensors if this is the first
     * subscriber for this configuration.
     *
     * @return a token to hand back to [release].
     */
    public fun acquire(
        context: Context,
        source: DuoMotionSource,
        samplingHz: Int,
        sink: DuoAttitudeSink,
    ): DuoSensorToken {
        val key = Key(source, samplingHz)
        synchronized(lock) {
            val registration = registrations.getOrPut(key) {
                val provider = AndroidMotionProvider(context, source, samplingHz)
                val created = Registration(provider)
                if (provider.isAvailable) {
                    // One fan-out listener, whatever the subscriber count. Indexed loops so
                    // the sensor callback never allocates an iterator.
                    provider.start(object : DuoAttitudeSink {
                        override fun onAttitude(w: Float, x: Float, y: Float, z: Float) {
                            val sinks = created.sinks
                            for (i in sinks.indices) sinks[i].onAttitude(w, x, y, z)
                        }

                        override fun onAngularRate(x: Float, y: Float, z: Float) {
                            val sinks = created.sinks
                            for (i in sinks.indices) sinks[i].onAngularRate(x, y, z)
                        }
                    })
                }
                created
            }
            registration.sinks.add(sink)
            return DuoSensorToken(key, sink, registration.provider.source, registration.provider.isAvailable)
        }
    }

    /** Removes a subscriber, stopping the sensors once none remain. */
    public fun release(token: DuoSensorToken?) {
        if (token == null) return
        synchronized(lock) {
            val registration = registrations[token.key] ?: return
            registration.sinks.remove(token.sink)
            if (registration.sinks.isEmpty()) {
                registration.provider.stop()
                registrations.remove(token.key)
            }
        }
    }

    /** Number of live sensor registrations. Exposed for tests and diagnostics. */
    public val activeRegistrationCount: Int
        get() = synchronized(lock) { registrations.size }

    /** Handle identifying one subscription. */
    public class DuoSensorToken internal constructor(
        internal val key: Any,
        internal val sink: DuoAttitudeSink,
        /** The sensor actually chosen, which may differ from the one requested. */
        public val resolvedSource: DuoMotionSource,
        /** Whether this device can drive the effect at all. */
        public val isAvailable: Boolean,
    )
}
