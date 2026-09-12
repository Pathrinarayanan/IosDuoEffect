package com.duomotion.core.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SpringFilterTest {

    private val frame = 1f / 60f

    private fun run(spring: SpringFilter, target: Float, seconds: Float): List<Float> {
        val samples = mutableListOf<Float>()
        var t = 0f
        while (t < seconds) {
            samples += spring.filter(target, frame)
            t += frame
        }
        return samples
    }

    @Test
    fun criticallyDampedNeverOvershoots() {
        val spring = SpringFilter(response = 0.28f, dampingRatio = 1f)
        val samples = run(spring, target = 1f, seconds = 2f)
        samples.forEach {
            assertTrue("critically damped spring overshot: $it", it <= 1f + 1e-4f)
        }
        assertEquals(1f, samples.last(), 1e-3f)
    }

    @Test
    fun criticallyDampedSettlesWithinAboutTheResponseTime() {
        val response = 0.3f
        val spring = SpringFilter(response = response, dampingRatio = 1f)
        var t = 0f
        var settledAt = Float.MAX_VALUE
        while (t < 3f) {
            val v = spring.filter(1f, frame)
            t += frame
            if (settledAt == Float.MAX_VALUE && abs(v - 1f) < 0.02f) settledAt = t
        }
        assertTrue("took ${settledAt}s to settle for a ${response}s response", settledAt < response * 2f)
    }

    @Test
    fun underdampedOvershoots() {
        val spring = SpringFilter(response = 0.28f, dampingRatio = 0.4f)
        val samples = run(spring, target = 1f, seconds = 2f)
        assertTrue("underdamped spring never overshot", samples.any { it > 1.02f })
        assertEquals("underdamped spring did not settle", 1f, samples.last(), 1e-2f)
    }

    @Test
    fun overdampedNeverOvershootsAndTrailsCritical() {
        val over = SpringFilter(response = 0.28f, dampingRatio = 2.5f)
        val critical = SpringFilter(response = 0.28f, dampingRatio = 1f)
        val overSamples = run(over, 1f, 1f)
        val criticalSamples = run(critical, 1f, 1f)

        overSamples.forEach { assertTrue("overdamped spring overshot: $it", it <= 1f + 1e-4f) }
        // Same response time, more damping, so it must be behind critical the whole way.
        overSamples.indices.forEach { i ->
            assertTrue("overdamped outran critical at frame $i", overSamples[i] <= criticalSamples[i] + 1e-4f)
        }
    }

    @Test
    fun staysStableAtAbsurdTimesteps() {
        // A dropped frame must not blow the spring up; the step is capped instead.
        val spring = SpringFilter(response = 0.1f, dampingRatio = 1f)
        repeat(20) { spring.filter(1f, 5f) }
        assertTrue("spring diverged: ${spring.value}", spring.value.isFinite())
        assertEquals(1f, spring.value, 1e-2f)
    }

    @Test
    fun ignoresNonPositiveTimesteps() {
        val spring = SpringFilter()
        spring.reset(0.25f)
        assertEquals(0.25f, spring.filter(1f, 0f), 0f)
        assertEquals(0.25f, spring.filter(1f, -1f), 0f)
    }

    @Test
    fun resetClearsVelocity() {
        val spring = SpringFilter()
        repeat(5) { spring.filter(1f, frame) }
        assertTrue(abs(spring.velocity) > 0f)
        spring.reset(0f)
        assertEquals(0f, spring.value, 0f)
        assertEquals(0f, spring.velocity, 0f)
    }

    @Test
    fun velocityPeaksThenDecaysToRest() {
        val spring = SpringFilter(response = 0.3f, dampingRatio = 1f)
        var peak = 0f
        repeat(180) {
            spring.filter(1f, frame)
            peak = maxOf(peak, abs(spring.velocity))
        }
        assertTrue("velocity never rose", peak > 0.5f)
        assertEquals("velocity did not return to rest", 0f, spring.velocity, 1e-2f)
    }

    @Test
    fun shorterResponseConvergesFaster() {
        val fast = SpringFilter(response = 0.15f, dampingRatio = 1f)
        val slow = SpringFilter(response = 0.6f, dampingRatio = 1f)
        repeat(12) { fast.filter(1f, frame); slow.filter(1f, frame) }
        assertTrue("fast spring was not ahead: ${fast.value} vs ${slow.value}", fast.value > slow.value)
    }

    @Test
    fun tracksAMovingTargetWithoutDiverging() {
        val spring = SpringFilter(response = 0.2f, dampingRatio = 1f)
        var target = 0f
        repeat(600) {
            target = kotlin.math.sin(it * 0.02f)
            spring.filter(target, frame)
        }
        assertTrue("spring lost the target", abs(spring.value - target) < 0.2f)
    }

    @Test
    fun frameRateIndependence() {
        // Same elapsed time at 60Hz and 120Hz must land in the same place, otherwise the
        // effect would feel different on high-refresh displays.
        val at60 = SpringFilter(response = 0.3f, dampingRatio = 1f)
        val at120 = SpringFilter(response = 0.3f, dampingRatio = 1f)
        repeat(30) { at60.filter(1f, 1f / 60f) }
        repeat(60) { at120.filter(1f, 1f / 120f) }
        assertEquals(at60.value, at120.value, 1e-3f)
    }
}
