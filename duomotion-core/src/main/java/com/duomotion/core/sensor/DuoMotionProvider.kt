package com.duomotion.core.sensor

import com.duomotion.core.motion.DuoMotionSource

interface DuoAttitudeSink {
    fun onAttitude(w: Float, x: Float, y: Float, z: Float)
    fun onAngularRate(x: Float, y: Float, z: Float) {}
}

interface DuoMotionProvider {
    val source: DuoMotionSource
    val isAvailable: Boolean
    fun start(sink: DuoAttitudeSink)
    fun stop()
}

object DuoNoOpMotionProvider : DuoMotionProvider {
    override val source: DuoMotionSource = DuoMotionSource.None
    override val isAvailable: Boolean = false
    override fun start(sink: DuoAttitudeSink) = Unit
    override fun stop() = Unit
}
