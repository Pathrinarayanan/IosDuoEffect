package com.duomotion.core.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class OneEuroFilterTest {

    private val frame = 1f / 100f

    @Test
    fun convergesOnAConstantSignal() {
        val filter = OneEuroFilter()
        repeat(400) { filter.filter(0.5f, frame) }
        assertEquals(0.5f, filter.value, 1e-3f)
    }

    @Test
    fun suppressesRestingNoise() {
        // This is the jitter case: device still, sensor dithering around zero.
        val random = Random(42)
        val filter = OneEuroFilter(minCutoffHz = 1.2f, beta = 0.6f)
        filter.reset(0f)

        var rawEnergy = 0f
        var filteredEnergy = 0f
        repeat(500) {
            val noise = (random.nextFloat() - 0.5f) * 0.04f
            val out = filter.filter(noise, frame)
            rawEnergy += noise * noise
            filteredEnergy += out * out
        }
        assertTrue(
            "noise was not suppressed (raw=$rawEnergy filtered=$filteredEnergy)",
            filteredEnergy < rawEnergy * 0.1f,
        )
    }

    @Test
    fun tracksDeliberateMotionWithBoundedLag() {
        // Opposite requirement to the noise test: a real tilt must not be smeared out.
        val filter = OneEuroFilter(minCutoffHz = 1.2f, beta = 0.6f)
        filter.reset(0f)
        var target = 0f
        repeat(100) {
            target = it / 100f
            filter.filter(target, frame)
        }
        assertTrue("filter lagged too far behind a ramp: ${filter.value} vs $target", abs(filter.value - target) < 0.2f)
    }

    @Test
    fun higherBetaTracksFasterDuringMotion() {
        val lazy = OneEuroFilter(minCutoffHz = 1f, beta = 0f)
        val eager = OneEuroFilter(minCutoffHz = 1f, beta = 5f)
        lazy.reset(0f)
        eager.reset(0f)
        repeat(30) {
            val target = it / 30f
            lazy.filter(target, frame)
            eager.filter(target, frame)
        }
        assertTrue("beta had no effect: ${eager.value} vs ${lazy.value}", eager.value > lazy.value)
    }

    @Test
    fun firstSampleInitializesRatherThanRampingFromZero() {
        val filter = OneEuroFilter()
        assertEquals(0.8f, filter.filter(0.8f, frame), 1e-6f)
    }

    @Test
    fun nonPositiveTimestepReinitializes() {
        val filter = OneEuroFilter()
        filter.reset(0f)
        assertEquals(0.4f, filter.filter(0.4f, 0f), 1e-6f)
    }
}
