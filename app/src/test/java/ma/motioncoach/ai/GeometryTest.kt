package ma.motioncoach.ai

import ma.motioncoach.ai.biomechanics.EmaFilter
import ma.motioncoach.ai.biomechanics.Geometry
import ma.motioncoach.ai.biomechanics.Landmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryTest {
    private fun l(x: Float, y: Float) = Landmark(x, y)

    @Test fun rightAngle() = assertEquals(90f, Geometry.jointAngle(l(0f, 0f), l(0f, 1f), l(1f, 1f)), 0.01f)
    @Test fun straightLine() = assertEquals(180f, Geometry.jointAngle(l(0f, 0f), l(0f, 1f), l(0f, 2f)), 0.01f)
    @Test fun fortyFive() = assertEquals(45f, Geometry.jointAngle(l(1f, 0f), l(0f, 0f), l(1f, 1f)), 0.01f)
    @Test fun degenerateIsNaN() = assertTrue(Geometry.jointAngle(l(0f, 0f), l(0f, 0f), l(1f, 1f)).isNaN())

    @Test fun aspectRatioIsAccountedFor() {
        // In a 200x100 image, b->a = (100, 0) px and b->c = (100, -100) px -> 45°,
        // whereas the naive normalized computation would give atan(1/0.5) = 63.4°.
        val a = Geometry.jointAngle(l(0.5f, 1f), l(0f, 1f), l(0.5f, 0f), width = 200, height = 100)
        assertEquals(45f, a, 0.05f)
    }

    @Test fun inclination() {
        assertEquals(0f, Geometry.inclinationFromVertical(l(0.5f, 0.8f), l(0.5f, 0.2f)), 0.01f)
        assertEquals(45f, Geometry.inclinationFromVertical(l(0.5f, 0.8f), l(0.8f, 0.5f)), 0.01f)
        assertEquals(45f, Geometry.inclinationFromVertical(l(0.5f, 0.8f), l(0.2f, 0.5f)), 0.01f)
        assertEquals(90f, Geometry.inclinationFromVertical(l(0.2f, 0.5f), l(0.8f, 0.5f)), 0.01f)
    }

    @Test fun offsetBelowLineSign() {
        assertTrue(Geometry.offsetBelowLine(l(0f, 0.5f), l(1f, 0.5f), l(0.5f, 0.6f)) > 0f)
        assertTrue(Geometry.offsetBelowLine(l(1f, 0.5f), l(0f, 0.5f), l(0.5f, 0.6f)) > 0f)
        assertTrue(Geometry.offsetBelowLine(l(0f, 0.5f), l(1f, 0.5f), l(0.5f, 0.4f)) < 0f)
    }

    @Test fun emaSmoothsAndIgnoresNaN() {
        val f = EmaFilter(0.5f)
        assertEquals(10f, f.update(10f), 0f)
        assertEquals(15f, f.update(20f), 0f)
        assertEquals(15f, f.update(Float.NaN), 0f)
    }
}
