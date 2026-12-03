package ma.motioncoach.ai

import ma.motioncoach.ai.biomechanics.Landmark
import ma.motioncoach.ai.biomechanics.PoseFrame
import ma.motioncoach.ai.biomechanics.PoseIndex
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates side-view stick figures with known joint angles, so that analyzers can be tested
 * against ground truth without camera input. Square image (1000x1000) => normalized coords map 1:1.
 */
object SyntheticPose {
    private const val SHANK = 0.22f
    private const val THIGH = 0.22f
    private const val TRUNK = 0.28f
    private const val UPPER_ARM = 0.15f
    private const val FOREARM = 0.14f

    private fun rad(d: Float) = Math.toRadians(d.toDouble())

    private fun base(visibility: Float) = MutableList(PoseIndex.COUNT) { Landmark(0.5f, 0.5f, 0f, visibility) }

    /**
     * Squat facing +x. [kneeAngle] = hip-knee-ankle interior angle; [tibiaLean] = shank lean from vertical;
     * [trunkLean] = hip->shoulder lean from vertical.
     */
    fun squat(kneeAngle: Float, trunkLean: Float, tibiaLean: Float = (180f - kneeAngle) / 2f,
              t: Long, visibility: Float = 0.95f): PoseFrame {
        val p = base(visibility)
        val ankle = Landmark(0.5f, 0.9f, 0f, visibility)
        // knee forward of ankle
        val knee = Landmark(ankle.x + SHANK * sin(rad(tibiaLean)).toFloat(), ankle.y - SHANK * cos(rad(tibiaLean)).toFloat(), 0f, visibility)
        // thigh direction: rotate shank-up vector (from knee to ankle reversed) so that the angle at knee = kneeAngle
        val thighFromVertical = tibiaLean - (180f - kneeAngle) // negative = pointing backwards
        val hip = Landmark(knee.x + THIGH * sin(rad(thighFromVertical)).toFloat() * -1f * -1f,
            knee.y - THIGH * cos(rad(thighFromVertical)).toFloat(), 0f, visibility)
        val shoulder = Landmark(hip.x + TRUNK * sin(rad(trunkLean)).toFloat(), hip.y - TRUNK * cos(rad(trunkLean)).toFloat(), 0f, visibility)
        listOf(PoseIndex.LEFT_ANKLE, PoseIndex.RIGHT_ANKLE).forEach { p[it] = ankle }
        listOf(PoseIndex.LEFT_KNEE, PoseIndex.RIGHT_KNEE).forEach { p[it] = knee }
        listOf(PoseIndex.LEFT_HIP, PoseIndex.RIGHT_HIP).forEach { p[it] = hip }
        listOf(PoseIndex.LEFT_SHOULDER, PoseIndex.RIGHT_SHOULDER).forEach { p[it] = shoulder }
        return PoseFrame(p, t, 1000, 1000)
    }

    /** Push-up, body horizontal facing +x. [hipDrop] > 0 moves the hips down (sag), < 0 up (pike). */
    fun pushUp(elbowAngle: Float, hipDrop: Float = 0f, t: Long, visibility: Float = 0.95f): PoseFrame {
        val p = base(visibility)
        val wrist = Landmark(0.7f, 0.8f, 0f, visibility)
        // upper arm and forearm: elbow behind wrist, shoulder above
        val half = (180f - elbowAngle) / 2f
        val elbow = Landmark(wrist.x - FOREARM * sin(rad(half)).toFloat(), wrist.y - FOREARM * cos(rad(half)).toFloat(), 0f, visibility)
        val shoulder = Landmark(elbow.x + UPPER_ARM * sin(rad(half)).toFloat(), elbow.y - UPPER_ARM * cos(rad(half)).toFloat(), 0f, visibility)
        val ankle = Landmark(shoulder.x - 0.55f, shoulder.y + 0.08f, 0f, visibility)
        val hip = Landmark((shoulder.x + ankle.x) / 2f, (shoulder.y + ankle.y) / 2f + hipDrop, 0f, visibility)
        val knee = Landmark((hip.x + ankle.x) / 2f, (hip.y + ankle.y) / 2f, 0f, visibility)
        p[PoseIndex.LEFT_WRIST] = wrist; p[PoseIndex.RIGHT_WRIST] = wrist
        p[PoseIndex.LEFT_ELBOW] = elbow; p[PoseIndex.RIGHT_ELBOW] = elbow
        p[PoseIndex.LEFT_SHOULDER] = shoulder; p[PoseIndex.RIGHT_SHOULDER] = shoulder
        p[PoseIndex.LEFT_HIP] = hip; p[PoseIndex.RIGHT_HIP] = hip
        p[PoseIndex.LEFT_KNEE] = knee; p[PoseIndex.RIGHT_KNEE] = knee
        p[PoseIndex.LEFT_ANKLE] = ankle; p[PoseIndex.RIGHT_ANKLE] = ankle
        return PoseFrame(p, t, 1000, 1000)
    }

    /**
     * Knee-angle trajectory of [reps] repetitions: standing (top) -> bottom -> standing.
     * Returns (timestampMs, angle) pairs sampled at [fps].
     */
    fun trajectory(reps: Int, top: Float, bottom: Float, descentMs: Long, ascentMs: Long,
                   pauseMs: Long = 600, fps: Int = 30, startPauseMs: Long = 600): List<Pair<Long, Float>> {
        val out = mutableListOf<Pair<Long, Float>>()
        val dt = 1000L / fps
        var t = 0L
        fun hold(ms: Long, a: Float) { val end = t + ms; while (t < end) { out += t to a; t += dt } }
        fun move(ms: Long, from: Float, to: Float) {
            val start = t; val end = t + ms
            while (t < end) {
                val u = (t - start).toFloat() / ms
                val s = (1 - cos(Math.PI * u).toFloat()) / 2f
                out += t to (from + (to - from) * s); t += dt
            }
        }
        hold(startPauseMs, top)
        repeat(reps) { move(descentMs, top, bottom); move(ascentMs, bottom, top); hold(pauseMs, top) }
        return out
    }
}
