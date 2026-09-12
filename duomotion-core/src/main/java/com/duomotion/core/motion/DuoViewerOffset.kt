package com.duomotion.core.motion

import com.duomotion.core.math.DuoMath
import kotlin.math.sqrt

interface DuoViewerOffset {
    val x: Float
    val y: Float

    val magnitude: Float
        get() = DuoMath.clamp(sqrt(x * x + y * y), 0f, 1f)

    companion object {
        val Zero: DuoViewerOffset = ImmutableViewerOffset(0f, 0f)

        fun of(x: Float, y: Float): DuoViewerOffset = ImmutableViewerOffset(x, y)
    }
}

private class ImmutableViewerOffset(override val x: Float, override val y: Float) : DuoViewerOffset

internal class MutableViewerOffset : DuoViewerOffset {
    override var x: Float = 0f
    override var y: Float = 0f

    fun set(x: Float, y: Float) {
        this.x = x
        this.y = y
    }
}
