package com.duomotion.core.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DuoMathTest {

    @Test
    fun clampBoundsValue() {
        assertEquals(-1f, DuoMath.clampUnit(-5f), 0f)
        assertEquals(1f, DuoMath.clampUnit(5f), 0f)
        assertEquals(0.3f, DuoMath.clampUnit(0.3f), 0f)
    }

    @Test
    fun lerpInterpolates() {
        assertEquals(5f, DuoMath.lerp(0f, 10f, 0.5f), 1e-6f)
        assertEquals(0f, DuoMath.lerp(0f, 10f, 0f), 1e-6f)
        assertEquals(10f, DuoMath.lerp(0f, 10f, 1f), 1e-6f)
    }

    @Test
    fun smoothStepIsClampedAndEased() {
        assertEquals(0f, DuoMath.smoothStep(0f, 1f, -1f), 0f)
        assertEquals(1f, DuoMath.smoothStep(0f, 1f, 2f), 0f)
        assertEquals(0.5f, DuoMath.smoothStep(0f, 1f, 0.5f), 1e-6f)
    }

    @Test
    fun softKneeIsIdentityBelowKnee() {
        val knee = 0.7f
        for (u in listOf(0f, 0.1f, 0.35f, 0.69f)) {
            assertEquals(u, DuoMath.softKnee(u, knee), 1e-6f)
            assertEquals(-u, DuoMath.softKnee(-u, knee), 1e-6f)
        }
    }

    @Test
    fun softKneeNeverExceedsUnitAndIsMonotonic() {
        val knee = 0.7f
        var previous = DuoMath.softKnee(0f, knee)
        var u = 0f
        while (u <= 5f) {
            val v = DuoMath.softKnee(u, knee)
            assertTrue("softKnee($u) = $v exceeded 1", v <= 1f)
            assertTrue("softKnee is not monotonic at $u", v >= previous - 1e-6f)
            previous = v
            u += 0.01f
        }
        // Well past the knee it should be close to, but never at, the limit.
        assertTrue(DuoMath.softKnee(5f, knee) > 0.99f)
        assertTrue(DuoMath.softKnee(5f, knee) < 1f)
    }

    @Test
    fun softKneeIsContinuousAndSmoothAtTheKnee() {
        val knee = 0.7f
        val h = 1e-3f
        val below = DuoMath.softKnee(knee - h, knee)
        val at = DuoMath.softKnee(knee, knee)
        val above = DuoMath.softKnee(knee + h, knee)
        assertEquals("value jumps at the knee", at, below, 2e-3f)
        assertEquals("value jumps at the knee", at, above, 2e-3f)
        // Slope must be ~1 on both sides, otherwise the saturation shows as a visible kink.
        val slopeBelow = (at - below) / h
        val slopeAbove = (above - at) / h
        assertEquals(1f, slopeBelow, 1e-2f)
        assertEquals(1f, slopeAbove, 1e-2f)
    }

    @Test
    fun softKneeWithFullKneeHardClamps() {
        assertEquals(1f, DuoMath.softKnee(3f, 1f), 0f)
        assertEquals(-1f, DuoMath.softKnee(-3f, 1f), 0f)
    }

    @Test
    fun deadbandZeroesNoiseAndStaysContinuous() {
        val t = 0.05f
        assertEquals(0f, DuoMath.deadband(0.04f, t), 0f)
        assertEquals(0f, DuoMath.deadband(-0.04f, t), 0f)
        // Just outside the band the output must emerge from zero, not step.
        assertTrue(abs(DuoMath.deadband(0.0501f, t)) < 1e-3f)
        // Full-scale input still maps to full-scale output.
        assertEquals(1f, DuoMath.deadband(1f, t), 1e-6f)
        assertEquals(-1f, DuoMath.deadband(-1f, t), 1e-6f)
    }

    @Test
    fun deadbandDisabledPassesThrough() {
        assertEquals(0.01f, DuoMath.deadband(0.01f, 0f), 0f)
    }

    @Test
    fun rotateQuarterTurnMatchesDisplayRotations() {
        val x = 1f
        val y = 2f
        // ROTATION_0 — unchanged
        assertEquals(1f, DuoMath.rotateQuarterTurn(x, y, 0, wantX = true), 0f)
        assertEquals(2f, DuoMath.rotateQuarterTurn(x, y, 0, wantX = false), 0f)
        // ROTATION_90
        assertEquals(-2f, DuoMath.rotateQuarterTurn(x, y, 1, wantX = true), 0f)
        assertEquals(1f, DuoMath.rotateQuarterTurn(x, y, 1, wantX = false), 0f)
        // ROTATION_180
        assertEquals(-1f, DuoMath.rotateQuarterTurn(x, y, 2, wantX = true), 0f)
        assertEquals(-2f, DuoMath.rotateQuarterTurn(x, y, 2, wantX = false), 0f)
        // ROTATION_270
        assertEquals(2f, DuoMath.rotateQuarterTurn(x, y, 3, wantX = true), 0f)
        assertEquals(-1f, DuoMath.rotateQuarterTurn(x, y, 3, wantX = false), 0f)
    }

    @Test
    fun rotateQuarterTurnHandlesOutOfRangeInput() {
        assertEquals(
            DuoMath.rotateQuarterTurn(1f, 2f, 1, wantX = true),
            DuoMath.rotateQuarterTurn(1f, 2f, 5, wantX = true),
            0f,
        )
        assertEquals(
            DuoMath.rotateQuarterTurn(1f, 2f, 3, wantX = true),
            DuoMath.rotateQuarterTurn(1f, 2f, -1, wantX = true),
            0f,
        )
    }
}
