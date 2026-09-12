package com.duomotion.core.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuoAxisSmootherTest {

    private val frame = 1f / 60f

    @Test
    fun chainConvergesOnTheTarget() {
        val smoother = DuoAxisSmoother()
        smoother.reset(0f)
        repeat(300) { smoother.update(0.75f, frame) }
        assertEquals(0.75f, smoother.value, 1e-2f)
    }

    @Test
    fun disablingBothStagesPassesThrough() {
        val smoother = DuoAxisSmoother().apply {
            oneEuroEnabled = false
            springEnabled = false
        }
        assertEquals(0.42f, smoother.update(0.42f, frame), 0f)
    }

    @Test
    fun springOnlyStillSmooths() {
        val smoother = DuoAxisSmoother().apply { oneEuroEnabled = false }
        smoother.reset(0f)
        val first = smoother.update(1f, frame)
        assertTrue("spring jumped straight to the target", first < 0.5f)
    }

    @Test
    fun resetClearsEveryStage() {
        val smoother = DuoAxisSmoother()
        repeat(20) { smoother.update(1f, frame) }
        smoother.reset(0f)
        assertEquals(0f, smoother.value, 0f)
        assertEquals(0f, smoother.velocity, 0f)
    }

    @Test
    fun fullChainKeepsRestingJitterBelowOnePixel() {
        // Worst case: a still device dithering by +/-0.025 of full scale. That is roughly
        // forty times the noise a gyro-fused rotation vector actually produces at rest, so
        // passing here leaves plenty of headroom on real hardware.
        val random = kotlin.random.Random(7)
        val smoother = DuoAxisSmoother()
        smoother.reset(0f)

        var residual = 0f
        var rawPeak = 0f
        repeat(600) {
            val noisy = (random.nextFloat() - 0.5f) * 0.05f
            smoother.update(noisy, 1f / 60f)
            if (it > 100) {
                residual = maxOf(residual, kotlin.math.abs(smoother.value))
                rawPeak = maxOf(rawPeak, kotlin.math.abs(noisy))
            }
        }

        assertTrue("chain barely attenuated the noise: $residual of $rawPeak", residual < rawPeak * 0.4f)
        // The number that decides whether jitter is visible: residual offset times the
        // largest translation a layer will travel must stay under a pixel.
        val maxTranslationPx = 48f
        assertTrue(
            "resting jitter would be visible: ${residual * maxTranslationPx}px",
            residual * maxTranslationPx < 1f,
        )
    }
}
