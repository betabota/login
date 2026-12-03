package ma.motioncoach.ai.analysis

/**
 * All thresholds are heuristic defaults, configurable per level, and must be calibrated
 * during the validation protocol (see docs/VALIDATION_PROTOCOL.md). Angles are measured in 2D
 * from a side view: knee/elbow angle = 180° when the joint is fully extended.
 */
data class SquatConfig(
    val rep: RepCounterConfig = RepCounterConfig(extendedAngle = 160f, startDescentAngle = 150f, minRepAngle = 130f),
    /** Knee angle the bottom position should reach (≈ 90–100° ≈ thighs close to parallel). */
    val depthTargetKneeAngle: Float = 100f,
    /** Trunk lean (from vertical) may exceed tibia lean by at most this many degrees. */
    val maxTrunkTibiaDifference: Float = 20f,
    /** Trunk lean below this value is never flagged, whatever the tibia angle. */
    val minTrunkLeanToFlag: Float = 35f,
    /** A descent faster than this is reported as uncontrolled. */
    val minDescentMs: Long = 700,
)

data class PushUpConfig(
    val rep: RepCounterConfig = RepCounterConfig(extendedAngle = 150f, startDescentAngle = 140f, minRepAngle = 120f),
    val depthTargetElbowAngle: Float = 100f,
    /** Shoulder-hip-ankle angle below which the body is not considered aligned. */
    val minBodyLineAngle: Float = 160f,
    /** Trunk must be at least this far from vertical to be in push-up position. */
    val minTrunkFromVertical: Float = 50f,
    val minDescentMs: Long = 600,
)

data class LungeConfig(
    val rep: RepCounterConfig = RepCounterConfig(extendedAngle = 155f, startDescentAngle = 145f, minRepAngle = 125f),
    val depthTargetKneeAngle: Float = 100f,
    val maxTrunkLean: Float = 25f,
    /** Max variation of trunk lean within one repetition (stability). */
    val maxTrunkLeanRange: Float = 15f,
    val minDescentMs: Long = 700,
)

object ExerciseConfigs {
    fun squat(level: UserLevel) = when (level) {
        UserLevel.BEGINNER -> SquatConfig(depthTargetKneeAngle = 110f, maxTrunkTibiaDifference = 25f)
        UserLevel.INTERMEDIATE -> SquatConfig()
        UserLevel.ADVANCED -> SquatConfig(depthTargetKneeAngle = 90f, maxTrunkTibiaDifference = 15f, minDescentMs = 900)
    }

    fun pushUp(level: UserLevel) = when (level) {
        UserLevel.BEGINNER -> PushUpConfig(depthTargetElbowAngle = 110f, minBodyLineAngle = 155f)
        UserLevel.INTERMEDIATE -> PushUpConfig()
        UserLevel.ADVANCED -> PushUpConfig(depthTargetElbowAngle = 90f, minBodyLineAngle = 165f, minDescentMs = 800)
    }

    fun lunge(level: UserLevel) = when (level) {
        UserLevel.BEGINNER -> LungeConfig(depthTargetKneeAngle = 110f, maxTrunkLean = 30f, maxTrunkLeanRange = 20f)
        UserLevel.INTERMEDIATE -> LungeConfig()
        UserLevel.ADVANCED -> LungeConfig(depthTargetKneeAngle = 95f, maxTrunkLean = 20f, maxTrunkLeanRange = 12f)
    }
}

object ExerciseAnalyzers {
    fun create(type: ExerciseType, level: UserLevel): ExerciseAnalyzer = when (type) {
        ExerciseType.SQUAT -> SquatAnalyzer(ExerciseConfigs.squat(level))
        ExerciseType.PUSH_UP -> PushUpAnalyzer(ExerciseConfigs.pushUp(level))
        ExerciseType.LUNGE -> LungeAnalyzer(ExerciseConfigs.lunge(level))
    }
}
