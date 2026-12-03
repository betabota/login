package ma.motioncoach.ai.analysis

import ma.motioncoach.ai.biomechanics.BodySide
import ma.motioncoach.ai.feedback.FeedbackEvent

enum class ExerciseType { SQUAT, PUSH_UP, LUNGE }

enum class UserLevel { BEGINNER, INTERMEDIATE, ADVANCED }

/** Derived biomechanical measures (degrees unless stated otherwise). */
enum class Metric {
    KNEE_ANGLE,
    HIP_ANGLE,
    TRUNK_LEAN,
    TIBIA_LEAN,
    THIGH_FROM_HORIZONTAL,
    ELBOW_ANGLE,
    BODY_LINE_ANGLE,
    /** Signed hip offset from the shoulder-ankle line, normalized by line length (+ = sagging). */
    HIP_LINE_OFFSET,
    FRONT_KNEE_ANGLE,
    BACK_KNEE_ANGLE,
}

enum class Phase { IDLE, TOP, DESCENT, ASCENT }

enum class QualityIssue { NO_PERSON, OUT_OF_FRAME, TOO_FAR, JOINTS_HIDDEN, LOW_CONFIDENCE }

/** Technique faults detected by the rule engines. */
enum class Fault {
    SQUAT_DEPTH,
    SQUAT_TRUNK_LEAN,
    FAST_DESCENT,
    PUSHUP_DEPTH,
    PUSHUP_HIPS_SAG,
    PUSHUP_HIPS_HIGH,
    LUNGE_DEPTH,
    LUNGE_TRUNK_LEAN,
    LUNGE_TRUNK_UNSTABLE,
}

/** Objective measurements of one repetition. */
data class RepRecord(
    val index: Int,
    val startMs: Long,
    val minPrimaryAngle: Float,
    val descentMs: Long,
    val ascentMs: Long,
    val metricMin: Map<Metric, Float>,
    val metricMax: Map<Metric, Float>,
    val faults: Set<Fault>,
) {
    val durationMs: Long get() = descentMs + ascentMs
}

data class AnalysisState(
    val exercise: ExerciseType,
    val repCount: Int = 0,
    val partialReps: Int = 0,
    val phase: Phase = Phase.IDLE,
    val side: BodySide? = null,
    val metrics: Map<Metric, Float> = emptyMap(),
    val quality: QualityIssue? = QualityIssue.NO_PERSON,
    /** Mean visibility of the landmarks required by the exercise (0..1). */
    val confidence: Float = 0f,
    val activeFaults: Set<Fault> = emptySet(),
    val feedback: FeedbackEvent? = null,
    val correctionsCount: Int = 0,
    val lastRep: RepRecord? = null,
)

interface ExerciseAnalyzer {
    val type: ExerciseType
    /** Processes one frame; [frame] is null when no person was detected. */
    fun process(frame: ma.motioncoach.ai.biomechanics.PoseFrame?, timestampMs: Long): AnalysisState
    fun reps(): List<RepRecord>
    fun faultCounts(): Map<Fault, Int>
    fun reset()
}
