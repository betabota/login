package ma.motioncoach.ai

import ma.motioncoach.ai.analysis.ExerciseConfigs
import ma.motioncoach.ai.analysis.Fault
import ma.motioncoach.ai.analysis.FrameQualityChecker
import ma.motioncoach.ai.analysis.Metric
import ma.motioncoach.ai.analysis.PushUpAnalyzer
import ma.motioncoach.ai.analysis.QualityIssue
import ma.motioncoach.ai.analysis.SessionSummary
import ma.motioncoach.ai.analysis.SquatAnalyzer
import ma.motioncoach.ai.analysis.SquatConfig
import ma.motioncoach.ai.analysis.UserLevel
import ma.motioncoach.ai.biomechanics.PoseIndex
import ma.motioncoach.ai.feedback.FeedbackCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyzerTest {

    @Test fun syntheticSquatHasExpectedAngles() {
        val f = SyntheticPose.squat(kneeAngle = 100f, trunkLean = 30f, tibiaLean = 30f, t = 0)
        val m = SquatAnalyzer().let { a -> a.process(f, 0).metrics }
        assertEquals(100f, m[Metric.KNEE_ANGLE]!!, 0.5f)
        assertEquals(30f, m[Metric.TRUNK_LEAN]!!, 0.5f)
        assertEquals(30f, m[Metric.TIBIA_LEAN]!!, 0.5f)
    }

    private fun runSquat(
        analyzer: SquatAnalyzer, reps: Int, bottom: Float, descentMs: Long,
        trunkAtBottom: Float = 30f, visibility: Float = 0.95f,
    ) = SyntheticPose.trajectory(reps, 175f, bottom, descentMs, 900).map { (t, knee) ->
        val depthRatio = ((175f - knee) / (175f - bottom)).coerceIn(0f, 1f)
        val tibia = 5f + 25f * depthRatio
        val trunk = 5f + (trunkAtBottom - 5f) * depthRatio
        analyzer.process(SyntheticPose.squat(knee, trunk, tibia, t, visibility), t)
    }

    @Test fun goodSquatsHaveNoFaults() {
        val a = SquatAnalyzer(SquatConfig())
        val states = runSquat(a, reps = 5, bottom = 90f, descentMs = 1500)
        assertEquals(5, states.last().repCount)
        assertTrue(a.reps().all { it.faults.isEmpty() })
        assertEquals(0, states.last().correctionsCount)
        assertTrue(states.any { it.feedback?.code == FeedbackCode.GOOD_REP })
    }

    @Test fun shallowSquatIsCountedButFlagged() {
        val a = SquatAnalyzer(SquatConfig(depthTargetKneeAngle = 100f))
        val states = runSquat(a, reps = 3, bottom = 118f, descentMs = 1500)
        assertEquals(3, states.last().repCount)
        assertTrue(a.reps().all { Fault.SQUAT_DEPTH in it.faults })
        assertTrue(states.any { it.feedback?.code == FeedbackCode.SQUAT_DEPTH })
    }

    @Test fun fastDescentIsFlagged() {
        val a = SquatAnalyzer(SquatConfig(minDescentMs = 700))
        runSquat(a, reps = 3, bottom = 90f, descentMs = 450)
        assertEquals(3, a.reps().size)
        assertTrue(a.reps().all { Fault.FAST_DESCENT in it.faults })
    }

    @Test fun excessiveTrunkLeanIsFlagged() {
        val a = SquatAnalyzer(SquatConfig())
        runSquat(a, reps = 3, bottom = 90f, descentMs = 1500, trunkAtBottom = 65f)
        assertTrue(a.reps().all { Fault.SQUAT_TRUNK_LEAN in it.faults })
    }

    @Test fun trunkLeanParallelToTibiaIsNotFlagged() {
        // 30° trunk with 30° tibia satisfies the "trunk parallel to tibia" criterion.
        val a = SquatAnalyzer(SquatConfig())
        runSquat(a, reps = 2, bottom = 90f, descentMs = 1500, trunkAtBottom = 30f)
        assertTrue(a.reps().none { Fault.SQUAT_TRUNK_LEAN in it.faults })
    }

    @Test fun levelChangesDepthTarget() {
        val beginner = SquatAnalyzer(ExerciseConfigs.squat(UserLevel.BEGINNER))
        val advanced = SquatAnalyzer(ExerciseConfigs.squat(UserLevel.ADVANCED))
        runSquat(beginner, 2, bottom = 105f, descentMs = 1500)
        runSquat(advanced, 2, bottom = 105f, descentMs = 1500)
        assertTrue(beginner.reps().none { Fault.SQUAT_DEPTH in it.faults })
        assertTrue(advanced.reps().all { Fault.SQUAT_DEPTH in it.faults })
    }

    @Test fun lowVisibilityBlocksCounting() {
        val a = SquatAnalyzer()
        val states = runSquat(a, reps = 3, bottom = 90f, descentMs = 1500, visibility = 0.3f)
        assertEquals(0, states.last().repCount)
        assertEquals(QualityIssue.JOINTS_HIDDEN, states.last().quality)
        assertEquals(FeedbackCode.SHOW_JOINTS, states.last().feedback?.code)
    }

    @Test fun noPersonIsReported() {
        val a = SquatAnalyzer()
        var s = a.process(null, 0)
        s = a.process(null, 1000)
        assertEquals(QualityIssue.NO_PERSON, s.quality)
        assertEquals(FeedbackCode.NO_PERSON, s.feedback?.code)
    }

    @Test fun outOfFrameDetected() {
        val f = SyntheticPose.squat(170f, 5f, 5f, 0)
        val moved = f.copy(landmarks = f.landmarks.toMutableList().also {
            it[PoseIndex.LEFT_ANKLE] = it[PoseIndex.LEFT_ANKLE].copy(y = 1.05f)
            it[PoseIndex.RIGHT_ANKLE] = it[PoseIndex.RIGHT_ANKLE].copy(y = 1.05f)
        })
        val q = FrameQualityChecker().check(moved, listOf(11, 23, 25, 27))
        assertEquals(QualityIssue.OUT_OF_FRAME, q.issue)
        assertNull(FrameQualityChecker().check(f, listOf(11, 23, 25, 27)).issue)
    }

    @Test fun pushUpCountsAndDetectsSag() {
        val good = PushUpAnalyzer()
        val sag = PushUpAnalyzer()
        SyntheticPose.trajectory(4, 170f, 80f, 1200, 900).forEach { (t, e) ->
            good.process(SyntheticPose.pushUp(e, 0f, t), t)
            sag.process(SyntheticPose.pushUp(e, 0.08f, t), t)
        }
        assertEquals(4, good.reps().size)
        assertTrue(good.reps().all { it.faults.isEmpty() })
        assertEquals(4, sag.reps().size)
        assertTrue(sag.reps().all { Fault.PUSHUP_HIPS_SAG in it.faults })
    }

    @Test fun pushUpPikeDetected() {
        val pike = PushUpAnalyzer()
        SyntheticPose.trajectory(2, 170f, 80f, 1200, 900).forEach { (t, e) -> pike.process(SyntheticPose.pushUp(e, -0.1f, t), t) }
        assertTrue(pike.reps().all { Fault.PUSHUP_HIPS_HIGH in it.faults })
    }

    @Test fun standingArmMovementIsNotAPushUp() {
        val a = PushUpAnalyzer()
        SyntheticPose.trajectory(3, 170f, 80f, 1200, 900).forEach { (t, e) ->
            // Elbow flexion while standing upright (trunk vertical) -> squat figure reused as "standing".
            val standing = SyntheticPose.squat(175f, 0f, 0f, t)
            val arms = SyntheticPose.pushUp(e, 0f, t)
            val lms = standing.landmarks.toMutableList()
            listOf(13, 14, 15, 16).forEach { lms[it] = arms.landmarks[it] }
            a.process(standing.copy(landmarks = lms), t)
        }
        assertEquals(0, a.reps().size)
    }

    @Test fun summaryAggregates() {
        val a = SquatAnalyzer()
        runSquat(a, reps = 4, bottom = 90f, descentMs = 1500)
        val s = SessionSummary.from(a.reps(), 0, 20_000, 0, a.faultCounts())
        assertEquals(4, s.reps)
        assertEquals(100, s.techniqueScore)
        assertEquals(90f, s.bestMinPrimaryAngle!!, 3f)
        assertFalse(s.faultCounts.isNotEmpty())
    }
}
