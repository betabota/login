package ma.motioncoach.ai.analysis

import ma.motioncoach.ai.biomechanics.Geometry
import ma.motioncoach.ai.biomechanics.PoseFrame
import ma.motioncoach.ai.biomechanics.SideJoints
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Bodyweight squat, filmed from the side.
 * Rules: depth (knee angle at the bottom), trunk lean relative to tibia lean
 * ("trunk parallel to tibia" criterion), and descent speed.
 */
class SquatAnalyzer(val config: SquatConfig = SquatConfig()) :
    RepExerciseAnalyzer(ExerciseType.SQUAT, config.rep) {

    override val primaryMetric = Metric.KNEE_ANGLE

    override fun requiredLandmarks(side: SideJoints) = listOf(side.shoulder, side.hip, side.knee, side.ankle)

    override fun computeMetrics(frame: PoseFrame, side: SideJoints): Map<Metric, Float> {
        val w = frame.imageWidth
        val h = frame.imageHeight
        val shoulder = frame[side.shoulder]
        val hip = frame[side.hip]
        val knee = frame[side.knee]
        val ankle = frame[side.ankle]
        val thighDx = abs(knee.x - hip.x) * w
        val thighDy = (knee.y - hip.y) * h
        return mapOf(
            Metric.KNEE_ANGLE to Geometry.jointAngle(hip, knee, ankle, w, h),
            Metric.HIP_ANGLE to Geometry.jointAngle(shoulder, hip, knee, w, h),
            Metric.TRUNK_LEAN to Geometry.inclinationFromVertical(hip, shoulder, w, h),
            Metric.TIBIA_LEAN to Geometry.inclinationFromVertical(ankle, knee, w, h),
            Metric.THIGH_FROM_HORIZONTAL to
                Math.toDegrees(atan2(thighDy.toDouble(), thighDx.toDouble())).toFloat(),
        )
    }

    override fun frameFaults(metrics: Map<Metric, Float>): Set<Fault> {
        val trunk = metrics[Metric.TRUNK_LEAN] ?: return emptySet()
        val tibia = metrics[Metric.TIBIA_LEAN] ?: return emptySet()
        return if (trunk >= config.minTrunkLeanToFlag && trunk - tibia > config.maxTrunkTibiaDifference) {
            setOf(Fault.SQUAT_TRUNK_LEAN)
        } else {
            emptySet()
        }
    }

    override fun bottomFaults(minPrimary: Float, descentMs: Long): Set<Fault> = buildSet {
        if (minPrimary > config.depthTargetKneeAngle) add(Fault.SQUAT_DEPTH)
        if (descentMs < config.minDescentMs) add(Fault.FAST_DESCENT)
    }

    override val partialRepFault = Fault.SQUAT_DEPTH
}
