package com.duomotion.core.motion

import com.duomotion.core.config.DuoConfig
import com.duomotion.core.config.DuoSensorConfig
import com.duomotion.core.config.DuoSmoothingConfig
import com.duomotion.core.math.DuoMath
import com.duomotion.core.math.Quaternion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DuoMotionPipelineTest {

    private val frame = 1f / 60f

    /** Rotation about the device's vertical axis, i.e. a left/right tilt. */
    private fun tiltRight(degrees: Float): Quaternion =
        Quaternion().setFromAxisAngle(0f, 1f, 0f, degrees * DuoMath.DEG_TO_RAD)

    private fun DuoMotionPipeline.submit(q: Quaternion) = submitAttitude(q.w, q.x, q.y, q.z)

    /** Feeds a held attitude for [seconds] of simulated time. */
    private fun DuoMotionPipeline.hold(q: Quaternion, seconds: Float) {
        var t = 0f
        while (t < seconds) {
            submit(q)
            advance(frame, 0)
            t += frame
        }
    }

    private fun config(
        sensor: DuoSensorConfig = DuoSensorConfig(),
        smoothing: DuoSmoothingConfig = DuoSmoothingConfig(),
    ) = DuoConfig(sensor = sensor, smoothing = smoothing)

    @Test
    fun withoutAnySignalTheOffsetStaysNeutral() {
        val pipeline = DuoMotionPipeline()
        assertFalse(pipeline.advance(frame, 0))
        assertFalse(pipeline.hasSignal)
        assertEquals(0f, pipeline.offset.x, 0f)
        assertEquals(0f, pipeline.offset.y, 0f)
    }

    @Test
    fun theFirstSampleBecomesNeutralRatherThanAJump() {
        // Whatever angle the device happens to be held at when the screen appears must
        // read as neutral, or every screen would open mid-tilt.
        val pipeline = DuoMotionPipeline()
        pipeline.submit(tiltRight(35f))
        pipeline.advance(frame, 0)
        assertTrue(pipeline.hasSignal)
        assertEquals(0f, pipeline.offset.x, 1e-4f)
    }

    @Test
    fun tiltingAwayFromNeutralMovesTheOffset() {
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Fixed)),
        )
        pipeline.hold(Quaternion(), 0.1f)
        pipeline.hold(tiltRight(20f), 1f)
        assertTrue("offset never moved: ${pipeline.offset.x}", pipeline.offset.x > 0.5f)
    }

    @Test
    fun offsetFollowsTheSignOfTheTilt() {
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Fixed)),
        )
        pipeline.hold(Quaternion(), 0.1f)
        pipeline.hold(tiltRight(15f), 1f)
        val right = pipeline.offset.x

        pipeline.hold(tiltRight(-15f), 1f)
        val left = pipeline.offset.x

        assertTrue(right > 0f)
        assertTrue(left < 0f)
        assertEquals(abs(right), abs(left), 5e-2f)
    }

    @Test
    fun fixedReferenceHoldsItsNeutralIndefinitely() {
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Fixed)),
        )
        pipeline.hold(Quaternion(), 0.1f)
        pipeline.hold(tiltRight(15f), 1f)
        val early = pipeline.offset.x
        pipeline.hold(tiltRight(15f), 20f)
        assertEquals("fixed reference drifted", early, pipeline.offset.x, 1e-2f)
    }

    @Test
    fun adaptiveReferenceReleasesASustainedTilt() {
        // Someone reading in bed holds the phone tilted back. Without this the effect
        // would sit pinned at its limit and stop responding to them entirely.
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Adaptive(2f))),
        )
        pipeline.hold(Quaternion(), 0.1f)
        pipeline.hold(tiltRight(18f), 1f)
        val peak = pipeline.offset.x
        assertTrue("never reached a meaningful offset", peak > 0.4f)

        pipeline.hold(tiltRight(18f), 10f)
        assertTrue(
            "adaptive reference did not recenter: $peak -> ${pipeline.offset.x}",
            abs(pipeline.offset.x) < peak * 0.2f,
        )
    }

    @Test
    fun autoRecenterOnlyReleasesOnceThePinnedHoldElapses() {
        val pipeline = DuoMotionPipeline(
            config(
                sensor = DuoSensorConfig(
                    referenceMode = DuoReferenceMode.AutoRecenter(holdSeconds = 1f, timeConstantSeconds = 0.5f),
                ),
            ),
        )
        pipeline.hold(Quaternion(), 0.1f)

        // A moderate tilt is not pinned, so neutral must not move.
        pipeline.hold(tiltRight(8f), 3f)
        assertTrue("recentered on an unpinned tilt", abs(pipeline.offset.x) > 0.2f)

        // A hard tilt pins the offset and eventually releases.
        pipeline.hold(tiltRight(45f), 6f)
        assertTrue("never released a pinned tilt: ${pipeline.offset.x}", abs(pipeline.offset.x) < 0.4f)
    }

    @Test
    fun recenterMakesTheCurrentAttitudeNeutral() {
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Manual)),
        )
        pipeline.hold(Quaternion(), 0.1f)
        pipeline.hold(tiltRight(15f), 1f)
        assertTrue(pipeline.offset.x > 0.3f)

        pipeline.recenter()
        pipeline.hold(tiltRight(15f), 1f)
        assertEquals(0f, pipeline.offset.x, 1e-2f)
    }

    @Test
    fun aSensorRecalibrationJumpDoesNotLurch() {
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Fixed)),
        )
        pipeline.hold(Quaternion(), 0.5f)

        // Fusion algorithms occasionally re-solve and emit a large discontinuity. Applied
        // directly it shows up as a visible snap.
        pipeline.submit(tiltRight(60f))
        pipeline.advance(frame, 0)
        val afterOneFrame = abs(pipeline.offset.x)
        assertTrue("jump was applied raw: $afterOneFrame", afterOneFrame < 0.15f)
    }

    @Test
    fun ordinaryFastTiltsAreNotMistakenForRecalibration() {
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Fixed)),
        )
        pipeline.hold(Quaternion(), 0.3f)
        // A brisk but physically plausible flick, a few degrees per frame.
        var degrees = 0f
        while (degrees < 18f) {
            degrees += 3f
            pipeline.submit(tiltRight(degrees))
            pipeline.advance(frame, 0)
        }
        pipeline.hold(tiltRight(18f), 0.6f)
        assertTrue("a normal flick was damped away: ${pipeline.offset.x}", pipeline.offset.x > 0.5f)
    }

    @Test
    fun settlesIntoAPausedStateAndWakesOnNewInput() {
        val pipeline = DuoMotionPipeline()
        pipeline.hold(Quaternion(), 0.5f)

        var stillMoving = true
        var frames = 0
        while (stillMoving && frames < 600) {
            stillMoving = pipeline.advance(frame, 0)
            frames++
        }
        assertFalse("never settled after $frames frames", stillMoving)
        assertFalse(pipeline.hasPendingMotion)

        pipeline.submit(tiltRight(10f))
        assertTrue("did not wake for a new sample", pipeline.hasPendingMotion)
        assertTrue(pipeline.advance(frame, 0))
    }

    @Test
    fun pauseCanBeDisabled() {
        val pipeline = DuoMotionPipeline(
            config(smoothing = DuoSmoothingConfig(pauseWhenStill = false)),
        )
        pipeline.hold(Quaternion(), 0.5f)
        repeat(200) { assertTrue(pipeline.advance(frame, 0)) }
    }

    @Test
    fun resetReturnsToAnUnstartedState() {
        val pipeline = DuoMotionPipeline()
        pipeline.hold(tiltRight(20f), 1f)
        pipeline.reset()
        assertFalse(pipeline.hasSignal)
        assertEquals(0f, pipeline.offset.x, 0f)
        assertEquals(0f, pipeline.offset.y, 0f)
    }

    @Test
    fun configCanBeSwappedWhileRunning() {
        // The tuner screen changes these live; the pipeline must pick them up without
        // being torn down and rebuilt.
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Fixed)),
        )
        pipeline.hold(Quaternion(), 0.1f)
        pipeline.hold(tiltRight(10f), 1f)
        val before = pipeline.offset.x

        pipeline.config = config(
            sensor = DuoSensorConfig(
                referenceMode = DuoReferenceMode.Fixed,
                maxTiltXDegrees = 40f,
            ),
        )
        pipeline.hold(tiltRight(10f), 1f)
        assertTrue("wider tilt range had no effect: $before -> ${pipeline.offset.x}", pipeline.offset.x < before)
    }

    @Test
    fun rawValuesAreExposedUnsmoothed() {
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Fixed)),
        )
        pipeline.hold(Quaternion(), 0.1f)
        pipeline.submit(tiltRight(20f))
        pipeline.advance(frame, 0)
        // Raw responds immediately; the smoothed output is still on its way.
        assertTrue(pipeline.rawX > 0.5f)
        assertTrue(pipeline.offset.x < pipeline.rawX)
    }

    @Test
    fun tiltReadsTheSameWhicheverWayTheUserIsFacing() {
        val results = mutableListOf<Float>()
        for (heading in listOf(0f, 90f, 180f, 270f)) {
            val pipeline = DuoMotionPipeline(
                config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Fixed)),
            )
            val facing = Quaternion().setFromAxisAngle(0f, 0f, 1f, heading * DuoMath.DEG_TO_RAD)
            pipeline.hold(Quaternion().setFrom(facing), 0.2f)
            pipeline.hold(Quaternion().setProduct(facing, tiltRight(15f)), 1f)
            results += pipeline.offset.x
        }
        val first = results.first()
        results.forEach { assertEquals("heading changed the result", first, it, 1e-3f) }
    }

    @Test
    fun submittingFromARotationVectorPayloadWorks() {
        val pipeline = DuoMotionPipeline(
            config(sensor = DuoSensorConfig(referenceMode = DuoReferenceMode.Fixed)),
        )
        val neutral = Quaternion()
        repeat(10) {
            pipeline.submitRotationVector(floatArrayOf(neutral.x, neutral.y, neutral.z, neutral.w))
            pipeline.advance(frame, 0)
        }
        val tilted = tiltRight(20f)
        repeat(60) {
            pipeline.submitRotationVector(floatArrayOf(tilted.x, tilted.y, tilted.z, tilted.w))
            pipeline.advance(frame, 0)
        }
        assertTrue(pipeline.offset.x > 0.5f)
    }
}
