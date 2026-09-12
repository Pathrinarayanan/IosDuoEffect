package com.duomotion.core.effect

import com.duomotion.core.motion.DuoViewerOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuoEffectTest {

    private fun offset(x: Float, y: Float) = DuoViewerOffset.of(x, y)

    @Test
    fun interpolatesBetweenTheRelativeBoundsLikeUiKit() {
        val effect = DuoInterpolatingEffect(
            property = DuoProperty.TranslationX,
            axis = DuoAxis.Horizontal,
            minimumRelativeValue = -20f,
            maximumRelativeValue = 20f,
        )
        val out = DuoTransform()

        effect.applyTo(offset(-1f, 0f), out.reset())
        assertEquals(-20f, out.translationX, 1e-4f)

        effect.applyTo(offset(0f, 0f), out.reset())
        assertEquals(0f, out.translationX, 1e-4f)

        effect.applyTo(offset(1f, 0f), out.reset())
        assertEquals(20f, out.translationX, 1e-4f)

        effect.applyTo(offset(0.5f, 0f), out.reset())
        assertEquals(10f, out.translationX, 1e-4f)
    }

    @Test
    fun asymmetricBoundsStillLandMidwayAtNeutral() {
        val effect = DuoInterpolatingEffect(
            DuoProperty.TranslationY, DuoAxis.Vertical,
            minimumRelativeValue = 0f, maximumRelativeValue = 30f,
        )
        val out = DuoTransform()
        effect.applyTo(offset(0f, 0f), out.reset())
        assertEquals(15f, out.translationY, 1e-4f)
    }

    @Test
    fun verticalAxisReadsTheVerticalOffset() {
        val effect = DuoInterpolatingEffect(
            DuoProperty.TranslationY, DuoAxis.Vertical, -10f, 10f,
        )
        val out = DuoTransform()
        effect.applyTo(offset(1f, -1f), out.reset())
        assertEquals(-10f, out.translationY, 1e-4f)
    }

    @Test
    fun radialAxisIgnoresDirection() {
        val effect = DuoInterpolatingEffect(
            DuoProperty.ShineIntensity, DuoAxis.Radial, 0f, 1f,
        )
        val out = DuoTransform()
        effect.applyTo(offset(1f, 0f), out.reset())
        val right = out.shineIntensity
        effect.applyTo(offset(-1f, 0f), out.reset())
        assertEquals(right, out.shineIntensity, 1e-4f)
    }

    @Test
    fun radialMagnitudeNeverExceedsOne() {
        assertEquals(1f, offset(1f, 1f).magnitude, 1e-6f)
        assertEquals(0f, offset(0f, 0f).magnitude, 1e-6f)
    }

    @Test
    fun curveShapesTheOffsetBeforeInterpolation() {
        val effect = DuoInterpolatingEffect(
            DuoProperty.TranslationX, DuoAxis.Horizontal, -10f, 10f,
            curve = { u -> u * u * kotlin.math.sign(u) },
        )
        val out = DuoTransform()
        effect.applyTo(offset(0.5f, 0f), out.reset())
        assertEquals(2.5f, out.translationX, 1e-4f)
    }

    @Test
    fun groupAccumulatesEveryMember() {
        val group = DuoEffectGroup(
            DuoInterpolatingEffect(DuoProperty.TranslationX, DuoAxis.Horizontal, -10f, 10f),
            DuoInterpolatingEffect(DuoProperty.TranslationX, DuoAxis.Vertical, -4f, 4f),
            DuoInterpolatingEffect(DuoProperty.RotationY, DuoAxis.Horizontal, -6f, 6f),
        )
        val out = DuoTransform().reset()
        group.applyTo(offset(1f, 1f), out)
        assertEquals(14f, out.translationX, 1e-4f)
        assertEquals(6f, out.rotationY, 1e-4f)
    }

    @Test
    fun propertiesCombineAccordingToTheirKind() {
        val out = DuoTransform().reset()
        out.apply(DuoProperty.TranslationX, 5f)
        out.apply(DuoProperty.TranslationX, 3f)
        assertEquals("additive properties should sum", 8f, out.translationX, 1e-4f)

        out.apply(DuoProperty.ScaleX, 1.1f)
        out.apply(DuoProperty.ScaleX, 1.2f)
        assertEquals("scale should compound", 1.32f, out.scaleX, 1e-4f)

        out.apply(DuoProperty.CameraDistance, 12f)
        out.apply(DuoProperty.CameraDistance, 20f)
        assertEquals("camera distance should be replaced", 20f, out.cameraDistance, 1e-4f)
    }

    @Test
    fun resetRestoresTheNeutralTransform() {
        val out = DuoTransform()
        out.apply(DuoProperty.TranslationX, 9f)
        out.apply(DuoProperty.ScaleY, 2f)
        out.apply(DuoProperty.Alpha, 0.5f)
        out.reset()
        assertEquals(0f, out.translationX, 0f)
        assertEquals(1f, out.scaleY, 0f)
        assertEquals(1f, out.alpha, 0f)
        assertEquals(DuoTransform.DEFAULT_CAMERA_DISTANCE, out.cameraDistance, 0f)
    }

    @Test
    fun scalingAnEffectScalesTravelButEasesFactorsTowardIdentity() {
        val base = DuoEffectGroup(
            DuoInterpolatingEffect(DuoProperty.TranslationX, DuoAxis.Horizontal, -20f, 20f),
            DuoInterpolatingEffect(DuoProperty.ScaleX, DuoAxis.Horizontal, 1f, 1.2f),
        )
        val out = DuoTransform().reset()
        DuoScaledEffect(base, 0.5f).applyTo(offset(1f, 0f), out)

        assertEquals("travel should halve", 10f, out.translationX, 1e-4f)
        // Halving a 1.2x scale means 1.1x, not 0.6x.
        assertEquals("scale should ease toward 1", 1.1f, out.scaleX, 1e-4f)
    }

    @Test
    fun scalingByZeroProducesTheNeutralTransform() {
        val base = DuoEffectGroup(
            DuoInterpolatingEffect(DuoProperty.TranslationX, DuoAxis.Horizontal, -20f, 20f),
            DuoInterpolatingEffect(DuoProperty.Alpha, DuoAxis.Horizontal, 1f, 0.5f),
        )
        val out = DuoTransform().reset()
        DuoScaledEffect(base, 0f).applyTo(offset(1f, 0f), out)
        assertEquals(0f, out.translationX, 1e-4f)
        assertEquals(1f, out.alpha, 1e-4f)
    }

    @Test
    fun everyPropertyIsReadableBackThroughTheIndexer() {
        val out = DuoTransform().reset()
        for (property in DuoProperty.entries) {
            val probe = 0.25f
            out.reset()
            out.apply(property, probe)
            val readBack = out[property]
            assertTrue(
                "$property did not round-trip (got $readBack)",
                readBack == probe || readBack == 1f * probe,
            )
        }
    }

    @Test
    fun customEffectsPlugIn() {
        val effect = DuoMotionEffect { offset, out ->
            out.apply(DuoProperty.RotationZ, offset.x * 45f)
        }
        val out = DuoTransform().reset()
        effect.applyTo(offset(0.5f, 0f), out)
        assertEquals(22.5f, out.rotationZ, 1e-4f)
    }
}
