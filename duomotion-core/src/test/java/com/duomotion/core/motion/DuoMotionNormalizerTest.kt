package com.duomotion.core.motion

import com.duomotion.core.config.DuoSensorConfig
import com.duomotion.core.math.DuoMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class DuoMotionNormalizerTest {

    private fun normalOf(degrees: Float): Float = sin(degrees * DuoMath.DEG_TO_RAD)

    private fun normalizer(config: DuoSensorConfig = DuoSensorConfig()) = DuoMotionNormalizer(config)

    @Test
    fun neutralDeviceProducesNoOffset() {
        val offset = normalizer().normalize(0f, 0f, 0)
        assertEquals(0f, offset.x, 0f)
        assertEquals(0f, offset.y, 0f)
    }

    @Test
    fun halfOfMaxTiltIsAboutHalfOffset() {
        val config = DuoSensorConfig(
            maxTiltXDegrees = 20f,
            tiltResponse = DuoTiltResponse.Angular,
            deadband = 0f,
        )
        val offset = normalizer(config).normalize(normalOf(10f), 0f, 0)
        assertEquals(0.5f, offset.x, 1e-3f)
    }

    @Test
    fun maxTiltReachesFullOffsetUnderAngularResponse() {
        val config = DuoSensorConfig(tiltResponse = DuoTiltResponse.Angular, deadband = 0f)
        val offset = normalizer(config).normalize(normalOf(config.maxTiltXDegrees), 0f, 0)
        assertEquals(1f, offset.x, 1e-3f)
    }

    @Test
    fun offsetNeverLeavesTheUnitRangeHoweverFarTheDeviceTilts() {
        val n = normalizer()
        for (degrees in listOf(30f, 60f, 89f)) {
            val offset = n.normalize(normalOf(degrees), normalOf(degrees), 0)
            assertTrue("x escaped the unit range at $degrees: ${offset.x}", abs(offset.x) <= 1f)
            assertTrue("y escaped the unit range at $degrees: ${offset.y}", abs(offset.y) <= 1f)
        }
    }

    @Test
    fun softKneeEasesIntoTheLimitInsteadOfClipping() {
        val config = DuoSensorConfig(
            tiltResponse = DuoTiltResponse.SoftKnee(0.7f),
            deadband = 0f,
        )
        val n = normalizer(config)
        val atMax = n.normalize(normalOf(20f), 0f, 0).x
        val beyond = n.normalize(normalOf(35f), 0f, 0).x
        // Still rising past the nominal limit, which is what stops the motion from
        // visibly hitting a wall, but still bounded.
        assertTrue("soft knee stopped rising: $atMax -> $beyond", beyond > atMax)
        assertTrue(beyond < 1f)
    }

    @Test
    fun linearResponseTracksTheSineOfTheAngle() {
        val config = DuoSensorConfig(tiltResponse = DuoTiltResponse.Linear, deadband = 0f)
        val offset = normalizer(config).normalize(normalOf(10f), 0f, 0)
        assertEquals(sin(10f * DuoMath.DEG_TO_RAD) / sin(20f * DuoMath.DEG_TO_RAD), offset.x, 1e-4f)
    }

    @Test
    fun customResponseIsApplied() {
        val config = DuoSensorConfig(
            tiltResponse = DuoTiltResponse.Custom { u -> u * 0.25f },
            deadband = 0f,
        )
        val offset = normalizer(config).normalize(normalOf(20f), 0f, 0)
        assertEquals(0.25f, offset.x, 1e-3f)
    }

    @Test
    fun verticalAxisUsesItsOwnSmallerRange() {
        val config = DuoSensorConfig(
            maxTiltXDegrees = 20f,
            maxTiltYDegrees = 10f,
            tiltResponse = DuoTiltResponse.Angular,
            deadband = 0f,
        )
        val offset = normalizer(config).normalize(normalOf(10f), normalOf(10f), 0)
        assertEquals(0.5f, offset.x, 1e-3f)
        assertEquals(1f, offset.y, 1e-3f)
    }

    @Test
    fun deadbandSilencesAStillDevice() {
        val config = DuoSensorConfig(deadband = 0.05f)
        val offset = normalizer(config).normalize(normalOf(0.3f), normalOf(0.3f), 0)
        assertEquals(0f, offset.x, 0f)
        assertEquals(0f, offset.y, 0f)
    }

    @Test
    fun invertFlagsFlipEachAxisIndependently() {
        val plain = normalizer(DuoSensorConfig(deadband = 0f)).normalize(normalOf(10f), normalOf(8f), 0)
        val plainX = plain.x
        val plainY = plain.y

        val flipped = normalizer(DuoSensorConfig(deadband = 0f, invertX = true, invertY = true))
            .normalize(normalOf(10f), normalOf(8f), 0)
        assertEquals(-plainX, flipped.x, 1e-6f)
        assertEquals(-plainY, flipped.y, 1e-6f)
    }

    @Test
    fun displayRotationKeepsMotionConsistentForTheUser() {
        // A tilt the user perceives as "to the right" must stay on the horizontal axis
        // after the display rotates, otherwise landscape motion comes out sideways.
        val config = DuoSensorConfig(tiltResponse = DuoTiltResponse.Angular, deadband = 0f)
        val n = normalizer(config)

        val portrait = n.normalize(normalOf(10f), 0f, 0)
        val portraitX = portrait.x
        assertTrue(portraitX > 0f)

        // Rotated a quarter turn, the same user-facing tilt arrives on the device's other axis.
        val landscape = n.normalize(0f, -normalOf(10f), 1)
        assertEquals(portraitX, landscape.x, 1e-4f)
        assertEquals(0f, landscape.y, 1e-4f)
    }

    @Test
    fun lockedOrientationIgnoresTheDisplayRotation() {
        val config = DuoSensorConfig(
            orientationMode = DuoOrientationMode.LockPortrait,
            tiltResponse = DuoTiltResponse.Angular,
            deadband = 0f,
        )
        val n = normalizer(config)
        val atRotation0 = n.normalize(normalOf(10f), 0f, 0).x
        val atRotation90 = n.normalize(normalOf(10f), 0f, 1).x
        assertEquals(atRotation0, atRotation90, 1e-6f)
    }

    @Test
    fun allFourDisplayRotationsStayWithinRange() {
        val n = normalizer()
        for (turns in 0..3) {
            val offset = n.normalize(normalOf(25f), normalOf(25f), turns)
            assertTrue(abs(offset.x) <= 1f)
            assertTrue(abs(offset.y) <= 1f)
        }
    }

    @Test
    fun zeroMaxTiltDoesNotDivideByZero() {
        val config = DuoSensorConfig(maxTiltXDegrees = 0f, maxTiltYDegrees = 0f, deadband = 0f)
        val offset = normalizer(config).normalize(normalOf(5f), normalOf(5f), 0)
        assertTrue(offset.x.isFinite())
        assertTrue(offset.y.isFinite())
    }
}
