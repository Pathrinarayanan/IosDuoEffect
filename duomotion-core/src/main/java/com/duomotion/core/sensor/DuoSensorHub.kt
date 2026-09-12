package com.duomotion.core.sensor

import android.content.Context
import com.duomotion.core.motion.DuoMotionSource
import java.util.concurrent.CopyOnWriteArrayList

object DuoSensorHub {

    private class Registration(
        val provider: DuoMotionProvider,
        val sinks: CopyOnWriteArrayList<DuoAttitudeSink> = CopyOnWriteArrayList(),
    )

    private val lock = Any()
    private val registrations = HashMap<Key, Registration>()

    private data class Key(val source: DuoMotionSource, val samplingHz: Int)

    fun acquire(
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
            return DuoSensorToken(
                key,
                sink,
                registration.provider.source,
                registration.provider.isAvailable,
            )
        }
    }

    fun release(token: DuoSensorToken?) {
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

    val activeRegistrationCount: Int
        get() = synchronized(lock) { registrations.size }

    class DuoSensorToken internal constructor(
        internal val key: Any,
        internal val sink: DuoAttitudeSink,
        val resolvedSource: DuoMotionSource,
        val isAvailable: Boolean,
    )
}
