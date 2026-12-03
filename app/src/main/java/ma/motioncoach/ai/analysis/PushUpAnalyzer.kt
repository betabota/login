package ma.motioncoach.ai.analysis

import ma.motioncoach.ai.biomechanics.Geometry
import ma.motioncoach.ai.biomechanics.PoseFrame
import ma.motioncoach.ai.biomechanics.SideJoints

/**
 * Push-up, filmed from the side.
 * Rules: depth (elbow angle at the bottom), body alignment (shoulder-hip-ankle), descent speed.
 */
class PushUpAnalyzer(val config: PushUpConfig = PushUpConfig()) :
    RepExerciseAnalyzer(ExerciseType.PUSH_UP, config.rep) {

    override val primaryMetric = Metric.ELBOW_ANGLE

    override fun requiredLandmarks(side: SideJoints) =
        listOf(side.shoulder, side.elbow, side.wrist, side.hip, side.ankle)

    override fun computeMetrics(frame: PoseFrame, side: SideJoints): Map<Metric, Float> {
        val w = frame.imageWidth
        val h = frame.imageHeight
        val shoulder = frame[side.shoulder]
        val hip = frame[side.hip]
        val ankle = frame[side.ankle]
        return mapOf(
            Metric.ELBOW_ANGLE to Geometry.jointAngle(shoulder, frame[side.elbow], frame[side.wrist], w, h),
            Metric.BODY_LINE_ANGLE to Geometry.jointAngle(shoulder, hip, ankle, w, h),
            Metric.HIP_LINE_OFFSET to Geometry.offsetBelowLine(shoulder, ankle, hip, w, h),
            Metric.TRUNK_LEAN to Geometry.inclinationFromVertical(hip, shoulder, w, h),
        )
    }

    override fun isInStartPosition(metrics: Map<Metric, Float>): Boolean =
        (metrics[Metric.TRUNK_LEAN] ?: 0f) >= config.minTrunkFromVertical

    override fun frameFaults(metrics: Map<Metric, Float>): Set<Fault> {
        val line = metrics[Metric.BODY_LINE_ANGLE] ?: return emptySet()
        if (line >= config.minBodyLineAngle) return emptySet()
        val offset = metrics[Metric.HIP_LINE_OFFSET] ?: 0f
        return setOf(if (offset > 0f) Fault.PUSHUP_HIPS_SAG else Fault.PUSHUP_HIPS_HIGH)
    }

    override fun bottomFaults(minPrimary: Float, descentMs: Long): Set<Fault> = buildSet {
        if (minPrimary > config.depthTargetElbowAngle) add(Fault.PUSHUP_DEPTH)
        if (descentMs < config.minDescentMs) add(Fault.FAST_DESCENT)
    }

    override val partialRepFault = Fault.PUSHUP_DEPTH
}
