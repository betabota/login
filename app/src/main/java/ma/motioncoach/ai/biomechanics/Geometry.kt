package ma.motioncoach.ai.biomechanics

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.sqrt

/** 2D joint-angle computations, performed in pixel space to stay aspect-ratio independent. */
object Geometry {

    /**
     * Angle ABC in degrees (0..180), i.e. the angle at joint [b] between segments b->a and b->c.
     * Returns NaN when a segment has zero length.
     */
    fun jointAngle(a: Landmark, b: Landmark, c: Landmark, width: Int = 1, height: Int = 1): Float {
        val abx = (a.x - b.x) * width
        val aby = (a.y - b.y) * height
        val cbx = (c.x - b.x) * width
        val cby = (c.y - b.y) * height
        val n1 = sqrt(abx * abx + aby * aby)
        val n2 = sqrt(cbx * cbx + cby * cby)
        if (n1 == 0f || n2 == 0f) return Float.NaN
        val cos = ((abx * cbx + aby * cby) / (n1 * n2)).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(cos).toDouble()).toFloat()
    }

    /**
     * Inclination of the segment [lower] -> [upper] relative to the image vertical, in degrees
     * (0 = perfectly vertical, 90 = horizontal). Used for trunk lean (hip -> shoulder).
     */
    fun inclinationFromVertical(lower: Landmark, upper: Landmark, width: Int = 1, height: Int = 1): Float {
        val dx = (upper.x - lower.x) * width
        val dy = (lower.y - upper.y) * height // image y axis points down
        if (dx == 0f && dy == 0f) return Float.NaN
        return Math.toDegrees(atan2(abs(dx).toDouble(), dy.toDouble())).toFloat()
    }

    /**
     * Signed perpendicular offset of [p] from the line [a]-[b], normalized by |ab|.
     * Positive when [p] is below the line in image space (larger y), regardless of the line direction.
     */
    fun offsetBelowLine(a: Landmark, b: Landmark, p: Landmark, width: Int = 1, height: Int = 1): Float {
        val ax = a.x * width; val ay = a.y * height
        val bx = b.x * width; val by = b.y * height
        val px = p.x * width; val py = p.y * height
        val len = sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay))
        if (len == 0f) return 0f
        if (bx == ax) return 0f
        val t = (px - ax) / (bx - ax)
        val lineY = ay + t * (by - ay)
        return (py - lineY) / len
    }
}

/** Exponential moving average used to reduce landmark jitter on derived angles. */
class EmaFilter(private val alpha: Float) {
    private var value: Float? = null

    fun update(x: Float): Float {
        if (x.isNaN()) return value ?: Float.NaN
        val v = value
        val next = if (v == null) x else v + alpha * (x - v)
        value = next
        return next
    }

    fun reset() { value = null }
}
