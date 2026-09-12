package com.duomotion.core.depth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuoDepthTest {

    @Test
    fun defaultTableReturnsItsControlPoints() {
        val curve = DuoDepthCurve.Table.Default
        assertEquals(0.2f, curve.strengthFor(0f, 3f), 1e-5f)
        assertEquals(0.5f, curve.strengthFor(1f, 3f), 1e-5f)
        assertEquals(1f, curve.strengthFor(3f, 3f), 1e-5f)
        assertEquals(1.8f, curve.strengthFor(6f, 3f), 1e-5f)
    }

    @Test
    fun tableInterpolatesBetweenControlPoints() {
        val curve = DuoDepthCurve.Table.Default
        assertEquals(0.75f, curve.strengthFor(2f, 3f), 1e-5f)
        assertEquals(1.4f, curve.strengthFor(4.5f, 3f), 1e-5f)
    }

    @Test
    fun tableExtrapolatesBeyondItsEnds() {
        val curve = DuoDepthCurve.Table.Default
        assertTrue(curve.strengthFor(-1f, 3f) < 0.2f)
        assertTrue(curve.strengthFor(9f, 3f) > 1.8f)
    }

    @Test
    fun tableIsMonotonic() {
        val curve = DuoDepthCurve.Table.Default
        var previous = Float.NEGATIVE_INFINITY
        var depth = 0f
        while (depth <= 8f) {
            val strength = curve.strengthFor(depth, 3f)
            assertTrue("table dipped at depth $depth", strength >= previous)
            previous = strength
            depth += 0.1f
        }
    }

    @Test
    fun tableRejectsMalformedInput() {
        val failed = runCatching {
            DuoDepthCurve.Table(floatArrayOf(0f), floatArrayOf(1f))
        }.isFailure
        assertTrue("a single-point table should not be accepted", failed)
    }

    @Test
    fun linearCurveIsProportional() {
        assertEquals(1f, DuoDepthCurve.Linear.strengthFor(3f, 3f), 1e-5f)
        assertEquals(2f, DuoDepthCurve.Linear.strengthFor(6f, 3f), 1e-5f)
        assertEquals(0f, DuoDepthCurve.Linear.strengthFor(0f, 3f), 1e-5f)
    }

    @Test
    fun powerCurvePullsForegroundLayersAhead() {
        val curve = DuoDepthCurve.Power(2f)
        assertEquals(1f, curve.strengthFor(3f, 3f), 1e-5f)
        assertEquals(4f, curve.strengthFor(6f, 3f), 1e-5f)
    }

    @Test
    fun customCurveIsUsedVerbatim() {
        val curve = DuoDepthCurve.Custom { depth, _ -> depth * 0.1f }
        assertEquals(0.6f, curve.strengthFor(6f, 3f), 1e-5f)
    }

    @Test
    fun cameraModelIsNormalizedAtTheReferenceDepth() {
        val model = DuoDepthModel.Camera()
        assertEquals(1f, model.strengthFor(3f, 3f), 1e-5f)
    }

    @Test
    fun cameraModelLandsCloseToTheTunedTable() {
        // The two depth models are meant to be interchangeable without re-tuning
        // everything downstream, so their defaults have to agree reasonably well.
        val camera = DuoDepthModel.Camera()
        val table = DuoDepthCurve.Table.Default
        for (depth in listOf(0f, 1f, 3f, 6f)) {
            val fromCamera = camera.strengthFor(depth, 3f)
            val fromTable = table.strengthFor(depth, 3f)
            assertEquals("depth $depth diverges between models", fromTable, fromCamera, 0.3f)
        }
    }

    @Test
    fun cameraModelSeparatesLayersInFrontOfAndBehindTheFocalPlane() {
        // Counter-movement across the focal plane is what makes it read as depth rather
        // than as layers sliding at different speeds.
        val model = DuoDepthModel.Camera(focalDepth = 3f)
        assertTrue("behind the focal plane should counter-move", model.strengthFor(0f, 6f) < 0f)
        assertEquals("the focal plane itself should be still", 0f, model.strengthFor(3f, 6f), 1e-5f)
        assertTrue("in front of the focal plane should lead", model.strengthFor(6f, 6f) > 0f)
    }

    @Test
    fun cameraModelStaysFiniteAtAbsurdDepths() {
        val model = DuoDepthModel.Camera()
        for (depth in listOf(-1000f, -50f, 50f, 1000f)) {
            val strength = model.strengthFor(depth, 3f)
            assertTrue("strength diverged at depth $depth: $strength", strength.isFinite())
        }
    }

    @Test
    fun multiplierModelDelegatesToItsCurve() {
        val model = DuoDepthModel.Multiplier(DuoDepthCurve.Table.Default)
        assertEquals(1.8f, model.strengthFor(6f, 3f), 1e-5f)
    }
}
