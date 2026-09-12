package com.duomotion.core.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class QuaternionTest {

    private val eps = 1e-5f

    @Test
    fun identityFacesTheViewer() {
        val q = Quaternion()
        assertEquals(0f, q.screenNormalX(), eps)
        assertEquals(0f, q.screenNormalY(), eps)
        assertEquals(1f, q.screenNormalZ(), eps)
    }

    @Test
    fun quarterTurnAboutYPushesNormalToPositiveX() {
        val q = Quaternion().setFromAxisAngle(0f, 1f, 0f, (PI / 2).toFloat())
        assertEquals(1f, q.screenNormalX(), eps)
        assertEquals(0f, q.screenNormalY(), eps)
        assertEquals(0f, q.screenNormalZ(), eps)
    }

    @Test
    fun quarterTurnAboutXPushesNormalToNegativeY() {
        val q = Quaternion().setFromAxisAngle(1f, 0f, 0f, (PI / 2).toFloat())
        assertEquals(0f, q.screenNormalX(), eps)
        assertEquals(-1f, q.screenNormalY(), eps)
        assertEquals(0f, q.screenNormalZ(), eps)
    }

    @Test
    fun horizontalTiltReadsAsSineOfTheAngle() {
        // The whole normalization stage assumes normalX == sin(tilt); assert it directly.
        for (degrees in listOf(1f, 5f, 10f, 20f, 45f, 80f)) {
            val radians = degrees * DuoMath.DEG_TO_RAD
            val q = Quaternion().setFromAxisAngle(0f, 1f, 0f, radians)
            assertEquals(sin(radians), q.screenNormalX(), eps)
        }
    }

    @Test
    fun verticalTiltReadsAsNegativeSineOfTheAngle() {
        for (degrees in listOf(1f, 5f, 10f, 20f, 45f)) {
            val radians = degrees * DuoMath.DEG_TO_RAD
            val q = Quaternion().setFromAxisAngle(1f, 0f, 0f, radians)
            assertEquals(-sin(radians), q.screenNormalY(), eps)
        }
    }

    @Test
    fun relativeToItselfIsIdentity() {
        val q = Quaternion().setFromAxisAngle(0.3f, 0.5f, 0.81f, 1.1f)
        val rel = Quaternion().setRelative(q, q)
        assertEquals(1f, kotlin.math.abs(rel.w), eps)
        assertEquals(0f, rel.x, eps)
        assertEquals(0f, rel.y, eps)
        assertEquals(0f, rel.z, eps)
        assertEquals(0f, rel.screenNormalX(), eps)
        assertEquals(0f, rel.screenNormalY(), eps)
    }

    @Test
    fun relativeMatchesConjugateTimesCurrent() {
        val reference = Quaternion().setFromAxisAngle(0.2f, 0.9f, 0.1f, 0.7f)
        val current = Quaternion().setFromAxisAngle(0.6f, 0.1f, 0.4f, 1.4f)

        val expected = Quaternion()
            .setProduct(Quaternion().setConjugateOf(reference), current)
        val actual = Quaternion().setRelative(reference, current)

        assertEquals(expected.w, actual.w, eps)
        assertEquals(expected.x, actual.x, eps)
        assertEquals(expected.y, actual.y, eps)
        assertEquals(expected.z, actual.z, eps)
    }

    @Test
    fun tiltIsIndependentOfWhichWayTheUserIsFacing() {
        // The same physical tilt must read the same whether the user faces north or west.
        val tilt = Quaternion().setFromAxisAngle(0f, 1f, 0f, 15f * DuoMath.DEG_TO_RAD)
        val results = mutableListOf<Float>()
        for (headingDegrees in listOf(0f, 45f, 90f, 180f, 270f)) {
            val heading = Quaternion()
                .setFromAxisAngle(0f, 0f, 1f, headingDegrees * DuoMath.DEG_TO_RAD)
            val reference = Quaternion().setFrom(heading)
            val current = Quaternion().setProduct(heading, tilt)
            results += Quaternion().setRelative(reference, current).screenNormalX()
        }
        val first = results.first()
        results.forEach { assertEquals(first, it, eps) }
        assertEquals(sin(15f * DuoMath.DEG_TO_RAD), first, eps)
    }

    @Test
    fun noGimbalLockWhenHeldUpright() {
        // Held upright the device is pitched ~90 degrees, exactly where Euler angles fail.
        val upright = Quaternion().setFromAxisAngle(1f, 0f, 0f, (PI / 2).toFloat())
        val tiltedRight = Quaternion().setProduct(
            upright,
            Quaternion().setFromAxisAngle(0f, 1f, 0f, 12f * DuoMath.DEG_TO_RAD),
        )
        val rel = Quaternion().setRelative(upright, tiltedRight)
        assertEquals(sin(12f * DuoMath.DEG_TO_RAD), rel.screenNormalX(), eps)
        assertEquals(0f, rel.screenNormalY(), eps)
    }

    @Test
    fun productIsAliasSafe() {
        val a = Quaternion().setFromAxisAngle(0.2f, 0.4f, 0.9f, 0.8f)
        val b = Quaternion().setFromAxisAngle(0.7f, 0.1f, 0.3f, 1.2f)
        val expected = Quaternion().setProduct(a, b)

        val inPlace = Quaternion().setFrom(a)
        inPlace.setProduct(inPlace, b)
        assertEquals(expected.w, inPlace.w, eps)
        assertEquals(expected.x, inPlace.x, eps)

        val inPlaceB = Quaternion().setFrom(b)
        inPlaceB.setProduct(a, inPlaceB)
        assertEquals(expected.w, inPlaceB.w, eps)
        assertEquals(expected.z, inPlaceB.z, eps)
    }

    @Test
    fun readsRotationVectorsOfEveryLength() {
        val angle = 30f * DuoMath.DEG_TO_RAD
        val reference = Quaternion().setFromAxisAngle(0f, 1f, 0f, angle)

        // Four values, as most devices report.
        val four = floatArrayOf(reference.x, reference.y, reference.z, reference.w)
        assertEquals(reference.screenNormalX(), Quaternion().setFromRotationVector(four).screenNormalX(), eps)

        // Three values — scalar omitted, must be reconstructed.
        val three = floatArrayOf(reference.x, reference.y, reference.z)
        assertEquals(reference.screenNormalX(), Quaternion().setFromRotationVector(three).screenNormalX(), eps)

        // Five values — trailing accuracy estimate must be ignored, not read as data.
        val five = floatArrayOf(reference.x, reference.y, reference.z, reference.w, 0.35f)
        assertEquals(reference.screenNormalX(), Quaternion().setFromRotationVector(five).screenNormalX(), eps)
    }

    @Test
    fun shortRotationVectorFallsBackToIdentity() {
        val q = Quaternion().setFromRotationVector(floatArrayOf(0.1f, 0.2f), 2)
        assertEquals(1f, q.w, eps)
        assertEquals(1f, q.screenNormalZ(), eps)
    }

    @Test
    fun slerpHitsBothEndpointsAndTheMidpoint() {
        val a = Quaternion().setIdentity()
        val b = Quaternion().setFromAxisAngle(0f, 1f, 0f, (PI / 2).toFloat())

        val atStart = Quaternion().setSlerp(a, b, 0f)
        assertEquals(0f, atStart.screenNormalX(), eps)

        val atEnd = Quaternion().setSlerp(a, b, 1f)
        assertEquals(1f, atEnd.screenNormalX(), eps)

        // Halfway along the arc is a 45 degree rotation, not a 45% linear blend.
        val mid = Quaternion().setSlerp(a, b, 0.5f)
        assertEquals(sin((PI / 4).toFloat()), mid.screenNormalX(), eps)
    }

    @Test
    fun slerpTakesTheShortPathAcrossSignFlips() {
        val a = Quaternion().setFromAxisAngle(0f, 1f, 0f, 0.2f)
        // Same orientation, opposite sign: slerp must treat it as zero rotation, not 360.
        val negated = Quaternion().set(-a.w, -a.x, -a.y, -a.z)
        val mid = Quaternion().setSlerp(a, negated, 0.5f)
        assertEquals(a.screenNormalX(), mid.screenNormalX(), eps)
    }

    @Test
    fun slerpOutputStaysNormalized() {
        val a = Quaternion().setFromAxisAngle(0.3f, 0.2f, 0.9f, 0.4f)
        val b = Quaternion().setFromAxisAngle(0.8f, 0.5f, 0.1f, 2.2f)
        for (t in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val q = Quaternion().setSlerp(a, b, t)
            val norm = sqrt(q.w * q.w + q.x * q.x + q.y * q.y + q.z * q.z)
            assertEquals(1f, norm, eps)
        }
    }

    @Test
    fun angleToMeasuresRotationBetweenOrientations() {
        val a = Quaternion().setIdentity()
        val b = Quaternion().setFromAxisAngle(0f, 1f, 0f, 0.6f)
        assertEquals(0f, a.angleTo(a), eps)
        assertEquals(0.6f, a.angleTo(b), 1e-4f)
    }

    @Test
    fun normalizeRecoversFromDegenerateInput() {
        val q = Quaternion().set(0f, 0f, 0f, 0f).normalize()
        assertEquals(1f, q.w, eps)
    }

    @Test
    fun screenNormalIsAlwaysUnitLength() {
        val q = Quaternion().setFromAxisAngle(0.4f, 0.7f, 0.2f, 1.9f)
        val nx = q.screenNormalX()
        val ny = q.screenNormalY()
        val nz = q.screenNormalZ()
        assertTrue(kotlin.math.abs(sqrt(nx * nx + ny * ny + nz * nz) - 1f) < 1e-4f)
    }
}
