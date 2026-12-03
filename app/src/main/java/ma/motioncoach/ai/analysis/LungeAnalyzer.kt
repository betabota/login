package ma.motioncoach.ai.analysis

import ma.motioncoach.ai.biomechanics.Geometry
import ma.motioncoach.ai.biomechanics.PoseFrame
import ma.motioncoach.ai.biomechanics.SideJoints

/**
 * Forward lunge, filmed from the side. Both legs are tracked; the most flexed knee is the front knee.
 * Rules: depth (front knee angle), trunk lean, trunk stability within the rep, descent speed.
 */
class LungeAnalyzer(val config: LungeConfig = LungeConfig()) :
    RepExerciseAnalyzer(ExerciseType.LUNGE, config.rep) {

    override val primaryMetric = Metric.FRONT_KNEE_ANGLE

    override fun requiredLandmarks(side: SideJoints) = listOf(
        side.shoulder,
        SideJoints.LEFT.hip, SideJoints.RIGHT.hip,
        SideJoints.LEFT.knee, SideJoints.RIGHT.knee,
        SideJoints.LEFT.ankle, SideJoints.RIGHT.ankle,
    )

    override fun computeMetrics(frame: PoseFrame, side: SideJoints): Map<Metric, Float> {
        val w = frame.imageWidth
        val h = frame.imageHeight
        val l = SideJoints.LEFT
        val r = SideJoints.RIGHT
        val leftKnee = Geometry.jointAngle(frame[l.hip], frame[l.knee], frame[l.ankle], w, h)
        val rightKnee = Geometry.jointAngle(frame[r.hip], frame[r.knee], frame[r.ankle], w, h)
        return mapOf(
            Metric.FRONT_KNEE_ANGLE to minOf(leftKnee, rightKnee),
            Metric.BACK_KNEE_ANGLE to maxOf(leftKnee, rightKnee),
            Metric.TRUNK_LEAN to Geometry.inclinationFromVertical(frame[side.hip], frame[side.shoulder], w, h),
        )
    }

    override fun frameFaults(metrics: Map<Metric, Float>): Set<Fault> {
        val trunk = metrics[Metric.TRUNK_LEAN] ?: return emptySet()
        return if (trunk > config.maxTrunkLean) setOf(Fault.LUNGE_TRUNK_LEAN) else emptySet()
    }

    override fun bottomFaults(minPrimary: Float, descentMs: Long): Set<Fault> = buildSet {
        if (minPrimary > config.depthTargetKneeAngle) add(Fault.LUNGE_DEPTH)
        if (descentMs < config.minDescentMs) add(Fault.FAST_DESCENT)
    }

    override fun repFaults(acc: RepAccumulator): Set<Fault> =
        if (acc.range(Metric.TRUNK_LEAN) > config.maxTrunkLeanRange) setOf(Fault.LUNGE_TRUNK_UNSTABLE) else emptySet()

    override val partialRepFault = Fault.LUNGE_DEPTH
}
